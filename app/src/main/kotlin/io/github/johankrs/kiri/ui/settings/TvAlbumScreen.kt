package io.github.johankrs.kiri.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.data.PictureAlbum
import io.github.johankrs.kiri.data.WallpaperRotation
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import kotlinx.coroutines.launch

/**
 * The person's pictures on the TV ([PictureAlbum]): the first tile adds more ([onAdd]), the one
 * on screen now says so, and OK on one offers to show it now or to take it out. With two or
 * more, they take turns as the wallpaper (see [WallpaperRotation]). [onShown] comes when one is
 * put on screen, for the wallpaper to be the person's pictures.
 */
@Composable
fun TvAlbumScreen(onAdd: () -> Unit, onShown: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = KiriTheme.colors
    val scope = rememberCoroutineScope()
    val album = remember(context) { PictureAlbum.of(context) }
    val rotation = remember(context) { WallpaperRotation.of(context) }
    val pictures by album.pictures.collectAsState()
    val now by rotation.current.collectAsState(rotation.now())
    // The picture whose actions are open, and the one to give the focus back to once they close.
    var open by remember { mutableStateOf<String?>(null) }
    var refocus by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = open != null) {
        refocus = open
        open = null
    }
    val wide = LocalConfiguration.current.screenWidthDp >= 720

    SettingsScaffold(title = stringResource(R.string.pictures_title), onBack = onBack, focusFirst = true) {
        BasicText(
            text = if (pictures.isEmpty()) {
                stringResource(R.string.pictures_empty)
            } else {
                pluralStringResource(R.plurals.pictures_count, pictures.size, pictures.size) + ". " + stringResource(R.string.pictures_turns)
            },
            style = KiriType.caption.copy(color = colors.onSurfaceMuted),
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
        )
        LazyVerticalGrid(
            columns = if (wide) GridCells.Fixed(4) else GridCells.Adaptive(150.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(6.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "add") { AddPictureTile(stringResource(R.string.pictures_add), onAdd) }
            items(pictures, key = { it }) { id ->
                val tile = remember { FocusRequester() }
                LaunchedEffect(refocus) {
                    if (refocus == id) {
                        withFrameNanos { }
                        runCatching { tile.requestFocus() }
                        refocus = null
                    }
                }
                PictureTile(
                    key = id,
                    load = { album.thumbnail(id, 320, 180) },
                    badge = if (id == now) stringResource(R.string.pictures_now) else null,
                    onClick = { open = id },
                    modifier = Modifier.focusRequester(tile),
                ) {
                    if (open == id) {
                        Actions(
                            onShow = {
                                rotation.show(id)
                                onShown()
                                refocus = id
                                open = null
                            },
                            onRemove = {
                                open = null
                                scope.launch { album.remove(id) }
                            },
                            onLeave = { if (open == id) open = null },
                        )
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(16.dp)) }
        }
    }
}

/** What can be done with one picture, over it: the focus goes to the first, and leaving closes them. */
@Composable
private fun Actions(onShow: () -> Unit, onRemove: () -> Unit, onLeave: () -> Unit) {
    val first = remember { FocusRequester() }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f)),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .padding(8.dp)
                .onFocusChanged { state ->
                    if (state.hasFocus) entered = true else if (entered) onLeave()
                },
        ) {
            PillButton(text = stringResource(R.string.pictures_show_now), onClick = onShow, modifier = Modifier.focusRequester(first))
            PillButton(text = stringResource(R.string.pictures_remove), onClick = onRemove, strong = false)
        }
    }
}
