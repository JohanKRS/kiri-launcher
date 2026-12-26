package io.github.johankrs.kiri.ui.tv

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.scrollToIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.tv.TvAllPlacement
import io.github.johankrs.kiri.core.tv.TvAllSelection
import io.github.johankrs.kiri.core.tv.TvArrange
import io.github.johankrs.kiri.core.tv.TvArrangement
import io.github.johankrs.kiri.core.tv.TvBanner
import io.github.johankrs.kiri.core.tv.TvBox
import io.github.johankrs.kiri.core.tv.TvConsoles
import io.github.johankrs.kiri.core.tv.TvDirection
import io.github.johankrs.kiri.core.tv.TvFocus
import io.github.johankrs.kiri.core.tv.TvHomeItems
import io.github.johankrs.kiri.core.tv.TvItem
import io.github.johankrs.kiri.core.tv.TvLook
import io.github.johankrs.kiri.core.tv.TvNameShow
import io.github.johankrs.kiri.core.tv.TvPlacement
import io.github.johankrs.kiri.core.tv.TvReading
import io.github.johankrs.kiri.core.tv.TvSettings
import io.github.johankrs.kiri.core.tv.TvWallpaper
import io.github.johankrs.kiri.core.tv.TvWidget
import io.github.johankrs.kiri.core.tv.TvWidgetKind
import io.github.johankrs.kiri.core.tv.TvWidgets
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.data.TvInput
import io.github.johankrs.kiri.ui.LocalOutOfSight
import io.github.johankrs.kiri.ui.theme.Backdrop
import io.github.johankrs.kiri.ui.theme.LocalBackdrop
import io.github.johankrs.kiri.widgets.market.MarketRow
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The key of the gear at the top, and of "All apps", the last place on the home screen. */
private const val GEAR = "@gear"

/**
 * The shadow of a banner (units): how far it fades, how much lower it falls and how dark it is
 * under the banner (at the banner's edge, half of it). With the focus a wider one comes in too.
 */
private const val BANNER_SHADOW_BLUR = 4f
private const val BANNER_SHADOW_DROP = 3f
private const val BANNER_SHADOW = 0.4f
private const val BANNER_LIFT_BLUR = 9f
private const val BANNER_LIFT_DROP = 7f
private const val BANNER_LIFT_SHADOW = 0.26f

internal const val ALL_APPS = "@all"

/** The key of the menu that adds a widget. */
private const val ADD_WIDGET = "@addWidget"

/** One place of the TV's home screen as it is drawn, with its name in the person's language. */
@Immutable
internal class TvShown(
    val key: String,
    val item: TvItem?,
    val name: String,
    val art: BannerArt,
    val app: AppEntry? = null,
    val input: TvInput? = null,
)

/** How [item] is drawn, or null while what it is is not known (or no longer there). */
internal fun shownOf(
    item: TvItem,
    appsByKey: Map<String, AppEntry>,
    inputsById: Map<String, TvInput>?,
    tv: TvSettings,
): TvShown? = when (item) {
    is TvItem.App -> appsByKey[item.appKey]?.let { app ->
        val art = if (tv.bannerOf(item) == TvBanner.Kiri) BannerArt.AppGlass(app) else BannerArt.AppOwn(app)
        TvShown(item.key, item, app.label, art, app = app)
    }
    is TvItem.Input -> inputsById?.get(item.inputId)?.let { input ->
        val name = tv.inputNames[input.id] ?: input.ownName
        TvShown(item.key, item, name, inputArt(tv.bannerOf(item), input, name), input = input)
    }
}

/** The banner of an input: the one chosen for it, or the drawing its kind has. */
internal fun inputArt(banner: TvBanner?, input: TvInput, name: String): BannerArt {
    when (banner) {
        is TvBanner.Console -> TvConsoles.byId(banner.consoleId)?.let { return BannerArt.ConsoleArt(it, banner.style) }
        is TvBanner.Drawn -> return BannerArt.Drawn(banner.glyph, banner.color, name, input.ownName)
        else -> Unit
    }
    val own = TvBanner.forInput(input.kind)
    return BannerArt.Drawn(own.glyph, own.color, name, input.ownName)
}

/** Offers one action without taking DPAD focus away from the next available card. */
class TvUndo(val key: String, val hidden: Boolean, val perform: (after: () -> Unit) -> Unit)

/** What the TV's home screen asks of the launcher. */
class TvHomeActions(
    /** Opens an app; the rectangle is where its banner is on the screen, in pixels, when known. */
    val launch: (AppEntry, Rect?) -> Unit,
    /** Shows the input; false when the TV would not. */
    val watch: (TvInput) -> Boolean,
    val openSettings: () -> Unit,
    /** Changes what is on the home screen; `start` is what it is while nothing was saved. */
    val editHome: (start: TvHomeItems, change: (TvHomeItems) -> TvHomeItems) -> Unit,
    val setBanner: (TvItem, TvBanner?) -> Unit,
    /** The name the person typed for an app (by `AppEntry.key`) or an input, cleaned; null for its own again. */
    val setAppName: (AppEntry, String?) -> Unit,
    val setInputName: (TvInput, String?) -> Unit,
    val hide: (AppEntry) -> Unit,
    val info: (AppEntry) -> Unit,
    val store: (AppEntry) -> Unit,
    val uninstall: (AppEntry) -> Unit,
    val canUninstall: (AppEntry) -> Boolean,
    /** Changes the widgets over the home screen, from what is saved now. */
    val editWidgets: ((TvWidgets) -> TvWidgets) -> Unit,
    /** Opens the settings of a widget that has some. */
    val openWidgetSettings: (TvWidgetKind) -> Unit,
)

internal enum class TvLayer { HOME, ALL, MENU, EDITOR }

/** A menu that is open: about the place [key], opened from [from], beside [anchor] (units). */
internal class MenuOpen(val key: String, val from: TvLayer, val anchor: TvBox) {
    val targets = TvTargets()
}

internal class EditorOpen(val key: String, val from: TvLayer) {
    val targets = TvTargets()
}

private class Toast(val text: String)

/** Holding OK: it opens the menu instead of the item, once held as long as a long press. */
private class OkHold {
    var down = false
    var held = false
    // Menu changes meaning only while a reversible edit is offered.
    var menuForUndo: Boolean? = null
    var job: Job? = null

    fun cancel() {
        job?.cancel()
        job = null
        down = false
        held = false
        menuForUndo = null
    }
}

/**
 * The home screen of a TV: the banners the person chose, in a grid or a carousel over a
 * wallpaper, "All apps" as the last of them, and the gear for the settings at the top.
 *
 * Everything is moved with the remote: the arrows move the focus where it looks like it goes,
 * OK opens, holding OK opens the menu of the banner. [active] is false while something else
 * (the settings) is over it: then it takes no key and gives up the focus.
 *
 * [inputs] and [tvAppKeys] are null while they are being read. [homeTick] changes when Home is
 * pressed: everything closes and the focus goes back to the first banner.
 */
