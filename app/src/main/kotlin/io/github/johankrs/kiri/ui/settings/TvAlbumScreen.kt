package io.github.johankrs.kiri.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
 * on screen now says so, and OK on one opens it larger, to show it now, delete it, or start
 * marking several to delete at once. With two or more, they take turns as the wallpaper (see
 * [WallpaperRotation]). [onShown] comes when one is put on screen, for the wallpaper to be the
 * person's pictures.
 *
 * Deleting only lets Kiri's copy go: the picture stays wherever it came from.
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
    val grid = rememberLazyGridState()
    // The picture open larger, if any.
    var open by remember { mutableStateOf<String?>(null) }
    // Marking several to delete at once, and which.
    var marking by remember { mutableStateOf(false) }
    var marked by remember { mutableStateOf(emptySet<String>()) }
    var headerFocused by remember { mutableStateOf(false) }
    // Where the focus goes once a panel closes or pictures go: a picture, or the tile that adds.
    var refocus by remember { mutableStateOf<String?>(null) }
    val addTile = remember { FocusRequester() }

    fun close() {
        refocus = open
        open = null
    }

    fun stopMarking() {
        // From the buttons above, which go with it, the focus comes down to the pictures.
        if (headerFocused) refocus = marked.firstOrNull { it in pictures } ?: pictures.firstOrNull() ?: ADD
        marking = false
        marked = emptySet()
    }

    // The focus lands where the first that went was: on the one after it, or the one before.
    fun delete(gone: Set<String>) {
        val at = pictures.indexOfFirst { it in gone }
        val left = pictures.filter { it !in gone }
        val next = left.getOrNull(at) ?: left.lastOrNull()
        refocus = next ?: ADD
        scope.launch {
            album.removeAll(gone)
            // Out of sight, it is brought into it first: the grid's first item is the tile that adds.
            if (next != null && grid.layoutInfo.visibleItemsInfo.none { it.key == next }) {
                grid.scrollToItem(left.indexOf(next) + 1)
            }
        }
    }

    BackHandler(enabled = open != null) { close() }
    BackHandler(enabled = open == null && marking) { stopMarking() }
    LaunchedEffect(refocus) {
        if (refocus == ADD) {
            withFrameNanos { }
            runCatching { addTile.requestFocus() }
            refocus = null
        }
    }
    val wide = LocalConfiguration.current.screenWidthDp >= 720

    Box(Modifier.fillMaxSize()) {
        SettingsScaffold(title = stringResource(R.string.pictures_title), onBack = onBack, focusFirst = true) {
            // One height for the line above the pictures, so they stay put when marking starts.
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = 4.dp, end = 6.dp, bottom = 6.dp),
            ) {
                if (marking) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { headerFocused = it.hasFocus },
                    ) {
                        BasicText(
                            text = stringResource(R.string.pictures_mark_hint),
                            style = KiriType.body.copy(color = colors.onSurface),
                            modifier = Modifier.weight(1f),
                        )
                        PillButton(
                            text = if (marked.isEmpty()) {
                                stringResource(R.string.pictures_remove)
                            } else {
                                pluralStringResource(R.plurals.pictures_remove_marked, marked.size, marked.size)
                            },
                            enabled = marked.isNotEmpty(),
                            onClick = {
                                delete(marked)
                                marking = false
                                marked = emptySet()
                            },
                        )
                        PillButton(text = stringResource(R.string.pictures_cancel), strong = false, onClick = { stopMarking() })
                    }
                } else {
                    BasicText(
                        text = if (pictures.isEmpty()) {
                            stringResource(R.string.pictures_empty)
                        } else {
                            pluralStringResource(R.plurals.pictures_count, pictures.size, pictures.size) + ". " + stringResource(R.string.pictures_turns)
                        },
                        style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                    )
                }
            }
            LazyVerticalGrid(
                state = grid,
                columns = if (wide) GridCells.Fixed(4) else GridCells.Adaptive(150.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(6.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = ADD) {
                    AddPictureTile(
                        label = stringResource(R.string.pictures_add),
                        onClick = onAdd,
                        enabled = !marking,
                        modifier = Modifier.focusRequester(addTile),
                    )
                }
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
                        marked = marking && id in marked,
                        badge = if (id == now) stringResource(R.string.pictures_now) else null,
                        onClick = {
                            if (marking) {
                                marked = if (id in marked) marked - id else marked + id
                            } else {
                                open = id
                            }
                        },
                        modifier = Modifier.focusRequester(tile),
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(16.dp)) }
            }
        }

        val shown = open
        if (shown != null) {
            PicturePanel(
                id = shown,
                load = { album.thumbnail(shown, 800, 450) },
                onScreen = shown == now,
                onShow = {
                    rotation.show(shown)
                    onShown()
                    close()
                },
                onDelete = {
                    open = null
                    delete(setOf(shown))
                },
                onMark = {
                    refocus = shown
                    open = null
                    marked = setOf(shown)
                    marking = true
                },
            )
        }
    }
}

/**
 * One picture larger, over the others, with what can be done with it in a column beside it.
 * The focus starts on the first that can be pressed and stays among them until Back or a choice.
 */
@Composable
private fun PicturePanel(
    id: String,
    load: suspend () -> ImageBitmap?,
    onScreen: Boolean,
    onShow: () -> Unit,
    onDelete: () -> Unit,
    onMark: () -> Unit,
) {
    val colors = KiriTheme.colors
    val picture by produceState<ImageBitmap?>(null, id) { value = load() }
    val first = remember { FocusRequester() }
    LaunchedEffect(id) {
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            // Touches around the panel stop here instead of reaching the pictures under it.
            .pointerInput(Unit) { },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface)
                .padding(24.dp),
        ) {
            Box(
                Modifier
                    .width(PanelPicture)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.onSurface.copy(alpha = 0.08f)),
            ) {
                picture?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
            Spacer(Modifier.width(24.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .width(PanelActions)
                    // The arrows never leave the panel for the pictures under it.
                    .focusProperties { onExit = { cancelFocusChange() } }
                    .focusGroup(),
            ) {
                PillButton(
                    text = stringResource(if (onScreen) R.string.pictures_on_screen else R.string.pictures_show_now),
                    onClick = onShow,
                    enabled = !onScreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (onScreen) Modifier else Modifier.focusRequester(first)),
                )
                PillButton(
                    text = stringResource(R.string.pictures_remove),
                    onClick = onDelete,
                    strong = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (onScreen) Modifier.focusRequester(first) else Modifier),
                )
                PillButton(text = stringResource(R.string.pictures_mark), onClick = onMark, strong = false, modifier = Modifier.fillMaxWidth())
                BasicText(
                    text = stringResource(R.string.pictures_remove_note),
                    style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
                )
            }
        }
    }
}

/** The key of the tile that adds, among the pictures' ids (which never start with a plus). */
private const val ADD = "+add"
private val PanelPicture = 400.dp
private val PanelActions = 250.dp
