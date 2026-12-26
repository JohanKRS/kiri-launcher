package io.github.johankrs.kiri.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.look.PicturePlace
import io.github.johankrs.kiri.core.look.PicturePlaceKind
import io.github.johankrs.kiri.core.look.PicturePlaces
import io.github.johankrs.kiri.data.DevicePicture
import io.github.johankrs.kiri.data.MediaPictures
import io.github.johankrs.kiri.data.PictureAccess
import io.github.johankrs.kiri.data.PictureAlbum
import io.github.johankrs.kiri.data.TvPictureSource
import io.github.johankrs.kiri.data.pictureAppIntent
import io.github.johankrs.kiri.data.pictures
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * Choosing pictures for the TV's wallpapers. Many TVs have no gallery and no screen to pick a
 * file from, so Kiri lists the pictures of the TV and its USB drives itself, by where they are
 * (Downloads, the camera, a drive...), once it is allowed to see them. OK marks as many as the
 * person likes, and "Add" keeps a copy of each among the person's pictures ([PictureAlbum]);
 * [onAdded] comes once some were kept.
 *
 * Beside the places: sending from a phone ([onSend]), which needs nothing on either side, and
 * a gallery or file manager of the TV, where there is a real one.
 */
@Composable
fun TvPictureScreen(
    onAdded: () -> Unit,
    onSend: () -> Unit,
    onBack: () -> Unit,
    source: TvPictureSource? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pictures = source ?: remember(context) { MediaPictures(context) }
    val album = remember(context) { PictureAlbum.of(context) }
    var failed by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    // Goes up when the permission comes back, to read the pictures again.
    var asked by remember { mutableIntStateOf(0) }

    val keep: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty() && !adding) {
            adding = true
            failed = false
            scope.launch {
                val kept = album.addAll(uris)
                adding = false
                if (kept > 0) onAdded() else failed = true
            }
        }
    }
    val otherApp = remember(context) { context.pictureAppIntent() }
    val fromApp = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        keep(result.data.pictures())
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { asked++ }
    val request: () -> Unit = {
        runCatching { askPermission.launch(pictures.permissions) }.onFailure { failed = true }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        var paused = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) paused = true
            if (paused && event == Lifecycle.Event.ON_RESUME) {
                // Grants and the set of accessible photos can change outside the app.
                paused = false
                asked++
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val access = remember(pictures, asked) { pictures.access() }
    val allowed = access != PictureAccess.NONE
    val canAsk = remember(pictures) { pictures.canAsk }
    var found by remember(pictures, asked) { mutableStateOf<List<DevicePicture>?>(null) }
    var place by remember { mutableStateOf<String?>(null) }
    val marked = remember { mutableStateListOf<Uri>() }
    var focused by remember { mutableStateOf<DevicePicture?>(null) }
    LaunchedEffect(pictures, asked) {
        val current = if (allowed) pictures.list() else emptyList()
        currentCoroutineContext().ensureActive()
        if (marked.isNotEmpty()) marked.retainAll(current.mapTo(HashSet()) { it.uri })
        if (place != null && current.none { it.place.key == place }) place = null
        focused = null
        found = current
    }
    val byPlace = remember(found) { found.orEmpty().groupBy { it.place } }
    val places = remember(byPlace) { PicturePlaces.sorted(byPlace.keys) }
    val shown = remember(found, place) {
        if (place == null) found.orEmpty() else byPlace.entries.firstOrNull { it.key.key == place }?.value.orEmpty()
    }
    val room = settingsRoom()
    val wide = room.width >= 720.dp

    SettingsScaffold(title = stringResource(R.string.pick_title), onBack = onBack, focusFirst = true) {
        val rail: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (allowed) {
                    val limited = access == PictureAccess.SELECTED
                    RailItem(
                        Glyph.GRID, stringResource(if (limited) R.string.pick_selected else R.string.pick_all),
                        found?.size, place == null,
                    ) { place = null }
                    if (limited && canAsk) {
                        RailItem(
                            Glyph.EDIT, stringResource(R.string.pick_change), null,
                            selected = false, selectOnFocus = false, onSelect = request,
                        )
                    }
                    for (one in places) {
                        RailItem(
                            glyph = placeGlyph(one.kind),
                            label = placeName(one),
                            count = byPlace[one]?.size,
                            selected = place == one.key,
                        ) { place = one.key }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                RailItem(Glyph.PHONE, stringResource(R.string.pick_from_phone), null, selected = false, selectOnFocus = false, onSelect = onSend)
                if (otherApp != null) {
                    RailItem(Glyph.FOLDER, stringResource(R.string.pick_other_app), null, selected = false, selectOnFocus = false) {
                        runCatching { fromApp.launch(otherApp) }
                    }
                }
            }
        }
        val content: @Composable ColumnScope.() -> Unit = {
            if (!allowed) {
                NotAllowed(
                    canAsk = canAsk,
                    onAsk = request,
                    onSend = onSend,
                )
            } else {
                Pictures(
                    found = found,
                    shown = shown,
                    marked = marked,
                    failed = failed,
                    adding = adding,
                    wide = wide,
                    source = pictures,
                    focused = focused,
                    onFocused = { focused = it },
                    onMark = { picture ->
                        failed = false
                        if (!marked.remove(picture.uri)) marked += picture.uri
                    },
                    onAdd = { keep(marked.toList()) },
                )
            }
        }
        if (wide) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                rail(Modifier.width(230.dp).fillMaxHeight().verticalScroll(rememberScrollState()))
                Column(Modifier.weight(1f).fillMaxHeight(), content = content)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                rail(Modifier.fillMaxWidth().heightIn(max = room.height * 0.38f).verticalScroll(rememberScrollState()))
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().weight(1f), content = content)
            }
        }
    }
}