@Composable
fun TvHome(
    apps: List<AppEntry>,
    inputs: List<TvInput>?,
    tvAppKeys: Set<String>?,
    tv: TvSettings,
    repository: AppRepository?,
    active: Boolean,
    homeTick: Int,
    actions: TvHomeActions,
    marketRows: @Composable () -> List<MarketRow>?,
    modifier: Modifier = Modifier,
    undo: TvUndo? = null,
    homeVisible: () -> Boolean = { true },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val outOfSight = LocalOutOfSight.current
    val look = tv.look

    // Before both queries return the only card can be a temporary "All apps".
    // A reader that starts there follows it to the bottom when favorites arrive.
    // An empty *loaded* catalog still needs this button and the settings.
    val loadingHome = inputs == null || tvAppKeys == null
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    val inputsById = remember(inputs) { inputs?.associateBy { it.id } }
    // The first home screen: the TV's inputs, then the first apps made for a TV.
    val start = remember(inputs, tvAppKeys, apps) {
        if (inputs == null || tvAppKeys == null || apps.isEmpty()) {
            null
        } else {
            TvHomeItems.firstRun(inputs.map { it.id }, apps.filter { it.key in tvAppKeys }.map { it.key })
        }
    }
    // Saved once, so apps installed afterwards never come in on their own.
    LaunchedEffect(start, tv.home == null) {
        if (tv.home == null && start != null) actions.editHome(start) { it }
    }
    // A change shows at once; what is saved catches up a moment later.
    var pending by remember { mutableStateOf<TvHomeItems?>(null) }
    LaunchedEffect(tv.home) { if (pending != null && tv.home == pending) pending = null }
    val saved = pending ?: tv.home ?: start ?: TvHomeItems.EMPTY
    val home = remember(saved, appsByKey, inputsById) {
        saved.present(
            isApp = if (appsByKey.isEmpty()) null else ({ key: String -> key in appsByKey }),
            isInput = inputsById?.let { known -> { id: String -> id in known } },
        )
    }
    val changeHome: ((TvHomeItems) -> TvHomeItems) -> Unit = { edit ->
        val next = edit(pending ?: tv.home ?: start ?: TvHomeItems.EMPTY)
        pending = next
        actions.editHome(start ?: TvHomeItems.EMPTY) { next }
    }
    // The widgets, the same way: a change shows at once.
    var pendingWidgets by remember { mutableStateOf<TvWidgets?>(null) }
    LaunchedEffect(tv.widgets) { if (pendingWidgets != null && tv.widgets == pendingWidgets) pendingWidgets = null }
    val widgets = pendingWidgets ?: tv.widgets
    val changeWidgets: ((TvWidgets) -> TvWidgets) -> Unit = { edit ->
        val next = edit(pendingWidgets ?: tv.widgets)
        pendingWidgets = next
        actions.editWidgets { next }
    }

    val allLabel = stringResource(R.string.tv_all_apps)
    val shown = remember(home, appsByKey, inputsById, tv, allLabel) {
        home.items.mapNotNull { shownOf(it, appsByKey, inputsById, tv) } +
            TvShown(ALL_APPS, null, allLabel, BannerArt.AllApps(allLabel))
    }
    var layer by remember { mutableStateOf(TvLayer.HOME) }
    var menu by remember { mutableStateOf<MenuOpen?>(null) }
    var editor by remember { mutableStateOf<EditorOpen?>(null) }
    val allOpen = layer == TvLayer.ALL || menu?.from == TvLayer.ALL || editor?.from == TvLayer.ALL
    // Do not build a second catalog while the launcher is showing only favorites.
    val allShown = remember(allOpen, apps, inputs, tv) {
        if (!allOpen) return@remember emptyList<TvShown>() to emptyList()
        inputs.orEmpty().map { input ->
            val item = TvItem.Input(input.id)
            val name = tv.inputNames[input.id] ?: input.ownName
            TvShown(item.key, item, name, inputArt(tv.bannerOf(item), input, name), input = input)
        } to apps.map { app ->
            val item = TvItem.App(app.key)
            TvShown(item.key, item, app.label, BannerArt.AppOwn(app), app = app)
        }
    }

    var focusKey by rememberSaveable { mutableStateOf<String?>(null) }
    var onGear by rememberSaveable { mutableStateOf(false) }
    // The key of the widget with the focus; null while it is on a banner.
    var widgetFocus by rememberSaveable { mutableStateOf<String?>(null) }
    if (widgetFocus != null && widgets.byKey(widgetFocus) == null) widgetFocus = null
    // Remote repeats (and even OK) can arrive before the next Compose frame. Read the
    // live cursor in each handler so a burst never confirms an older tile.
    val focusIndex by remember(shown) {
        derivedStateOf { shown.indexOfFirst { it.key == focusKey }.takeIf { it >= 0 } ?: 0 }
    }
    val jumps = if (allOpen) rememberTvIndex(allShown.first.size, apps) else emptyList()
    var jumping by remember(jumps) { mutableStateOf<Int?>(null) }
    var jumpTick by remember { mutableIntStateOf(0) }
    var moving by remember { mutableStateOf<String?>(null) }
    val allList = remember(allShown) { allShown.first + allShown.second }
    val allKeys = remember(allList) { allList.map { it.key } }
    var selection by remember { mutableStateOf(TvAllSelection()) }
    val allFocus by remember(allKeys) { derivedStateOf { selection.resolved(allKeys).index } }
    LaunchedEffect(allKeys) { selection = selection.resolved(allKeys) }
    fun selectAll(index: Int) {
        selection = TvAllSelection(allKeys.getOrNull(index), index)
    }
    fun jump(index: Int) {
        val target = jumps.getOrNull(index)?.target ?: return
        // Large jumps must not load every intervening page of bitmaps.
        if (kotlin.math.abs(target - allFocus) > TvAllPlacement.COLUMNS * 3) jumpTick++
        jumping = null
        selectAll(target)
    }

    var toast by remember { mutableStateOf<Toast?>(null) }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2600)
            toast = null
        }
    }
    val say: (String) -> Unit = { toast = Toast(it) }
    var restored by remember { mutableStateOf<String?>(null) }
    val canUndo = undo != null && active && moving == null && jumping == null &&
        (layer == TvLayer.HOME || layer == TvLayer.ALL)
    fun undoLast() {
        val action = undo ?: return
        val origin = layer
        action.perform {
            pending = null
            pendingWidgets = null
            if (origin == layer) restored = action.key
            say(context.getString(R.string.recent_undone))
        }
    }
    // DataStore confirms a write before its snapshot necessarily reaches this composition.
    LaunchedEffect(restored, shown, widgets, allKeys, layer) {
        val key = restored ?: return@LaunchedEffect
        when {
            layer == TvLayer.ALL && key in allKeys -> selectAll(allKeys.indexOf(key))
            layer == TvLayer.HOME && widgets.byKey(key) != null -> {
                widgetFocus = key
                onGear = false
            }
            layer == TvLayer.HOME && shown.any { it.key == key } -> {
                widgetFocus = null
                focusKey = key
                onGear = false
            }
            else -> return@LaunchedEffect
        }
        restored = null
    }
    LaunchedEffect(restored) {
        if (restored != null) {
            delay(1200)
            restored = null
        }
    }
    LaunchedEffect(undo?.key) { if (undo != null) toast = null }
    var resetTick by remember { mutableIntStateOf(0) }
    val scroll = remember { floatArrayOf(0f) }
    val resetFocus = {
        focusKey = shown.firstOrNull()?.key
        onGear = false
        widgetFocus = null
        scroll[0] = 0f
        resetTick++
    }
    val ok = remember { OkHold() }
    var lastHomeTick by remember { mutableIntStateOf(homeTick) }
    LaunchedEffect(homeTick) {
        if (homeTick != lastHomeTick) {
            lastHomeTick = homeTick
            ok.cancel()
            menu = null
            editor = null
            moving = null
            layer = TvLayer.HOME
            resetFocus()
        }
    }

    // Left alone, the banners fade back and let the wallpaper show (see TvRest).
    val rest = rememberTvRest(look, may = active && layer == TvLayer.HOME && moving == null, homeTick = homeTick)

    val rootFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var rootFocused by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (active) {
            runCatching { rootFocus.requestFocus() }
        } else {
            ok.cancel()
            // Settings opened over it: let go, so the remote moves in them and not behind them.
            if (rootFocused) focusManager.clearFocus(force = true)
        }
    }

    val keys = remember { TvKeys() }
    val renderedLayer = layer
    val holdMs = LocalViewConfiguration.current.longPressTimeoutMillis
    // The glass of the home screen shows the wallpaper behind it blurred (see TvBackdrop): the
    // TV's own wallpaper as Kiri read it, or a blurred copy of a still one of the person's.
    val system = LocalBackdrop.current
    val frost = remember { Backdrop() }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .frostOver(frost)
            .onKeyEvent { event ->
                if (!active) return@onKeyEvent false
                if (renderedLayer != layer) {
                    // Do not send a second command to the layer we just left.
                    ok.cancel()
                    return@onKeyEvent true
                }
                // The banners faded back: a key brings them back, and does only that.
                if (rest.wake(event)) return@onKeyEvent true
                if (event.key == Key.Menu) {
                    if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                        ok.menuForUndo = canUndo
                    } else if (event.type == KeyEventType.KeyUp) {
                        val intended = ok.menuForUndo
                        ok.menuForUndo = null
                        if (!event.nativeKeyEvent.isCanceled && intended == canUndo) {
                            if (canUndo) undoLast() else actions.openSettings()
                        }
                    }
                    return@onKeyEvent true
                }
                val key = event.tvKey() ?: return@onKeyEvent false
                val handler = keys.screen ?: keys.panel
                if (key == TvKey.OK) {
                    when (event.type) {
                        KeyEventType.KeyDown -> if (event.nativeKeyEvent.repeatCount == 0) {
                            ok.down = true
                            ok.held = false
                            ok.job?.cancel()
                            ok.job = scope.launch {
                                delay(holdMs)
                                if (ok.down && !ok.held) {
                                    ok.held = true
                                    handler?.hold?.invoke()
                                }
                            }
                        } else if (event.nativeKeyEvent.isLongPress && ok.down && !ok.held) {
                            ok.job?.cancel()
                            ok.held = true
                            handler?.hold?.invoke()
                        }
                        KeyEventType.KeyUp -> {
                            val pressed = ok.down && !ok.held && !event.nativeKeyEvent.isCanceled
                            ok.cancel()
                            if (pressed) handler?.ok?.invoke()
                        }
                        else -> Unit
                    }
                } else if (event.type == KeyEventType.KeyDown) {
                    key.direction()?.let { handler?.move?.invoke(it) }
                }
                true
            }
            .focusRequester(rootFocus)
            .onFocusChanged {
                rootFocused = it.isFocused
                if (!it.isFocused) ok.cancel()
            }
            .focusProperties { canFocus = active && !outOfSight() }
            .focusable(),
    ) {
        val units = readingUnits(tv.look.reading)
        val screenH = maxHeight / (maxWidth / TvArrange.WIDTH)
        val safeArea = Modifier.padding(horizontal = maxWidth * tv.look.reading.inset, vertical = maxHeight * tv.look.reading.inset)
        val withWidgets = widgets.list.isNotEmpty()
        val placement = remember(shown.size, look, focusIndex, screenH, resetTick, withWidgets) {
            TvArrange.place(shown.size, look, screenH, focusIndex, scroll[0], withWidgets).also { scroll[0] = it.scroll }
        }
        val widgetBoxes = remember(widgets, look) { TvArrange.widgets(widgets.list.map { it.width }, look.align, look.arrangement) }

        // Where a box of the screen is, in pixels: an app opens from its banner.
        val origin = Offset(constraints.maxWidth * look.reading.inset, constraints.maxHeight * look.reading.inset)
        fun pixels(box: TvBox?): Rect? = box?.let {
            Rect(units.px(it.left), units.px(it.top), units.px(it.right), units.px(it.bottom)).translate(origin)
        }

        // What each key does, as things are now. [from] is where the item is on the screen.
        fun activate(item: TvShown, from: TvBox?) {
            when {
                item.key == ALL_APPS -> {
                    layer = TvLayer.ALL
                    selectAll(0)
                }
                item.app != null -> actions.launch(item.app, pixels(from))
                item.input != null -> if (!actions.watch(item.input)) say(context.getString(R.string.tv_toast_no_input, item.name))
            }
        }

        fun openMenu(item: TvShown, from: TvLayer, anchor: TvBox) {
            if (item.item == null) return
            menu = MenuOpen(item.key, from, anchor)
            layer = TvLayer.MENU
        }

        fun openWidgetMenu(widget: TvWidget, boxes: List<TvBox>) {
            val anchor = boxes.getOrNull(widgets.list.indexOf(widget)) ?: return
            menu = MenuOpen(widget.key, TvLayer.HOME, anchor)
            layer = TvLayer.MENU
        }

        fun closeMenu() {
            val open = menu ?: return
            menu = null
            layer = open.from
        }

        fun openEditor(key: String, from: TvLayer) {
            menu = null
            editor = EditorOpen(key, from)
            layer = TvLayer.EDITOR
        }

        fun closeEditor() {
            val open = editor ?: return
            editor = null
            layer = open.from
            if (open.from == TvLayer.HOME) focusKey = open.key
        }

        fun allBox(index: Int, all: TvAllPlacement): TvBox? {
            val tile = all.tiles.getOrNull(index) ?: return null
            val moved = all.scrollFor(allFocus, screenH - ALL_TOP)
            return tile.copy(top = tile.top + ALL_TOP - moved)
        }

        val allPlaced = remember(allShown.first.size, allShown.second.size, look.reading.size) {
            TvAllPlacement.place(allShown.first.size, allShown.second.size, look.reading)
        }

        fun useBanner(index: Int, more: Boolean) {
            if (!active || layer != TvLayer.HOME || moving != null) return
            val item = shown.getOrNull(index) ?: return
            rest.touch()
            onGear = false
            widgetFocus = null
            focusKey = item.key
            val box = placement.boxes[index]
            if (more) openMenu(item, TvLayer.HOME, box) else activate(item, box)
        }

        fun useWidget(widget: TvWidget) {
            if (!active || layer != TvLayer.HOME || moving != null) return
            rest.touch()
            onGear = false
            widgetFocus = widget.key
            openWidgetMenu(widget, widgetBoxes)
        }

        fun useAll(index: Int, more: Boolean) {
            if (!active || layer != TvLayer.ALL || jumping != null) return
            val item = allList.getOrNull(index) ?: return
            val box = allBox(index, allPlaced) ?: return
            selectAll(index)
            if (more) openMenu(item, TvLayer.ALL, box) else activate(item, box)
        }

        val movingWidget = widgets.byKey(moving)
        val handler = when {
            movingWidget != null -> TvKeyActions(
                ok = {
                    moving = null
                    say(context.getString(R.string.tv_toast_dropped))
                },
                hold = { moving = null },
                move = { direction ->
                    when (direction) {
                        TvDirection.LEFT -> changeWidgets { it.moved(movingWidget.kind, -1) }
                        TvDirection.RIGHT -> changeWidgets { it.moved(movingWidget.kind, 1) }
                        else -> Unit
                    }
                },
            )
            moving != null -> TvKeyActions(
                ok = {
                    moving = null
                    say(context.getString(R.string.tv_toast_dropped))
                },
                hold = { moving = null },
                move = move@{ direction ->
                    val key = moving ?: return@move
                    val at = shown.indexOfFirst { it.key == key }
                    if (at < 0) return@move
                    // Only among the banners: "All apps" stays last.
                    val boxes = placement.boxes.mapIndexed { i, box -> box.takeIf { shown[i].key != ALL_APPS } }
                    val to = TvFocus.nearest(placement.boxes[at], boxes, direction, sameRow = true)
                    val item = shown[at].item ?: return@move
                    val target = shown.getOrNull(to)?.item ?: return@move
                    changeHome { now -> now.moved(item, now.items.indexOf(target)) }
                },
            )
            layer == TvLayer.HOME -> TvKeyActions(
                ok = {
                    val widget = widgets.byKey(widgetFocus)
                    when {
                        onGear -> actions.openSettings()
                        // A widget has no app of its own to open: OK shows what can be done with it.
                        widget != null -> openWidgetMenu(widget, widgetBoxes)
                        else -> shown.getOrNull(focusIndex)?.let { activate(it, placement.boxes.getOrNull(focusIndex)) }
                    }
                },
                hold = {
                    val widget = widgets.byKey(widgetFocus)
                    when {
                        onGear -> if (canUndo) undoLast()
                        widget != null -> openWidgetMenu(widget, widgetBoxes)
                        else -> {
                            val item = shown.getOrNull(focusIndex)
                            if (canUndo && item?.item == null) undoLast()
                            else if (item != null) openMenu(item, TvLayer.HOME, placement.boxes[focusIndex])
                        }
                    }
                },
                move = move@{ direction ->
                    if (onGear) {
                        if (direction == TvDirection.DOWN) onGear = false
                        return@move
                    }
                    // The screen is in layers: the gear, the widgets, the banners.
                    val widget = widgets.byKey(widgetFocus)
                    if (widget != null) {
                        val from = widgetBoxes.getOrNull(widgets.list.indexOf(widget)) ?: return@move
                        when (direction) {
                            TvDirection.UP -> onGear = true
                            TvDirection.DOWN -> {
                                val seen = placement.boxes.map { box -> box.takeIf { it.top >= placement.shownFrom } }
                                val to = TvFocus.nearest(from, seen, direction).takeIf { it >= 0 }
                                    ?: TvFocus.nearest(from, placement.boxes, direction)
                                if (to >= 0) {
                                    widgetFocus = null
                                    focusKey = shown[to].key
                                }
                            }
                            else -> {
                                val to = TvFocus.nearest(from, widgetBoxes, direction, sameRow = true)
                                if (to >= 0) widgetFocus = widgets.list[to].key
                            }
                        }
                        return@move
                    }
                    val from = placement.boxes.getOrNull(focusIndex) ?: return@move
                    val to = TvFocus.nearest(from, placement.boxes, direction, sameRow = true)
                    when {
                        to >= 0 -> focusKey = shown[to].key
                        // Going up from the top reaches the widgets, then the gear.
                        direction == TvDirection.UP && widgetBoxes.isNotEmpty() -> {
                            val near = TvFocus.nearest(from, widgetBoxes, direction).coerceAtLeast(0)
                            widgetFocus = widgets.list[near].key
                        }
                        direction == TvDirection.UP -> onGear = true
                    }
                },
            )
            layer == TvLayer.ALL -> TvKeyActions(
                ok = {
                    val index = jumping
                    if (index != null) jump(index)
                    else allList.getOrNull(allFocus)?.let { activate(it, allBox(allFocus, allPlaced)) }
                },
                hold = hold@{
                    if (jumping != null) return@hold
                    val item = allList.getOrNull(allFocus)
                    val box = allBox(allFocus, allPlaced)
                    if (item != null && box != null) openMenu(item, TvLayer.ALL, box)
                    else if (canUndo) undoLast()
                },
                move = move@{ direction ->
                    val index = jumping
                    if (index != null) {
                        when (direction) {
                            TvDirection.LEFT -> jumping = (index + jumps.lastIndex) % jumps.size
                            TvDirection.RIGHT -> jumping = (index + 1) % jumps.size
                            TvDirection.DOWN -> jump(index)
                            TvDirection.UP -> Unit
                        }
                        return@move
                    }
                    val from = allPlaced.tiles.getOrNull(allFocus) ?: return@move
                    val to = TvFocus.nearest(from, allPlaced.tiles, direction, sameRow = true)
                    if (to >= 0) selectAll(to)
                    else if (jumps.isNotEmpty() && (direction == TvDirection.UP || direction == TvDirection.LEFT)) jumping = 0
                },
            )
            else -> null
        }

        // The panels say themselves what their keys do; the home screen and "All apps" here.
        keys.screen = handler
        if (layer == TvLayer.HOME || layer == TvLayer.ALL) keys.panel = null

        BackHandler(enabled = active && (layer != TvLayer.HOME || moving != null || onGear || widgetFocus != null || focusIndex != 0 || scroll[0] != 0f)) {
            when {
                moving != null -> moving = null
                layer == TvLayer.MENU -> closeMenu()
                layer == TvLayer.EDITOR -> keys.panel?.back?.invoke() ?: closeEditor()
                layer == TvLayer.ALL && jumping != null -> jumping = null
                layer == TvLayer.ALL -> {
                    layer = TvLayer.HOME
                    focusKey = ALL_APPS
                }
                else -> resetFocus()
            }
        }

        CompositionLocalProvider(
            LocalTvUnits provides units,
            LocalTvInk provides tvInk(look),
            LocalReadLongNames provides (active && moving == null && (layer == TvLayer.HOME || layer == TvLayer.ALL)),
            LocalBannerRound provides look.corners.round,
            LocalFocusRing provides look.ringWidth,
            LocalTvFocusReady provides rememberTvFocusReady(active, menu ?: layer, jumping != null, loadingHome, homeVisible),
            // Panels are solid, and "All apps" lies on its own sheet: no glass there shows the wallpaper.
            LocalBackdrop provides null,
        ) {
            TvWindow(showsSystem = look.wallpaper == TvWallpaper.SYSTEM)
            TvBackdrop(look, running = active, frost = frost, system = system)
            // Fade the home out under the catalog and then dispose it. On Back there is
            // no sheet covering it, so put the tiles back in the very first frame. Only the
            // layer reads the changing opacity, not the entire screen.
            val homeAway = animateFloatAsState(if (allOpen) 1f else 0f, tween(220), label = "homeAway")
            val covered by remember(homeAway) { derivedStateOf { homeAway.value >= 1f } }
            if (!allOpen || !covered) {
                Box(
                    Modifier.fillMaxSize().then(safeArea).tvLayer(active && layer == TvLayer.HOME && !loadingHome)
                        .graphicsLayer { alpha = 1f - homeAway.value * (if (allOpen) 1f else 0.2f) },
                ) {
                    val homeFocus = layer == TvLayer.HOME && !onGear || moving != null || layer == TvLayer.MENU && menu?.from == TvLayer.HOME
                    CompositionLocalProvider(LocalBackdrop provides frost) {
                        // Faded back as a whole while the screen rests; drawn once, only its opacity changes.
                        // During a spring the departing row can pass behind the translucent
                        // widgets before its fade finishes. Clip only the moving grid, never the
                        // background or the widgets. A canvas clip needs no extra texture.
                        val gridTop = if (look.arrangement == TvArrangement.GRID) widgetBoxes.firstOrNull()?.bottom else null
                        Box(
                            Modifier.fillMaxSize()
                                .tvAppGroup()
                                .graphicsLayer { alpha = rest.opacity.value }
                                .drawWithContent {
                                    if (gridTop == null) drawContent()
                                    else clipRect(top = units.px(gridTop)) { this@drawWithContent.drawContent() }
                                },
                        ) {
                            TvBanners(
                                shown = shown,
                                placement = placement,
                                screenH = screenH,
                                onItem = ::useBanner,
                                look = look,
                                focusIndex = if (homeFocus && widgetFocus == null) focusIndex else -1,
                                moving = moving,
                                repository = repository,
                            )
                        }
                        TvWidgetsBand(
                            widgets = widgets.list,
                            boxes = widgetBoxes,
                            focused = widgetFocus.takeIf { homeFocus },
                            moving = moving,
                            marketRows = marketRows,
                            shadow = look.shadowAmount,
                            onWidget = ::useWidget,
                        )
                    }
                    TopBar(
                        gearFocused = onGear && layer == TvLayer.HOME,
                        showClock = !widgets.has(TvWidgetKind.CLOCK),
                        onSettings = {
                            onGear = true
                            widgetFocus = null
                            actions.openSettings()
                        },
                    )
                }
            }

            // Over the home screen: a shade, then whatever is open.
            val shade by animateFloatAsState(if (layer == TvLayer.MENU || layer == TvLayer.EDITOR) 1f else 0f, tween(300), label = "shade")
            if (shade > 0f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(20f)
                        .graphicsLayer { alpha = shade }
                        .background(Color(0x6B03090C)),
                )
            }
            val message = if (canUndo && toast == null) {
                val result = stringResource(if (undo.hidden) R.string.recent_hidden else R.string.recent_removed)
                val opensOptions = if (layer == TvLayer.ALL) allFocus in allList.indices
                    else !onGear && (widgetFocus != null || shown.getOrNull(focusIndex)?.item != null)
                stringResource(if (opensOptions) R.string.tv_recent_options else R.string.tv_recent_undo, result)
            } else toast?.text
            val revert: (() -> Unit)? = if (canUndo && toast == null) ::undoLast else null
            if (allOpen) {
                Box(Modifier.fillMaxSize().zIndex(10f).tvLayer(active && layer == TvLayer.ALL)) {
                    TvAllApps(
                        all = allList,
                        placed = allPlaced,
                        modifier = safeArea,
                        notice = message,
                        undo = revert,
                        scrollFocus = allFocus,
                        onItem = ::useAll,
                        onFocus = ::selectAll,
                        jumps = jumps,
                        jumping = jumping,
                        jumpTick = jumpTick,
                        openIndex = { jumping = 0 },
                        onJump = ::jump,
                        focus = if (jumping == null && (layer == TvLayer.ALL || menu?.from == TvLayer.ALL)) allFocus else -1,
                        onHome = remember(home) { home.items.toSet() },
                        screenH = screenH,
                        repository = repository,
                    )
                }
            }
            Box(Modifier.fillMaxSize().zIndex(30f).then(safeArea)) {
                val openMenu = menu
                val undoEntry = when {
                    openMenu == null -> null
                    undo != null -> MenuEntry("undo", stringResource(R.string.action_undo), TvIcons.UNDO) {
                        closeMenu()
                        undoLast()
                    }
                    // Expiry while OK is down must not move focus to an unrelated command.
                    openMenu.targets.focused == "undo" -> MenuEntry(
                        "undo", stringResource(R.string.tv_recent_expired), TvIcons.UNDO,
                    ) { closeMenu() }
                    else -> null
                }
                val menuWidget = openMenu?.let { widgets.byKey(it.key) }
                if (openMenu != null && menuWidget != null) {
                    val kind = menuWidget.kind
                    val name = widgetName(kind)
                    val entries = buildList {
                        add(MenuEntry("move", stringResource(R.string.tv_menu_move), TvIcons.MOVE) {
                            closeMenu()
                            moving = menuWidget.key
                            say(context.getString(R.string.tv_toast_widget_moving))
                        })
                        // It stays open: the widget grows behind it, and OK again goes on.
                        add(MenuEntry("size", stringResource(R.string.tv_menu_size, widgetSizeName(menuWidget.size)), TvIcons.SIZE) {
                            changeWidgets { it.grown(kind) }
                        })
                        if (kind == TvWidgetKind.MARKET) {
                            add(MenuEntry("settings", stringResource(R.string.tv_menu_widget_settings), TvIcons.SLIDERS) {
                                closeMenu()
                                actions.openWidgetSettings(kind)
                            })
                        }
                        add(MenuEntry("remove", stringResource(R.string.tv_menu_remove), TvIcons.REMOVE) {
                            closeMenu()
                            val at = widgets.list.indexOf(menuWidget)
                            val rest = widgets.without(kind).list
                            widgetFocus = rest.getOrNull(at)?.key ?: rest.lastOrNull()?.key
                            if (widgetFocus == null) focusKey = shown.firstOrNull()?.key
                            changeWidgets { it.without(kind) }
                            say(context.getString(R.string.tv_toast_widget_removed, name))
                        })
                        if (widgets.missing.isNotEmpty()) {
                            add(MenuEntry("add", stringResource(R.string.tv_menu_add_widget), TvIcons.PLUS) {
                                menu = MenuOpen(ADD_WIDGET, TvLayer.HOME, openMenu.anchor)
                            })
                        }
                        if (undoEntry != null) add(undoEntry)
                    }
                    TvMenu(
                        open = openMenu,
                        title = name,
                        subtitle = stringResource(R.string.tv_kind_widget),
                        badge = { WidgetBadge(kind, units.dp(64f)) },
                        entries = entries,
                        quick = emptyList(),
                        screenH = screenH,
                        onKeys = { keys.panel = it },
                        // Beside the widget as it is now: it may have just grown.
                        anchor = widgetBoxes.getOrNull(widgets.list.indexOf(menuWidget)) ?: openMenu.anchor,
                    )
                } else if (openMenu != null && openMenu.key == ADD_WIDGET) {
                    val entries = widgets.missing.map { kind ->
                        val name = widgetName(kind)
                        MenuEntry("add:${kind.key}", name, TvIcons.PLUS) {
                            closeMenu()
                            changeWidgets { it.with(kind, 0) }
                            widgetFocus = TvWidget(kind).key
                            say(context.getString(R.string.tv_toast_added, name))
                        }
                    }
                    if (entries.isEmpty()) {
                        LaunchedEffect(openMenu) { closeMenu() }
                    } else {
                        TvMenu(
                            open = openMenu,
                            title = stringResource(R.string.tv_menu_add_widget),
                            subtitle = stringResource(R.string.tv_add_widget_caption),
                            badge = null,
                            entries = entries,
                            quick = emptyList(),
                            screenH = screenH,
                            onKeys = { keys.panel = it },
                        )
                    }
                } else if (openMenu != null) {
                    val item = (shown + allList).firstOrNull { it.key == openMenu.key }
                    if (item == null) {
                        LaunchedEffect(openMenu) { closeMenu() }
                    } else {
                        val onHomeNow = item.item != null && item.item in home
                        val entries = buildList {
                            if (openMenu.from == TvLayer.HOME) {
                                add(MenuEntry("move", stringResource(R.string.tv_menu_move), TvIcons.MOVE) {
                                    closeMenu()
                                    moving = item.key
                                    say(context.getString(R.string.tv_toast_moving))
                                })
                                add(MenuEntry("edit", stringResource(R.string.tv_menu_edit), TvIcons.EDIT) { openEditor(item.key, TvLayer.HOME) })
                            }
                            if (onHomeNow) {
                                add(MenuEntry("remove", stringResource(R.string.tv_menu_remove), TvIcons.REMOVE) {
                                    closeMenu()
                                    val at = shown.indexOfFirst { it.key == item.key }
                                    item.item?.let { gone -> changeHome { it.without(gone) } }
                                    if (openMenu.from == TvLayer.HOME) focusKey = shown.getOrNull(at + 1)?.key
                                    say(context.getString(R.string.tv_toast_removed, item.name))
                                })
                            } else {
                                add(MenuEntry("add", stringResource(R.string.tv_menu_add), TvIcons.ADD_HOME) {
                                    closeMenu()
                                    item.item?.let { added -> changeHome { it.with(added) } }
                                    say(context.getString(R.string.tv_toast_added, item.name))
                                })
                            }
                            if (openMenu.from == TvLayer.ALL) {
                                add(MenuEntry("edit", stringResource(R.string.tv_menu_edit), TvIcons.EDIT) { openEditor(item.key, TvLayer.ALL) })
                            }
                            if (item.app != null) {
                                add(MenuEntry("hide", stringResource(R.string.action_hide_app), TvIcons.HIDE) {
                                    closeMenu()
                                    val at = shown.indexOfFirst { it.key == item.key }
                                    actions.hide(item.app)
                                    if (openMenu.from == TvLayer.HOME) focusKey = shown.getOrNull(at + 1)?.key
                                    say(context.getString(R.string.tv_toast_hidden, item.name))
                                })
                            }
                            if (undoEntry != null) add(undoEntry)
                        }
                        val quick = if (item.app == null) {
                            emptyList()
                        } else {
                            buildList {
                                add(MenuEntry("info", stringResource(R.string.tv_menu_info), TvIcons.INFO) {
                                    closeMenu()
                                    actions.info(item.app)
                                })
                                add(MenuEntry("store", stringResource(R.string.tv_menu_store), TvIcons.STORE) {
                                    closeMenu()
                                    actions.store(item.app)
                                })
                                if (actions.canUninstall(item.app)) {
                                    add(MenuEntry("uninstall", stringResource(R.string.action_uninstall), TvIcons.TRASH) {
                                        closeMenu()
                                        actions.uninstall(item.app)
                                    })
                                }
                            }
                        }
                        val subtitle = item.input?.let { stringResource(R.string.tv_kind_input, it.ownName) } ?: stringResource(R.string.tv_kind_app)
                        TvMenu(
                            open = openMenu,
                            title = item.name,
                            subtitle = subtitle,
                            badge = { TvBannerFace(item.art, units.dp(64f), repository, corner = likeBanners(units.dp(7f))) },
                            entries = entries,
                            quick = quick,
                            screenH = screenH,
                            onKeys = { keys.panel = it },
                        )
                    }
                }
                val openEditor = editor
                if (openEditor != null) {
                    val item = (shown + allList).firstOrNull { it.key == openEditor.key }
                    if (item?.item == null) {
                        LaunchedEffect(openEditor) { closeEditor() }
                    } else {
                        TvBannerEditor(
                            open = openEditor,
                            item = item,
                            banner = tv.bannerOf(item.item),
                            screenH = screenH,
                            repository = repository,
                            actions = actions,
                            rootFocus = rootFocus,
                            onClose = { closeEditor() },
                            onKeys = { keys.panel = it },
                        )
                    }
                }
                if (!allOpen && layer == TvLayer.HOME) {
                    ToastPill(message, revert)
                }
            }
        }
    }
}

