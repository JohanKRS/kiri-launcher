package io.github.johankrs.kiri.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.data.DropKind
import io.github.johankrs.kiri.data.DropPage
import io.github.johankrs.kiri.data.PictureAlbum
import io.github.johankrs.kiri.data.PictureDrop
import io.github.johankrs.kiri.data.VideoAdded
import io.github.johankrs.kiri.data.VideoWallpaper
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import io.nayuki.qrcodegen.QrCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Sending pictures from a phone to the TV, with nothing to install on either: while this screen
 * is seen, the TV opens a small page on the home network ([PictureDrop]); the phone's camera
 * reads the code to open it, the person picks pictures there, and each one joins the person's
 * pictures. [onAdded] comes as each one arrives, [onDone] when the person is done.
 *
 * With [kind] [DropKind.VIDEO], the same for one video, which becomes the person's video
 * ([VideoWallpaper]) in place of the one before; a refused one says why here.
 *
 * The page closes when the screen does, or the TV goes to sleep on it.
 */
@Composable
fun TvSendScreen(onAdded: () -> Unit, onDone: () -> Unit, onBack: () -> Unit, kind: DropKind = DropKind.PICTURES) {
    val context = LocalContext.current
    val colors = KiriTheme.colors
    val album = remember(context) { PictureAlbum.of(context) }
    val videos = remember(context) { VideoWallpaper.of(context) }
    val video = kind == DropKind.VIDEO
    val page = if (video) {
        DropPage(
            title = stringResource(R.string.send_video_page_title),
            intro = stringResource(R.string.send_video_page_intro),
            choose = stringResource(R.string.send_video_page_choose),
            sending = stringResource(R.string.send_page_sending),
            done = stringResource(R.string.send_video_page_done),
            failed = stringResource(R.string.send_page_failed),
            none = stringResource(R.string.send_video_page_none),
        )
    } else {
        DropPage(
            title = stringResource(R.string.send_page_title),
            intro = stringResource(R.string.send_page_intro),
            choose = stringResource(R.string.send_page_choose),
            sending = stringResource(R.string.send_page_sending),
            done = stringResource(R.string.send_page_done),
            failed = stringResource(R.string.send_page_failed),
        )
    }
    val words by rememberUpdatedState(page)
    val added by rememberUpdatedState(onAdded)
    var address by remember { mutableStateOf<String?>(null) }
    var noNetwork by remember { mutableStateOf(false) }
    val arrived = remember { mutableStateListOf<String>() }
    // How the last video sent went, when it did not.
    var refused by remember { mutableStateOf<VideoAdded?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                var opened = false
                PictureDrop(context, words, kind).serve(
                    onReady = {
                        opened = true
                        address = it
                        noNetwork = false
                    },
                    onPicture = { file ->
                        if (video) {
                            val result = videos.add(file)
                            withContext(Dispatchers.Main) {
                                if (result == VideoAdded.ADDED) {
                                    refused = null
                                    videos.video.value?.let { arrived += it.id }
                                    added()
                                } else {
                                    refused = result
                                }
                            }
                            result == VideoAdded.ADDED
                        } else {
                            val id = album.add(file)
                            if (id != null) {
                                withContext(Dispatchers.Main) {
                                    arrived += id
                                    added()
                                }
                            }
                            id != null
                        }
                    },
                )
                // No network, or it went away: look again in a while.
                address = null
                noNetwork = !opened
                delay(RETRY_MILLIS)
            }
        }
    }

    val wide = LocalConfiguration.current.screenWidthDp >= 720
    val title = stringResource(if (video) R.string.send_video_title else R.string.send_title)
    SettingsScaffold(title = title, onBack = onBack, focusFirst = true) {
        val code: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (noNetwork && address == null) {
                    // No code to read: what it would be for, quietly.
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(260.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.card),
                    ) { GlyphIcon(Glyph.PHONE, colors.onSurfaceMuted, Modifier.size(56.dp)) }
                } else {
                    QrBox(address, Modifier.size(260.dp))
                }
                Spacer(Modifier.height(14.dp))
                val link = address
                if (link != null) {
                    BasicText(
                        text = stringResource(R.string.send_or_type),
                        style = KiriType.caption.copy(color = colors.onSurfaceMuted, textAlign = TextAlign.Center),
                    )
                    Spacer(Modifier.height(4.dp))
                    BasicText(text = link.removePrefix("http://"), style = KiriType.title.copy(color = colors.onSurface, textAlign = TextAlign.Center))
                } else if (noNetwork) {
                    BasicText(
                        text = stringResource(R.string.send_no_network),
                        style = KiriType.body.copy(color = colors.onSurface, textAlign = TextAlign.Center),
                        modifier = Modifier.width(300.dp),
                    )
                }
            }
        }
        val steps: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Step(1, stringResource(R.string.send_step_camera))
                Step(2, stringResource(R.string.send_step_network))
                Step(3, stringResource(if (video) R.string.send_video_step_choose else R.string.send_step_choose))
                Spacer(Modifier.height(6.dp))
                val why = refused
                BasicText(
                    text = when {
                        video && why != null -> stringResource(videoRefusal(why))
                        video && arrived.isNotEmpty() -> stringResource(R.string.send_video_arrived)
                        video -> stringResource(R.string.send_video_waiting)
                        arrived.isEmpty() -> stringResource(R.string.send_waiting)
                        else -> pluralStringResource(R.plurals.send_arrived, arrived.size, arrived.size)
                    },
                    style = KiriType.body.copy(color = colors.onSurface),
                )
                if (video && arrived.isNotEmpty()) {
                    // The one that came, by its first frame.
                    val shown = videos.video.collectAsState().value
                    if (shown != null) {
                        Box(Modifier.width(200.dp).clearAndSetSemantics { }) {
                            PictureTile(key = shown.id, load = { videos.poster(shown, 400, 225)?.asImageBitmap() }, onClick = {})
                        }
                    }
                } else if (arrived.isNotEmpty()) {
                    // The last ones that came, small: four always fit, each no wider than a tile.
                    BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
                        val tile = ((maxWidth - ArrivedGap * (ARRIVED_SHOWN - 1)) / ARRIVED_SHOWN).coerceAtMost(ArrivedTile)
                        Row(horizontalArrangement = Arrangement.spacedBy(ArrivedGap)) {
                            for (id in arrived.takeLast(ARRIVED_SHOWN).reversed()) {
                                Box(Modifier.width(tile)) {
                                    PictureTile(key = id, load = { album.thumbnail(id, 240, 135) }, onClick = {})
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                PillButton(text = stringResource(R.string.send_done), onClick = onDone)
                BasicText(text = stringResource(R.string.send_closes), style = KiriType.caption.copy(color = colors.onSurfaceMuted))
            }
        }
        if (wide) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(40.dp),
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxHeight()) { code() }
                steps(Modifier.weight(1.1f).verticalScroll(rememberScrollState()))
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            ) {
                code()
                Spacer(Modifier.height(20.dp))
                steps(Modifier.fillMaxWidth())
            }
        }
    }
}

