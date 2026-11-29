package io.github.johankrs.kiri.data

import android.content.Context
import android.provider.Settings
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** What a phone sends through a [PictureDrop]: pictures, several at once, or one video. */
enum class DropKind(val accept: String, val multiple: Boolean, val maxBytes: Long) {
    PICTURES("image/*", multiple = true, maxBytes = 40L * 1024 * 1024),
    VIDEO("video/*", multiple = false, maxBytes = io.github.johankrs.kiri.core.look.VideoInfo.MAX_BYTES),
}

/** The words of the page a phone opens to send pictures, in the device's language. */
class DropPage(
    val title: String,
    val intro: String,
    val choose: String,
    val sending: String,
    /** With %1$d for how many arrived. */
    val done: String,
    val failed: String,
    /** When nothing went; without it, [done] says none arrived. */
    val none: String? = null,
)

/**
 * Lets a phone on the same network send pictures to this device, with nothing to install on the
 * phone: while [serve] runs, a small web page is open at an address only the home network can
 * reach, with a random part no one can guess. The phone opens it (from the code on the TV's
 * screen), picks pictures, and each one that arrives is handed to [onPicture] as a file.
 *
 * Only the page and the sending are there: nothing on the device can be seen or taken through
 * it, a file larger than its [kind] allows is refused, and it all closes when [serve] is cancelled.
 * With [DropKind.VIDEO] the page sends one video instead, the same way.
 */