/** What the keys do on what is open now. */
internal class TvKeyActions(
    val ok: () -> Unit,
    val hold: () -> Unit = ok,
    val move: (TvDirection) -> Unit,
    /** Back, when the panel wants it before it is closed. */
    val back: (() -> Unit)? = null,
)

/**
 * What the keys do, as last composed: [screen] for the home screen and "All apps", [panel]
 * for the menu or the editor, which say it themselves. Read when a key comes.
 */
private class TvKeys {
    var screen: TvKeyActions? = null
    var panel: TvKeyActions? = null
}

/** Where "All apps" starts its list, under its title. */
internal const val ALL_TOP = 104f

@Composable
private fun TvBanners(
    shown: List<TvShown>,
    placement: TvPlacement,
    look: TvLook,
    focusIndex: Int,
    moving: String?,
    repository: AppRepository?,
    screenH: Float = TvArrange.HEIGHT,
    onItem: ((Int, Boolean) -> Unit)? = null,
) {
    val carousel = look.arrangement == TvArrangement.CAROUSEL
    // Share the spring across slots. Newly entering cards join the current motion instead of
    // jumping to its final position. Only crossing a window edge invalidates composition.
    val origin = placement.origin(carousel)
    val animatedOrigin = androidx.compose.runtime.key(carousel) {
        animateFloatAsState(origin, spring(dampingRatio = 0.82f, stiffness = 240f), label = "band")
    }
    val range by remember(placement, carousel, screenH, animatedOrigin) {
        derivedStateOf { placement.window(carousel, screenH, animatedOrigin.value) }
    }
    val latestItem = rememberUpdatedState(onItem)
    for (index in range) {
        val item = shown[index]
        val box = placement.boxes[index]
        androidx.compose.runtime.key(item.key) {
            BannerSlot(
                item = item,
                box = box,
                width = placement.bannerWidth,
                focused = index == focusIndex,
                moving = moving == item.key,
                focusScale = placement.focusScale,
                names = look.names,
                needsOutline = look.needsFocusOutline,
                carousel = carousel,
                origin = origin,
                animatedOrigin = animatedOrigin,
                shownFrom = placement.shownFrom,
                action = if (onItem == null) null else remember(index) {
                    { more: Boolean -> latestItem.value?.invoke(index, more) }
                },
                interactive = box.top >= placement.shownFrom && box.top < screenH && box.right > 0f && box.left < TvArrange.WIDTH,
                repository = repository,
                shadow = look.shadowAmount,
            )
        }
    }
}