/** A step of what to do, after its number in a circle. */
@Composable
private fun Step(number: Int, text: String) {
    val colors = KiriTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.card),
        ) { BasicText(number.toString(), style = KiriType.body.copy(color = colors.onSurface)) }
        Spacer(Modifier.width(14.dp))
        BasicText(text = text, style = KiriType.body.copy(color = colors.onSurface), modifier = Modifier.weight(1f))
    }
}

/**
 * The code a phone's camera reads to open [address]: dark on white whatever the theme, as a
 * camera reads best, with the quiet margin around it that the code asks for. Blank until the
 * address is known.
 */
@Composable
private fun QrBox(address: String?, modifier: Modifier) {
    val qr = remember(address) { address?.let { runCatching { QrCode.encodeText(it, QrCode.Ecc.MEDIUM) }.getOrNull() } }
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(18.dp)
            .clearAndSetSemantics { }
            .drawWithCache {
                val code = qr
                val cells = code?.size ?: 1
                val cell = size.minDimension / cells
                // One path for every dark square, made once for each code.
                val path = Path()
                if (code != null) {
                    for (y in 0 until cells) {
                        for (x in 0 until cells) {
                            if (code.getModule(x, y)) {
                                path.addRect(androidx.compose.ui.geometry.Rect(Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f)))
                            }
                        }
                    }
                }
                onDrawBehind { if (code != null) drawPath(path, Color(0xFF111418)) }
            },
    )
}

private const val RETRY_MILLIS = 3_000L
private const val ARRIVED_SHOWN = 4
private val ArrivedTile = 120.dp
private val ArrivedGap = 10.dp

/** What to say when a video was not kept. */
internal fun videoRefusal(why: VideoAdded): Int = when (why) {
    VideoAdded.UNPLAYABLE -> R.string.video_failed_unplayable
    VideoAdded.TOO_LARGE -> R.string.video_failed_too_large
    VideoAdded.NOT_VIDEO, VideoAdded.ADDED -> R.string.video_failed_not_video
}