class PictureDrop(
    private val context: Context,
    private val page: DropPage,
    private val kind: DropKind = DropKind.PICTURES,
) {
    /**
     * Serves until cancelled. [onReady] is told the address to open, once it is open; [onPicture]
     * gets each picture that arrives and says whether it was one. Returns at once, telling
     * [onReady] nothing, when the device is on no network a phone could share. [at] is the
     * address to open on: the device's on the home network.
     */
    suspend fun serve(
        onReady: (String) -> Unit,
        onPicture: suspend (File) -> Boolean,
        at: InetAddress? = homeAddress(),
    ) = withContext(Dispatchers.IO) {
        val host = at ?: return@withContext
        val server = ServerSocket()
        server.reuseAddress = true
        try {
            runCatching { server.bind(InetSocketAddress(host, PORT)) }
                .recoverCatching { server.bind(InetSocketAddress(host, 0)) }
                .getOrElse { return@withContext }
            val token = token()
            onReady("http://${host.hostAddress}:${server.localPort}/$token")
            coroutineScope {
                // Closing the socket is what ends the wait for the next phone.
                launch {
                    try {
                        awaitCancellation()
                    } finally {
                        runCatching { server.close() }
                    }
                }
                val at = Semaphore(MAX_AT_ONCE)
                while (isActive) {
                    val socket = runCatching { server.accept() }.getOrNull() ?: break
                    launch {
                        at.withPermit {
                            socket.use { answer(it, token, onPicture) }
                        }
                    }
                }
                // The socket failed: what is still being sent stops too.
                coroutineContext.cancelChildren()
            }
        } finally {
            runCatching { server.close() }
        }
    }

    private suspend fun answer(socket: Socket, token: String, onPicture: suspend (File) -> Boolean) {
        runCatching {
            socket.soTimeout = TIMEOUT_MILLIS
            val remote = socket.inetAddress
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()
            if (!remote.isHome()) return output.reply(403, "text/plain", "Forbidden")
            val request = readHead(input) ?: return output.reply(400, "text/plain", "Bad request")
            val path = request.path.substringBefore('?').trimEnd('/')
            when {
                request.method == "GET" && path == "/$token" -> output.reply(200, "text/html; charset=utf-8", html())
                request.method == "POST" && path == "/$token/up" -> {
                    val length = request.headers["content-length"]?.toLongOrNull()
                    if (length == null || length <= 0 || length > kind.maxBytes) return output.reply(413, "application/json", "{\"ok\":false}")
                    val file = File(context.cacheDir, "drop-${System.nanoTime()}")
                    val copied = file.outputStream().use { copy(input, it, length) }
                    val ok = copied == length && onPicture(file)
                    file.delete()
                    output.reply(if (ok) 200 else 415, "application/json", "{\"ok\":$ok}")
                }
                request.method == "GET" && path == "/favicon.ico" -> output.reply(404, "text/plain", "")
                else -> output.reply(404, "text/plain", "Not found")
            }
        }
    }

    private class Head(val method: String, val path: String, val headers: Map<String, String>)

    /** The request line and the headers, up to the empty line; null when it is not HTTP. */
    private fun readHead(input: InputStream): Head? {
        val bytes = java.io.ByteArrayOutputStream()
        var last4 = 0
        while (bytes.size() < MAX_HEAD) {
            val b = input.read()
            if (b < 0) return null
            bytes.write(b)
            last4 = (last4 shl 8) or b
            if (last4 == 0x0D0A0D0A) break
        }
        val lines = bytes.toString(Charsets.ISO_8859_1.name()).split("\r\n")
        val first = lines.firstOrNull()?.split(' ') ?: return null
        if (first.size < 3 || !first[2].startsWith("HTTP/")) return null
        val headers = lines.drop(1).mapNotNull { line ->
            val colon = line.indexOf(':')
            if (colon <= 0) null else line.substring(0, colon).trim().lowercase() to line.substring(colon + 1).trim()
        }.toMap()
        return Head(first[0], first[1], headers)
    }

    private fun copy(input: InputStream, output: OutputStream, length: Long): Long {
        val buffer = ByteArray(64 * 1024)
        var left = length
        while (left > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
            if (read < 0) break
            output.write(buffer, 0, read)
            left -= read
        }
        return length - left
    }

    private fun OutputStream.reply(code: Int, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val reason = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            404 -> "Not Found"
            413 -> "Payload Too Large"
            else -> "Unsupported Media Type"
        }
        val head = "HTTP/1.1 $code $reason\r\n" +
            "Content-Type: $type\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            "X-Content-Type-Options: nosniff\r\n" +
            "Referrer-Policy: no-referrer\r\n" +
            "Connection: close\r\n\r\n"
        write(head.toByteArray(Charsets.ISO_8859_1))
        write(bytes)
        flush()
    }

    /** The name the person gave the device ("Living room TV"), to show on the page. */
    private fun deviceName(): String = runCatching {
        Settings.Global.getString(context.contentResolver, "device_name")
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: android.os.Build.MODEL

    private fun html(): String {
        fun esc(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        fun js(text: String) = "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("<", "\\u003c").replace("\n", "\\n") + "\""
        return """<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(page.title)}</title>
<style>
:root{--bg:#f4f7f6;--fg:#14262b;--muted:#4a5f65;--accent:#1f6f78;--line:#dfe6e5;color-scheme:light dark}
@media (prefers-color-scheme:dark){:root{--bg:#0f181b;--fg:#e8efee;--muted:#a9babd;--accent:#7fc4cc;--line:#263438}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--fg);font:16px/1.45 system-ui,-apple-system,"Segoe UI",sans-serif}
main{max-width:520px;margin:0 auto;padding:28px 22px 40px;display:flex;flex-direction:column;gap:16px}
.who{color:var(--muted);font-size:14px}h1{font-size:26px;font-weight:500;margin:0;line-height:1.15}p{margin:0;color:var(--muted)}
label{display:block;text-align:center;background:var(--accent);color:var(--bg);border-radius:24px;padding:15px;font-size:17px;cursor:pointer}
input{position:absolute;opacity:0;width:1px;height:1px}
ul{list-style:none;margin:0;padding:0;display:flex;flex-direction:column;gap:12px}
li{display:flex;align-items:center;gap:12px}img,video{width:64px;height:40px;object-fit:cover;border-radius:7px;background:var(--line);flex:none}
.m{flex:1;min-width:0;font-size:14px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.b{height:4px;border-radius:2px;background:var(--line);margin-top:6px;overflow:hidden}.b i{display:block;height:100%;width:0;background:var(--accent);transition:width .2s}
.bad{color:#c0563f}.ok{color:var(--accent);font-weight:600}
</style></head><body><main>
<div class="who">Kiri · ${esc(deviceName())}</div>
<h1>${esc(page.title)}</h1><p>${esc(page.intro)}</p>
<label>${esc(page.choose)}<input id="f" type="file" accept="${kind.accept}"${if (kind.multiple) " multiple" else ""}></label>
<ul id="l"></ul><div id="s"></div>
</main><script>
const T={sending:${js(page.sending)},done:${js(page.done)},failed:${js(page.failed)},none:${js(page.none ?: page.done)}};
const up=location.pathname.replace(/\/$/,'')+'/up';
document.getElementById('f').addEventListener('change',async e=>{
 const files=[...e.target.files];e.target.value='';let ok=0;const s=document.getElementById('s');s.textContent=T.sending;s.className='';
 for(const file of files){
  const li=document.createElement('li');const v=file.type.startsWith('video/');const img=document.createElement(v?'video':'img');
  if(v){img.muted=true;img.playsInline=true;img.preload='metadata';img.src=URL.createObjectURL(file)+'#t=0.1'}else{img.src=URL.createObjectURL(file)}
  const m=document.createElement('div');m.className='m';m.textContent=file.name;const b=document.createElement('div');b.className='b';const i=document.createElement('i');b.appendChild(i);m.appendChild(b);
  li.appendChild(img);li.appendChild(m);document.getElementById('l').appendChild(li);
  const good=await new Promise(r=>{const x=new XMLHttpRequest();x.open('POST',up);
   x.upload.onprogress=ev=>{if(ev.lengthComputable)i.style.width=(ev.loaded/ev.total*100)+'%'};
   x.onload=()=>{try{r(x.status==200&&JSON.parse(x.responseText).ok)}catch(_){r(false)}};x.onerror=()=>r(false);
   x.setRequestHeader('Content-Type',file.type||'application/octet-stream');x.send(file)});
  if(good){ok++;i.style.width='100%'}else{m.classList.add('bad');m.firstChild.textContent=file.name+' · '+T.failed}
 }
 s.textContent=(ok>0?T.done:T.none).replace('%1${'$'}d',ok);s.className=ok>0?'ok':'bad';
});
</script></body></html>"""
    }

    companion object {
        /** The usual port; another one when it is taken. */
        private const val PORT = 8765
        private const val MAX_HEAD = 16 * 1024
        private const val MAX_AT_ONCE = 3
        private const val TIMEOUT_MILLIS = 30_000

        /** The device's address on the home network (Wi-Fi or cable), if it is on one. */
        fun homeAddress(): InetAddress? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .sortedBy { if (it.name.startsWith("wlan") || it.name.startsWith("eth")) 0 else 1 }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
        }.getOrNull()

        /** Whether a phone at this address is in the home: a private address, as a home network gives. */
        private fun InetAddress.isHome(): Boolean = isSiteLocalAddress || isLinkLocalAddress || isLoopbackAddress

        /** A part of the address no one can guess: 8 letters and digits. */
        private fun token(): String {
            val chars = "abcdefghjkmnpqrstuvwxyz23456789"
            val random = SecureRandom()
            return (1..8).map { chars[random.nextInt(chars.length)] }.joinToString("")
        }
    }
}