@Composable
private fun BannerSlot(
    item: TvShown,
    box: TvBox,
    width: Float,
    focused: Boolean,
    moving: Boolean,
    focusScale: Float,
    names: TvNameShow,
    needsOutline: Boolean,
    carousel: Boolean,
    origin: Float,
    animatedOrigin: State<Float>,
    shownFrom: Float,
    action: ((Boolean) -> Unit)?,
    interactive: Boolean,
    repository: AppRepository?,
    /** How dark the shadow around the banner is, as a share of the usual one (see `TvLook.shadowAmount`). */
    shadow: Float,
) {
    val units = LocalTvUnits.current
    val glide = spring<Float>(dampingRatio = 0.82f, stiffness = 240f)
    val x = animateFloatAsState(if (carousel) box.left - origin else box.left, glide, label = "x")
    val y = animateFloatAsState(if (carousel) box.top else box.top - origin, glide, label = "y")
    val lift = if (moving) 1.16f else if (focused) focusScale else 1f
    val scale = animateFloatAsState(lift, spring(dampingRatio = 0.55f, stiffness = 420f), label = "scale")
    val ring = animateFloatAsState(if (focused || moving) 1f else 0f, tween(220), label = "ring")
    val outOfSight by remember(y, animatedOrigin, shownFrom, carousel) {
        derivedStateOf { !carousel && y.value + animatedOrigin.value < shownFrom }
    }
    val seen = animateFloatAsState(if (outOfSight) 0f else 1f, tween(300), label = "seen")
    val nameSeen = animateFloatAsState(
        when (names) {
            TvNameShow.ALWAYS -> 1f
            TvNameShow.FOCUS -> if (focused) 1f else 0f
            TvNameShow.NEVER -> 0f
        },
        tween(250),
        label = "name",
    )
    val bw = units.dp(width)
    val bh = TvArrange.heightOf(width)
    // White through: a see-through one looked grey on a white banner.
    val ringColor = if (moving) Color(0xFF7FE0D2) else Color.White
    // Moving must stay distinct. Also provide a cue when all other focus cues are off.
    val ringWidth = LocalFocusRing.current.let { if ((moving || needsOutline) && it == 0f) TvLook().ringWidth else it }
    val round = LocalBannerRound.current
    Box(
        Modifier
            .offset {
                val left = x.value + if (carousel) animatedOrigin.value else 0f
                val top = y.value + if (carousel) 0f else animatedOrigin.value
                IntOffset(units.px(left).roundToInt(), units.px(top).roundToInt())
            }
            .zIndex(if (focused || moving) 3f else 1f)
            .tvLayer(interactive)
            .tvTile(item, focused, null, action)
            .graphicsLayer {
                alpha = seen.value
                // Fading, each part fades by itself: they do not overlap, and nothing is drawn twice.
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    transformOrigin = TransformOrigin(0.5f, 0.55f)
                    translationY = if (moving) -units.px(4f) else 0f
                    clip = false
                }
                .drawWithCache {
                    val corner = size.width * round
                    // A close shadow, and a wider one that comes in with the focus, as if lifted.
                    // Only around the banner (hollow): glass banners would show it under them.
                    val near = if (shadow > 0f) SoftShadow(units.px(BANNER_SHADOW_BLUR), hollow = true) else null
                    val far = if (shadow > 0f) SoftShadow(units.px(BANNER_LIFT_BLUR), hollow = true) else null
                    val line = units.px(ringWidth)
                    onDrawWithContent {
                        val r = ring.value
                        if (near != null && far != null) {
                            near.draw(this, BANNER_SHADOW * shadow, units.px(BANNER_SHADOW_DROP), corner)
                            if (r > 0f) far.draw(this, BANNER_LIFT_SHADOW * shadow * r, units.px(BANNER_LIFT_DROP), corner)
                        }
                        drawContent()
                        // Over the banner, a little into its edge (see RING_INTO).
                        if (r > 0f && line > 0f) {
                            focusRing(ringColor.copy(alpha = ringColor.alpha * r), size, corner, line, units.px(RING_INTO), units.reading.contrast || needsOutline)
                        }
                    }
                },
        ) {
            // Still, the banner is drawn once and kept (see [kept]); lifted, it is drawn as large
            // as it is shown, so the one with the focus stays sharp.
            TvBannerFace(item.art, bw, repository, keep = !focused && !moving, focusScale = focusScale)
        }
        if (moving) {
            BasicText(
                text = "◀  ▲ ▼  ▶",
                style = TextStyle(
                    fontFamily = TvFont,
                    fontSize = units.sp(12f),
                    letterSpacing = units.sp(3f),
                    color = Color(0xFFB8F2E8),
                    textAlign = TextAlign.Center,
                    shadow = Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, units.px(1f)), units.px(4f)),
                ),
                modifier = Modifier
                    .width(bw)
                    .offset(y = units.dp(-30f)),
            )
        }
        if (names != TvNameShow.NEVER) {
            // Out of the way of the banner as it grows: as far as the usual growth needs, in step with it.
            val usual = if (carousel) TvArrange.CAROUSEL_FOCUS_SCALE else TvArrange.GRID_FOCUS_SCALE
            val most = if (carousel) TvArrange.CAROUSEL_NAME_SHIFT else TvArrange.GRID_NAME_SHIFT
            val shift = if (focused) most * (focusScale - 1f) / (usual - 1f) else 0f
            val nameShift = animateFloatAsState(shift, spring(dampingRatio = 0.6f, stiffness = 420f), label = "nameShift")
            val ink = LocalTvInk.current
            // Permanent labels share the row. A single label can use its neighbours' space,
            // but must stay inside the screen when the carousel stops near an edge.
            val toEdge = minOf(box.centerX, TvArrange.WIDTH - box.centerX)
            val nameWidth = if (names == TvNameShow.ALWAYS) width else maxOf(width, 2f * (toEdge - 16f))
            TvLabel(
                text = item.name,
                focused = focused && interactive,
                style = TextStyle(
                    fontFamily = TvFont,
                    fontWeight = FontWeight(500),
                    fontSize = units.label(if (focused && carousel) 16f else 14f),
                    lineHeight = units.label(17f),
                    color = if (units.reading.contrast) Color.White else ink,
                    textAlign = TextAlign.Center,
                    shadow = if (ink == Color.White) Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, units.px(1f)), units.px(4f)) else null,
                ),
                modifier = Modifier
                    .width(bw)
                    .wrapContentWidth(unbounded = true)
                    .widthIn(max = units.dp(nameWidth))
                    .graphicsLayer {
                        alpha = nameSeen.value
                        translationY = units.px(bh + TvArrange.NAME_GAP + nameShift.value - 4f * (1f - nameSeen.value))
                    }
                    .then(
                        if (units.reading.contrast) Modifier
                            .background(Color(0xD90D1519), RoundedCornerShape(units.dp(6f)))
                            .padding(horizontal = units.dp(6f))
                        else Modifier,
                    ),
            )
        }
    }
}