/** The pictures of the place chosen, to mark, with "Add" above them and what the one with the focus is below. */
@Composable
private fun ColumnScope.Pictures(
    found: List<DevicePicture>?,
    shown: List<DevicePicture>,
    marked: List<Uri>,
    failed: Boolean,
    adding: Boolean,
    wide: Boolean,
    source: TvPictureSource,
    focused: DevicePicture?,
    onFocused: (DevicePicture) -> Unit,
    onMark: (DevicePicture) -> Unit,
    onAdd: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        BasicText(
            text = stringResource(if (failed) R.string.pick_failed else R.string.pick_hint),
            style = KiriType.caption.copy(color = KiriTheme.colors.onSurfaceMuted),
            modifier = Modifier.weight(1f).padding(start = 4.dp, end = 12.dp),
        )
        PillButton(
            text = when {
                adding -> stringResource(R.string.pick_adding)
                marked.isEmpty() -> stringResource(R.string.pictures_add)
                else -> pluralStringResource(R.plurals.pick_add, marked.size, marked.size)
            },
            enabled = found != null && marked.isNotEmpty() && !adding,
            onClick = onAdd,
        )
    }
    val list = found
    when {
        list == null -> Spacer(Modifier.weight(1f))
        list.isEmpty() || shown.isEmpty() -> {
            BasicText(
                text = stringResource(if (list.isEmpty()) R.string.pick_none else R.string.pick_none_here),
                style = KiriType.body.copy(color = KiriTheme.colors.onSurfaceMuted),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp).weight(1f),
            )
        }
        else -> LazyVerticalGrid(
            columns = if (wide) GridCells.Fixed(4) else GridCells.Adaptive(150.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            // Room for a tile that grows with the focus.
            contentPadding = PaddingValues(6.dp),
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            items(shown, key = { it.uri.toString() }) { picture ->
                PictureTile(
                    key = picture,
                    load = { source.thumbnail(picture.uri, 320, 180) },
                    marked = picture.uri in marked,
                    description = picture.name,
                    onFocused = { onFocused(picture) },
                    onClick = { onMark(picture) },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(12.dp)) }
        }
    }
    // What the picture with the focus is, under the grid.
    val about = focused?.takeIf { it in shown }
    BasicText(
        text = about?.let { "${it.name} · ${dateOf(it.modified)} · ${placeName(it.place)}" }.orEmpty(),
        style = KiriType.caption.copy(color = KiriTheme.colors.onSurfaceMuted),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
    )
}

/** Kiri may not see the pictures: asked for where it can be, sending from a phone where not. */
@Composable
private fun NotAllowed(canAsk: Boolean, onAsk: () -> Unit, onSend: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        if (canAsk) {
            SettingsLinkRow(
                title = stringResource(R.string.pick_allow),
                summary = stringResource(R.string.pick_allow_summary),
                onClick = onAsk,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            BasicText(
                text = stringResource(R.string.pick_not_here),
                style = KiriType.body.copy(color = KiriTheme.colors.onSurface),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            PillButton(text = stringResource(R.string.send_title), onClick = onSend)
        }
    }
}

/**
 * One place in the list on the side. With [selectOnFocus], the remote only has to rest on it
 * for its pictures to show, as tabs of a TV do; the others are opened with OK.
 */
@Composable
private fun RailItem(
    glyph: Glyph,
    label: String,
    count: Int?,
    selected: Boolean,
    selectOnFocus: Boolean = true,
    onSelect: () -> Unit,
) {
    val colors = KiriTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (selected) Modifier.background(colors.card) else Modifier)
            .onFocusChanged { if (it.isFocused && selectOnFocus && !selected) onSelect() }
            .selectable(selected = selected, role = Role.Tab, onClick = onSelect)
            .heightIn(min = 46.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        GlyphIcon(glyph, if (selected) colors.onSurface else colors.onSurfaceMuted, Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        BasicText(
            text = label,
            style = KiriType.body.copy(color = if (selected) colors.onSurface else colors.onSurfaceMuted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Spacer(Modifier.width(8.dp))
            BasicText(text = count.toString(), style = KiriType.caption.copy(color = colors.onSurfaceMuted))
        }
    }
}

private fun placeGlyph(kind: PicturePlaceKind): Glyph = when (kind) {
    PicturePlaceKind.DOWNLOADS -> Glyph.DOWNLOAD
    PicturePlaceKind.PICTURES -> Glyph.FOLDER
    PicturePlaceKind.CAMERA -> Glyph.CAMERA
    PicturePlaceKind.SCREENSHOTS -> Glyph.SCREENSHOT
    PicturePlaceKind.FOLDER -> Glyph.FOLDER
    PicturePlaceKind.DRIVE -> Glyph.DRIVE
}

@Composable
private fun placeName(place: PicturePlace): String = when (place.kind) {
    PicturePlaceKind.DOWNLOADS -> stringResource(R.string.pick_downloads)
    PicturePlaceKind.PICTURES -> stringResource(R.string.pick_pictures)
    PicturePlaceKind.CAMERA -> stringResource(R.string.pick_camera)
    PicturePlaceKind.SCREENSHOTS -> stringResource(R.string.pick_screenshots)
    PicturePlaceKind.FOLDER -> place.name
    PicturePlaceKind.DRIVE -> place.name.ifBlank { stringResource(R.string.pick_drive) }
}

private fun dateOf(millis: Long): String =
    if (millis <= 0L) "" else DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))
