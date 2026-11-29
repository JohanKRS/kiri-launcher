package io.github.johankrs.kiri.ui.settings

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.data.VideoAdded
import io.github.johankrs.kiri.data.VideoWallpaper
import io.github.johankrs.kiri.data.pictureAppIntent
import io.github.johankrs.kiri.data.pictures
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import kotlinx.coroutines.launch

/**
 * The person's video for the TV's wallpaper ([VideoWallpaper]): its first frame and what it is
 * (how sharp, how long, how large), sending one from a phone ([onSend]), or opening one from an
 * app of the TV where there is one. [shown] says whether it is the wallpaper now; [onShow] makes
 * it so, and comes too when a video was opened here.
 */
@Composable
fun TvVideoScreen(shown: Boolean, onShow: () -> Unit, onSend: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = KiriTheme.colors
    val scope = rememberCoroutineScope()
    val videos = remember(context) { VideoWallpaper.of(context) }
    val video by videos.video.collectAsState()
    var refused by remember { mutableStateOf<VideoAdded?>(null) }
    var adding by remember { mutableStateOf(false) }
    val otherApp = remember(context) { context.pictureAppIntent(type = "video/*", several = false) }
    val fromApp = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data.pictures().firstOrNull() ?: return@rememberLauncherForActivityResult
        adding = true
        scope.launch {
            val added = videos.add(uri)
            adding = false
            refused = added.takeIf { it != VideoAdded.ADDED }
            if (added == VideoAdded.ADDED) onShow()
        }
    }
    val wide = LocalConfiguration.current.screenWidthDp >= 720

    SettingsScaffold(title = stringResource(R.string.video_title), onBack = onBack, focusFirst = true) {
        val picture: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier) {
                val now = video
                if (now == null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card),
                    ) { GlyphIcon(Glyph.PICTURE, colors.onSurfaceMuted, Modifier.size(44.dp)) }
                    Spacer(Modifier.height(12.dp))
                    BasicText(text = stringResource(R.string.video_none), style = KiriType.body.copy(color = colors.onSurface))
                } else {
                    PictureTile(
                        key = now.id,
                        load = { videos.poster(now, 640, 360)?.asImageBitmap() },
                        badge = if (shown) stringResource(R.string.video_is_wallpaper) else null,
                        onClick = { if (!shown) onShow() },
                    )
                    Spacer(Modifier.height(12.dp))
                    BasicText(
                        text = stringResource(R.string.video_info, now.sharpness, now.seconds, Formatter.formatShortFileSize(context, now.bytes)),
                        style = KiriType.body.copy(color = colors.onSurface),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!shown) PillButton(text = stringResource(R.string.video_show), onClick = onShow)
                        PillButton(
                            text = stringResource(R.string.video_remove),
                            onClick = { scope.launch { videos.remove() } },
                            strong = false,
                        )
                    }
                }
                val why = refused
                if (why != null) {
                    Spacer(Modifier.height(10.dp))
                    BasicText(text = stringResource(videoRefusal(why)), style = KiriType.body.copy(color = colors.onSurface))
                }
            }
        }
        val ways: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier) {
                SettingsGroup {
                    SettingsLinkRow(
                        title = stringResource(R.string.video_send),
                        summary = stringResource(R.string.video_send_summary),
                        onClick = onSend,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (otherApp != null) {
                        SettingsLinkRow(
                            title = stringResource(R.string.video_other_app),
                            summary = stringResource(R.string.video_other_app_summary),
                            onClick = { if (!adding) runCatching { fromApp.launch(otherApp) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                BasicText(
                    text = stringResource(R.string.video_about),
                    style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                )
            }
        }
        if (wide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                ways(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                picture(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(6.dp)) {
                ways(Modifier.fillMaxWidth())
                Spacer(Modifier.height(16.dp))
                picture(Modifier.fillMaxWidth())
            }
        }
    }
}