@Composable
private fun TopBar(gearFocused: Boolean, showClock: Boolean, onSettings: (() -> Unit)? = null) {
    val units = LocalTvUnits.current
    val scale by animateFloatAsState(if (gearFocused) 1.18f else 1f, spring(dampingRatio = 0.55f, stiffness = 420f), label = "gear")
    val lit by animateFloatAsState(if (gearFocused) 1f else 0f, tween(200), label = "gearLit")
    val ink = LocalTvInk.current
    // Dark writing on a pale wallpaper needs no shadow to stand out.
    val shadow = if (ink == Color.White) Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, units.px(1f)), units.px(6f)) else null
    Box(Modifier.fillMaxSize().zIndex(5f)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = units.dp(22f), end = units.dp(34f)),
        ) {
            if (showClock) {
                val context = LocalContext.current
                var now by remember { mutableStateOf(clockText(context)) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(60_000L - System.currentTimeMillis() % 60_000L)
                        now = clockText(context)
                    }
                }
                BasicText(
                    text = now,
                    style = TextStyle(
                        fontFamily = TvFont,
                        fontSize = units.sp(20f),
                        color = ink,
                        fontFeatureSettings = "tnum",
                        shadow = shadow,
                    ),
                )
                Spacer(Modifier.width(units.dp(14f)))
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(units.dp(38f))
                    .tvAction(stringResource(R.string.settings_title), gearFocused, onSettings)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .drawBehind {
                        if (lit > 0f) {
                            drawCircle(ink.copy(alpha = 0.16f * lit))
                            drawCircle(ink.copy(alpha = 0.85f * lit), style = Stroke(units.px(2f)))
                        }
                    },
            ) {
                TvLineIcon(TvIcons.GEAR, ink, Modifier.size(units.dp(20f)))
            }
        }
    }
}

private fun clockText(context: android.content.Context): String =
    DateFormat.getTimeFormat(context).format(Date())

@Composable
private fun ToastPill(text: String?, undo: (() -> Unit)? = null) {
    val label = stringResource(R.string.action_undo)
    val units = LocalTvUnits.current
    val shown = remember { mutableStateOf(text) }
    if (text != null) shown.value = text
    val seen by animateFloatAsState(if (text != null) 1f else 0f, tween(250), label = "toast")
    val words = shown.value ?: return
    if (seen <= 0f) return
    Box(Modifier.fillMaxSize().zIndex(40f), contentAlignment = Alignment.TopCenter) {
        BasicText(
            text = words,
            style = TextStyle(fontFamily = TvFont, fontSize = units.sp(15f), color = Color.White),
            modifier = Modifier
                .padding(top = units.dp(19f))
                .widthIn(max = units.dp(610f))
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    if (undo != null) onClick(label) { undo(); true }
                }
                .graphicsLayer {
                    alpha = seen
                    translationY = units.px(14f) * (1f - seen)
                }
                .tvGlass(RoundedCornerShape(50), strong = true)
                .padding(horizontal = units.dp(20f), vertical = units.dp(10f)),
        )
    }
}

/** One row of a menu: [id] for the focus, what it says and its drawing, and what it does. */
internal class MenuEntry(val id: String, val label: String, val icon: String, val run: () -> Unit)

/**
 * A menu beside what it is about: its [title] and [subtitle] at the top, with a small drawing
 * of it ([badge]) when there is one, then its [entries] and a row of [quick] ones.
 */
@Composable
private fun TvMenu(
    open: MenuOpen,
    title: String,
    subtitle: String,
    badge: (@Composable () -> Unit)?,
    entries: List<MenuEntry>,
    quick: List<MenuEntry>,
    screenH: Float,
    onKeys: (TvKeyActions) -> Unit,
    anchor: TvBox = open.anchor,
) {
    val units = LocalTvUnits.current
    val targets = open.targets
    if (targets.focused == null || (entries + quick).none { it.id == targets.focused }) targets.focused = entries.firstOrNull()?.id
    val all = entries + quick
    targets.press = { id -> all.firstOrNull { it.id == id }?.run?.invoke() }
    onKeys(
        TvKeyActions(
            ok = { all.firstOrNull { it.id == targets.focused }?.run?.invoke() },
            move = { targets.move(it) },
        ),
    )
    // Beside the banner, where it fits; under it when it does not.
    val width = 300f
    val height = 20f + 61f + 46f * entries.size + if (quick.isEmpty()) 0f else 68f
    val a = anchor
    var x = a.right + 18f
    if (x + width > TvArrange.WIDTH - 16f) x = a.left - width - 18f
    x = x.coerceIn(16f, TvArrange.WIDTH - width - 16f)
    var y = (a.top - 10f).coerceIn(16f, (screenH - height - 16f).coerceAtLeast(16f))
    if (x < a.right && x + width > a.left) y = (a.bottom + 12f).coerceIn(16f, (screenH - height - 16f).coerceAtLeast(16f))

    val appear = remember(open) { Animatable(0f) }
    LaunchedEffect(open) { appear.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) }
    val shape = RoundedCornerShape(units.dp(22f))
    Box(Modifier.fillMaxSize().zIndex(30f)) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .offset(units.dp(x), units.dp(y))
                .width(units.dp(width))
                .graphicsLayer {
                    alpha = appear.value.coerceIn(0f, 1f)
                    val s = 0.94f + 0.06f * appear.value
                    scaleX = s
                    scaleY = s
                }
                .then(targets.rootModifier)
                .tvGlass(shape)
                .padding(units.dp(10f))
                .semantics { paneTitle = title },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = units.dp(8f), end = units.dp(8f), top = units.dp(6f), bottom = units.dp(12f)),
            ) {
                if (badge != null) {
                    badge()
                    Spacer(Modifier.width(units.dp(12f)))
                }
                androidx.compose.foundation.layout.Column {
                    BasicText(
                        title,
                        maxLines = 2,
                        style = TextStyle(fontFamily = TvFont, fontWeight = FontWeight(600), fontSize = units.sp(17f), lineHeight = units.sp(19.5f), color = Color.White),
                    )
                    BasicText(
                        subtitle,
                        maxLines = 1,
                        style = TextStyle(fontFamily = TvFont, fontSize = units.sp(12.5f), color = Color.White.copy(alpha = 0.7f)),
                    )
                }
            }
            Divider()
            Spacer(Modifier.size(units.dp(6f)))
            for (entry in entries) MenuRow(entry, targets)
            if (quick.isNotEmpty()) {
                Spacer(Modifier.size(units.dp(6f)))
                Divider()
                Spacer(Modifier.size(units.dp(6f)))
                Row {
                    for (entry in quick) {
                        val on = targets.focused == entry.id
                        androidx.compose.foundation.layout.Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .tvTarget(targets, entry.id)
                                .focusLight(on, RoundedCornerShape(units.dp(12f)))
                                .padding(top = units.dp(8f), bottom = units.dp(6f)),
                        ) {
                            TvLineIcon(entry.icon, Color.White, Modifier.size(units.dp(21f)))
                            Spacer(Modifier.size(units.dp(4f)))
                            BasicText(entry.label, maxLines = 1, style = TextStyle(fontFamily = TvFont, fontSize = units.sp(13f), color = Color.White))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Divider() {
    val units = LocalTvUnits.current
    Box(
        Modifier
            .size(width = units.dp(280f), height = units.dp(1f))
            .background(Color.White.copy(alpha = 0.12f)),
    )
}

@Composable
private fun MenuRow(entry: MenuEntry, targets: TvTargets) {
    val units = LocalTvUnits.current
    val on = targets.focused == entry.id
    val grow by animateFloatAsState(if (on) 1.02f else 1f, spring(dampingRatio = 0.6f, stiffness = 420f), label = "row")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .size(width = units.dp(280f), height = units.dp(46f))
            .graphicsLayer {
                scaleX = grow
                scaleY = grow
            }
            .tvTarget(targets, entry.id)
            .focusLight(on, RoundedCornerShape(units.dp(13f)))
            .padding(horizontal = units.dp(12f)),
    ) {
        TvLineIcon(entry.icon, Color.White, Modifier.size(units.dp(21f)))
        Spacer(Modifier.width(units.dp(14f)))
        BasicText(entry.label, maxLines = 1, style = TextStyle(fontFamily = TvFont, fontSize = units.sp(16f), color = Color.White))
    }
}

/** The light of the focus on a row, a tile or a button of a panel. */
@Composable
internal fun Modifier.focusLight(on: Boolean, shape: RoundedCornerShape): Modifier {
    val units = LocalTvUnits.current
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(150), label = "light")
    return drawBehind {
        if (lit > 0f) {
            val outline = shape.createOutline(size, layoutDirection, this)
            if (outline is androidx.compose.ui.graphics.Outline.Rectangle) {
                drawRect(Color.White.copy(alpha = 0.17f * lit))
                if (units.reading.contrast) drawRect(Color.Black.copy(alpha = lit), style = Stroke(units.px(9f)))
                drawRect(Color.White.copy(alpha = lit), style = Stroke(units.px(if (units.reading.contrast) 5f else 3f)))
            } else if (outline is androidx.compose.ui.graphics.Outline.Rounded) {
                val path = androidx.compose.ui.graphics.Path().apply { addRoundRect(outline.roundRect) }
                drawPath(path, Color.White.copy(alpha = 0.17f * lit))
                if (units.reading.contrast) {
                    drawPath(path, Color.Black.copy(alpha = lit), style = Stroke(units.px(9f)))
                    drawPath(path, Color.White.copy(alpha = lit), style = Stroke(units.px(5f)))
                } else drawPath(path, Color.White.copy(alpha = 0.8f * lit), style = Stroke(units.px(1.5f) * 2f))
            }
        }
    }
}

// ---------- all apps ----------

@Composable
private fun TvAllApps(
    all: List<TvShown>,
    placed: TvAllPlacement,
    modifier: Modifier,
    notice: String?,
    undo: (() -> Unit)?,
    scrollFocus: Int,
    onItem: (Int, Boolean) -> Unit,
    onFocus: (Int) -> Unit,
    jumps: List<TvJump>,
    jumping: Int?,
    jumpTick: Int,
    openIndex: () -> Unit,
    onJump: (Int) -> Unit,
    focus: Int,
    onHome: Set<TvItem>,
    screenH: Float,
    repository: AppRepository?,
) {
    val units = LocalTvUnits.current
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(220)) }
    val target = placed.scrollFor(scrollFocus, screenH - ALL_TOP)
    val moved = androidx.compose.runtime.key(jumpTick) {
        animateFloatAsState(target, spring(dampingRatio = 0.9f, stiffness = 300f), label = "allScroll")
    }
    val range by remember(placed, moved, screenH) {
        derivedStateOf { placed.renderRange(moved.value, screenH - ALL_TOP) }
    }
    // Compose starts the artwork requests in insertion order. On entry and long index jumps
    // start with the destination, then fill the screen before the extra rows. Keep this order
    // stable while moving the focus. Coordinates, item keys and remote navigation stay the same.
    val (arrival, requests) = remember(placed, screenH, jumpTick) {
        val window = placed.renderRange(target, screenH - ALL_TOP)
        val order = IntArray(window.count())
        var next = 0
        if (scrollFocus in window) order[next++] = scrollFocus
        for (visible in listOf(true, false)) {
            for (i in window) {
                if (i == scrollFocus) continue
                val tile = placed.tiles[i]
                val onScreen = tile.bottom > target && tile.top < target + screenH - ALL_TOP
                if (onScreen == visible) order[next++] = i
            }
        }
        window to order
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = appear.value
                val s = 1.02f - 0.02f * appear.value
                scaleX = s
                scaleY = s
            }
            .background(Color(0xE6142229))
            .then(modifier)
            .semantics {
                scrollToIndex { index ->
                    if (jumping != null || index !in all.indices) false else {
                        onFocus(index)
                        true
                    }
                }
            },
    ) {
        if (jumping == null) {
            androidx.compose.foundation.layout.Column(
                Modifier.padding(start = units.dp(44f), top = units.dp(34f), end = units.dp(if (jumps.isEmpty()) 44f else 212f)),
            ) {
                BasicText(stringResource(R.string.tv_all_apps), style = TextStyle(fontFamily = TvFont, fontSize = units.sp(26f), color = Color.White))
                // Keep feedback in the header, clear of the final row, including on short displays.
                val action = stringResource(R.string.action_undo)
                BasicText(
                    notice ?: stringResource(R.string.tv_all_caption),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = TvFont,
                        fontSize = units.sp(if (notice == null) 13.5f else 15f),
                        color = if (notice == null) Color.White.copy(alpha = 0.78f) else Color(0xFFA6EEE8),
                    ),
                    modifier = if (notice == null) Modifier else Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        if (undo != null) onClick(action) { undo(); true }
                    },
                )
            }
            if (jumps.isNotEmpty()) {
                TvIndexButton(openIndex, Modifier.align(Alignment.TopEnd).padding(top = units.dp(36f), end = units.dp(44f)))
            }
        } else {
            TvIndex(jumps, jumping, onJump, Modifier.padding(start = units.dp(44f), top = units.dp(24f)))
        }
        Box(
            Modifier
                .fillMaxSize()
                .tvLayer(jumping == null)
                .tvAppGroup()
                .padding(top = units.dp(ALL_TOP))
                .graphicsLayer { clip = true },
        ) {
            Box(Modifier.graphicsLayer { translationY = -units.px(moved.value) }) {
                val section = TextStyle(
                    fontFamily = TvFont,
                    fontWeight = FontWeight(500),
                    fontSize = units.sp(12.5f),
                    letterSpacing = units.sp(1f),
                    color = Color.White.copy(alpha = 0.62f),
                )
                placed.inputsTitleTop?.let { top ->
                    BasicText(
                        stringResource(R.string.tv_section_inputs).uppercase(),
                        style = section,
                        modifier = Modifier.offset(units.dp(TvAllPlacement.SIDE), units.dp(top + 8f)),
                    )
                }
                BasicText(
                    stringResource(R.string.tv_section_apps).uppercase(),
                    style = section,
                    modifier = Modifier.offset(units.dp(TvAllPlacement.SIDE), units.dp(placed.appsTitleTop + 8f)),
                )
                val latestItem = rememberUpdatedState(onItem)
                val arriving = range == arrival
                for (slot in range) {
                    val index = if (arriving) requests[slot - range.first] else slot
                    val item = all[index]
                    val tile = placed.tiles[index]
                    androidx.compose.runtime.key(item.key) {
                        val visible = tile.bottom > target && tile.top < target + screenH - ALL_TOP
                        val activate: (Boolean) -> Unit = remember(index) { { more -> latestItem.value(index, more) } }
                        AllTile(item, tile, index == focus, item.item in onHome, repository, visible, activate)
                    }
                }
            }
        }
    }
}

@Composable
private fun AllTile(
    item: TvShown,
    tile: TvBox,
    focused: Boolean,
    onHome: Boolean,
    repository: AppRepository?,
    visible: Boolean,
    action: (Boolean) -> Unit,
) {
    val units = LocalTvUnits.current
    val grow by animateFloatAsState(if (focused) 1.06f else 1f, spring(dampingRatio = 0.55f, stiffness = 420f), label = "tile")
    val check by animateFloatAsState(if (onHome) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "check")
    val pad = TvAllPlacement.TILE_PADDING
    val bannerW = tile.width - 2 * pad
    Box(
        Modifier
            .offset(units.dp(tile.left), units.dp(tile.top))
            .size(units.dp(tile.width), units.dp(tile.height))
            .tvLayer(visible)
            .tvTile(item, focused, onHome, action)
            .zIndex(if (focused) 2f else 1f)
            .graphicsLayer {
                scaleX = grow
                scaleY = grow
            }
            .focusLight(focused, RoundedCornerShape(likeBanners(units.dp(14f)))),
    ) {
        TvBannerFace(
            item.art,
            units.dp(bannerW),
            repository,
            corner = likeBanners(units.dp(9f)),
            modifier = Modifier.offset(units.dp(pad), units.dp(pad)),
            keep = !focused,
        )
        TvLabel(
            text = item.name,
            focused = focused && visible,
            style = TextStyle(fontFamily = TvFont, fontSize = units.label(13f), color = Color.White, textAlign = TextAlign.Center),
            modifier = Modifier
                .offset(units.dp(pad), units.dp(pad + TvArrange.heightOf(bannerW) + 6f))
                .width(units.dp(bannerW)),
        )
        if (check > 0f) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(units.dp(-2f), units.dp(2f))
                    .size(units.dp(22f))
                    .graphicsLayer {
                        alpha = check.coerceIn(0f, 1f)
                        scaleX = 0.6f + 0.4f * check
                        scaleY = 0.6f + 0.4f * check
                        shadowElevation = units.px(3f)
                        shape = CircleShape
                    }
                    .background(Color.White, CircleShape),
            ) {
                TvLineIcon(TvIcons.CHECK, Color(0xFF13252B), Modifier.size(units.dp(14f)), stroke = 2.6f)
            }
        }
    }
}

/**
 * The TV's home screen small, as it is now, for the settings: what changes there is seen
 * here at once. Nothing in it moves with the remote.
 */
@Composable
fun TvHomePreview(
    apps: List<AppEntry>,
    inputs: List<TvInput>?,
    tv: TvSettings,
    repository: AppRepository?,
    marketRows: @Composable () -> List<MarketRow>?,
    modifier: Modifier = Modifier,
) {
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    val inputsById = remember(inputs) { inputs?.associateBy { it.id } }
    val allLabel = stringResource(R.string.tv_all_apps)
    val home = tv.home ?: TvHomeItems.EMPTY
    val shown = remember(home, appsByKey, inputsById, tv, allLabel) {
        home.items.mapNotNull { shownOf(it, appsByKey, inputsById, tv) } +
            TvShown(ALL_APPS, null, allLabel, BannerArt.AllApps(allLabel))
    }
    // The glass in it shows the wallpaper blurred as on the TV, laid over the preview alone.
    val frost = remember { Backdrop() }
    BoxWithConstraints(modifier.clearAndSetSemantics { }.frostOver(frost)) {
        val units = readingUnits(tv.look.reading)
        val screenH = maxHeight / (maxWidth / TvArrange.WIDTH)
        val safeArea = Modifier.padding(horizontal = maxWidth * tv.look.reading.inset, vertical = maxHeight * tv.look.reading.inset)
        val widgets = tv.widgets.list
        val placement = remember(shown.size, tv.look, screenH, widgets.isNotEmpty()) {
            TvArrange.place(shown.size, tv.look, screenH, 0, 0f, withWidgets = widgets.isNotEmpty())
        }
        val widgetBoxes = remember(widgets, tv.look) { TvArrange.widgets(widgets.map { it.width }, tv.look.align, tv.look.arrangement) }
        CompositionLocalProvider(
            LocalTvUnits provides units,
            LocalTvInk provides tvInk(tv.look),
            LocalBannerRound provides tv.look.corners.round,
            LocalFocusRing provides tv.look.ringWidth,
            LocalBackdrop provides frost,
        ) {
            // The TV's own wallpaper is not behind a preview: glass in it is only tinted then.
            TvBackdrop(tv.look, running = false, small = true, frost = frost)
            Box(Modifier.fillMaxSize().then(safeArea)) {
                TvBanners(shown, placement, tv.look, focusIndex = 0, moving = null, repository = repository, screenH = screenH)
                TvWidgetsBand(widgets, widgetBoxes, focused = null, moving = null, marketRows = marketRows, shadow = tv.look.shadowAmount)
                TopBar(gearFocused = false, showClock = !tv.widgets.has(TvWidgetKind.CLOCK))
            }
        }
    }
}

/** Lay out directly in the usable pixels. The wallpaper and full-screen shades stay edge to edge. */
@Composable
private fun BoxWithConstraintsScope.readingUnits(reading: TvReading): TvUnits {
    val density = LocalDensity.current
    return remember(maxWidth, density, reading) {
        TvUnits(maxWidth * (1f - 2f * reading.inset) / TvArrange.WIDTH, density, reading)
    }
}
