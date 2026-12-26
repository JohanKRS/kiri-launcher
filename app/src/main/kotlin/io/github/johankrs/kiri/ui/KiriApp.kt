package io.github.johankrs.kiri.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import io.github.johankrs.kiri.KiriAccessibilityService
import io.github.johankrs.kiri.KiriLiveWallpaper
import io.github.johankrs.kiri.PinShortcutActivity
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.GridProfile
import io.github.johankrs.kiri.core.GridSpec
import io.github.johankrs.kiri.core.HomeGridGeometry
import io.github.johankrs.kiri.core.HomeRoom
import io.github.johankrs.kiri.core.PinnedShortcuts
import io.github.johankrs.kiri.core.Surface
import io.github.johankrs.kiri.core.WidgetCells
import io.github.johankrs.kiri.core.gesture.Gesture
import io.github.johankrs.kiri.core.gesture.LauncherAction
import io.github.johankrs.kiri.core.layout.CellSpan
import io.github.johankrs.kiri.core.layout.GridSize
import io.github.johankrs.kiri.core.layout.HomeItem
import io.github.johankrs.kiri.core.layout.HomeLayout
import io.github.johankrs.kiri.core.layout.ItemContent
import io.github.johankrs.kiri.core.layout.canMerge
import io.github.johankrs.kiri.core.layout.dissolveFolder
import io.github.johankrs.kiri.core.layout.folder
import io.github.johankrs.kiri.core.layout.folderOf
import io.github.johankrs.kiri.core.layout.mergeApp
import io.github.johankrs.kiri.core.layout.renameFolder
import io.github.johankrs.kiri.core.layout.reorderFolder
import io.github.johankrs.kiri.core.layout.setFolderGround
import io.github.johankrs.kiri.core.layout.startPage
import io.github.johankrs.kiri.core.layout.withoutFolder
import io.github.johankrs.kiri.core.look.DrawerLook
import io.github.johankrs.kiri.core.look.FolderGround
import io.github.johankrs.kiri.core.look.FolderLook
import io.github.johankrs.kiri.core.GlassStyle
import io.github.johankrs.kiri.core.look.GlassBevel
import io.github.johankrs.kiri.core.look.GlassColor
import io.github.johankrs.kiri.core.look.HomeStyle
import io.github.johankrs.kiri.core.look.IconSettings
import io.github.johankrs.kiri.core.look.LabelLook
import io.github.johankrs.kiri.core.look.ScreenTurn
import io.github.johankrs.kiri.core.look.Theme
import io.github.johankrs.kiri.core.look.WidgetLook
import io.github.johankrs.kiri.core.named
import io.github.johankrs.kiri.core.shown
import io.github.johankrs.kiri.core.tv.HomeRoute
import io.github.johankrs.kiri.core.tv.TvWallpaper
import io.github.johankrs.kiri.core.tv.TvWidgetKind
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.data.AutoBackups
import io.github.johankrs.kiri.data.Backups
import io.github.johankrs.kiri.data.DropKind
import io.github.johankrs.kiri.data.HomeButton
import io.github.johankrs.kiri.data.InstalledCheck
import io.github.johankrs.kiri.data.LauncherSettings
import io.github.johankrs.kiri.data.PictureAlbum
import io.github.johankrs.kiri.data.ScreenTurns
import io.github.johankrs.kiri.data.SettingsStore
import io.github.johankrs.kiri.data.TvInput
import io.github.johankrs.kiri.data.TvInputs
import io.github.johankrs.kiri.data.WallpaperSource
import io.github.johankrs.kiri.data.WallpaperStudio
import io.github.johankrs.kiri.data.expandNotifications
import io.github.johankrs.kiri.data.findActivity
import io.github.johankrs.kiri.isTelevision
import io.github.johankrs.kiri.market.MarketWidgetSpec
import io.github.johankrs.kiri.ui.settings.AppIconScreen
import io.github.johankrs.kiri.ui.settings.AutoBackupScreen
import io.github.johankrs.kiri.ui.settings.BackupScreen
import io.github.johankrs.kiri.ui.settings.DrawerLookScreen
import io.github.johankrs.kiri.ui.settings.FolderSettingsScreen
import io.github.johankrs.kiri.ui.settings.GestureSettingsScreen
import io.github.johankrs.kiri.ui.settings.GlassColorScreen
import io.github.johankrs.kiri.ui.settings.glassColorSummary
import io.github.johankrs.kiri.ui.settings.Glyph
import io.github.johankrs.kiri.ui.settings.GridSettingsScreen
import io.github.johankrs.kiri.ui.settings.HiddenAppsScreen
import io.github.johankrs.kiri.ui.settings.LocalSettingsTrail
import io.github.johankrs.kiri.ui.settings.IconLookScreen
import io.github.johankrs.kiri.ui.settings.IconPickerScreen
import io.github.johankrs.kiri.ui.settings.MotionSettingsScreen
import io.github.johankrs.kiri.ui.settings.RestoreScreen
import io.github.johankrs.kiri.ui.settings.SettingsIndexScreen
import io.github.johankrs.kiri.ui.settings.SettingsPanes
import io.github.johankrs.kiri.ui.settings.canSplitSettings
import io.github.johankrs.kiri.ui.settings.backFromSetting
import io.github.johankrs.kiri.ui.settings.selectSetting
import io.github.johankrs.kiri.ui.settings.windowDpSize
import io.github.johankrs.kiri.ui.settings.HomeButtonStep
import io.github.johankrs.kiri.ui.settings.LockDisclosureScreen
import io.github.johankrs.kiri.ui.settings.TvHomeButtonScreen
import io.github.johankrs.kiri.ui.settings.rememberServiceSeen
import io.github.johankrs.kiri.ui.settings.RotationScreen
import io.github.johankrs.kiri.ui.settings.TvAlbumScreen
import io.github.johankrs.kiri.ui.settings.TvPictureScreen
import io.github.johankrs.kiri.ui.settings.TvSendScreen
import io.github.johankrs.kiri.ui.settings.TvVideoScreen
import io.github.johankrs.kiri.ui.settings.everyName
import io.github.johankrs.kiri.ui.settings.TvScreenSettings
import io.github.johankrs.kiri.ui.settings.TvReadingScreen
import io.github.johankrs.kiri.ui.settings.TypographyScreen
import io.github.johankrs.kiri.ui.settings.LiveWallpaperScreen
import io.github.johankrs.kiri.ui.settings.WallpaperScreen
import io.github.johankrs.kiri.ui.settings.labelRes
import io.github.johankrs.kiri.ui.theme.Backdrop
import io.github.johankrs.kiri.ui.theme.GlassColors
import io.github.johankrs.kiri.ui.theme.GlassPanes
import io.github.johankrs.kiri.ui.theme.LocalGlassColors
import io.github.johankrs.kiri.ui.theme.liveColorHue
import io.github.johankrs.kiri.ui.theme.wallpaperHueOf
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.LocalBackdrop
import io.github.johankrs.kiri.ui.theme.LocalGlassTile
import io.github.johankrs.kiri.ui.theme.LocalLabelLook
import io.github.johankrs.kiri.ui.theme.WallpaperStandIn
import io.github.johankrs.kiri.ui.settings.labelRes
import io.github.johankrs.kiri.ui.theme.appLabelStyle
import io.github.johankrs.kiri.ui.theme.drawWallpaper
import io.github.johankrs.kiri.ui.theme.kiriSheet
import io.github.johankrs.kiri.ui.theme.spec
import io.github.johankrs.kiri.ui.tv.TvHome
import io.github.johankrs.kiri.ui.tv.TvHomeActions
import io.github.johankrs.kiri.ui.tv.TvUndo
import io.github.johankrs.kiri.core.RecentEdit
import io.github.johankrs.kiri.ui.tv.TvHomePreview
import io.github.johankrs.kiri.ui.widgets.PackageIcon
import io.github.johankrs.kiri.ui.widgets.PlacedWidget
import io.github.johankrs.kiri.ui.widgets.WidgetsScreen
import io.github.johankrs.kiri.widgets.HomeCells
import io.github.johankrs.kiri.widgets.KiriWidgets
import io.github.johankrs.kiri.widgets.market.MarketRow
import io.github.johankrs.kiri.widgets.market.MarketWidget
import java.util.UUID
import io.github.johankrs.kiri.widgets.sizeLimits
import io.github.johankrs.kiri.widgets.startSpan
import io.github.johankrs.kiri.widgets.system.LocalWidgetLooks
import io.github.johankrs.kiri.widgets.system.LocalWidgetPlaceAgain
import io.github.johankrs.kiri.widgets.system.SystemWidgets
import io.github.johankrs.kiri.widgets.system.rememberWidgetSetup
import io.github.johankrs.kiri.widgets.widgetFacts
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** What is on screen. The last entry of the stack is visible; Back removes it. */
internal enum class Screen {
    HOME,
    DRAWER,
    CHOOSE_APPS,
    SEARCH,

    /** The home screen of a TV, with "All apps" in it: a TV has neither of the two above. */
    TV_HOME,
    SETTINGS,

    /** Where widgets are chosen and looked after. On the sheet of the settings, but not one of them. */
    WIDGETS,
    HOME_GRID_SETTINGS,
    DRAWER_GRID_SETTINGS,
    GESTURE_SETTINGS,
    WIDGET_SETTINGS,
    DRAWER_LOOK_SETTINGS,
    ICON_LOOK_SETTINGS,
    MOTION_SETTINGS,
    ICON_PICKER,
    TYPOGRAPHY_SETTINGS,
    WALLPAPER_SETTINGS,

    /** Kiri's own live wallpaper, on a phone or tablet. */
    LIVE_WALLPAPER_SETTINGS,
    FOLDER_SETTINGS,
    HIDDEN_APPS,
    APP_ICON_SETTINGS,
    BACKUP,
    BACKUP_RESTORE,

    /** When and where Kiri saves a backup by itself. */
    BACKUP_AUTO,
    TV_SCREEN_SETTINGS,
    TV_READING,

    /** The person's pictures on the TV, which take turns as its wallpaper. */
    TV_ALBUM,

    /** The pictures of the TV and its USB drives, to add to the person's pictures. */
    TV_PICTURE,

    /** Sending pictures from a phone to the TV, over the home network. */
    TV_SEND,

    /** The person's video, over and over as the TV's wallpaper. */
    TV_VIDEO,

    /** Sending a video from a phone to the TV, over the home network. */
    TV_VIDEO_SEND,

    /** The person's pictures taking turns as Kiri's live wallpaper, on a phone or tablet. */
    WALLPAPER_ROTATION,

    /** What the Home button of a TV opens, and how Kiri becomes it. */
    TV_HOME_BUTTON,

    /** What the accessibility service is for, before Android's settings open for it. */
    LOCK_DISCLOSURE,

    /** The colour of glass: of all of it, or of one icon or widget (see `glassColorFor`). */
    GLASS_COLOR_SETTINGS,
}

private val ScreenStackSaver = Saver<List<Screen>, String>(
    save = { stack -> stack.joinToString(",") { it.name } },
    restore = { saved -> saved.split(",").map { Screen.valueOf(it) } },
)

/** What a long-press menu is about, and where that is on screen (root coordinates). */
private sealed interface MenuTarget {
    val anchor: Rect

    data class App(val app: AppEntry, override val anchor: Rect) : MenuTarget

    /** A widget on the home screen, by the id of its item. */
    data class Widget(val itemId: Long, override val anchor: Rect) : MenuTarget

    /** A folder on the home screen, by the id of its item; [anchor] is its closed face. */
    data class Folder(val itemId: Long, override val anchor: Rect) : MenuTarget

    /** An empty place of the home screen: the menu of the home screen itself. */
    data class Home(override val anchor: Rect) : MenuTarget

    /** How a widget of another app on the home screen is dressed, by the id of its item. */
    data class Look(val itemId: Long, override val anchor: Rect) : MenuTarget
}

/** What a long-press menu shows: kept as a whole so it can stay on screen while it fades out. */
private class MenuContent(
    val title: String,
    val anchor: Rect,
    val actions: List<MenuAction>,
    val steppers: List<MenuStepper> = emptyList(),
    val quickActions: List<MenuAction> = emptyList(),
    val app: AppEntry? = null,
    val folder: ItemContent.Folder? = null,
    /** The app whose icon stands next to the title, when the menu is about a widget. */
    val packageName: String? = null,
)

/** An app held in the drawer: it becomes a [Carry] if the finger then moves. */
private class DrawerLift(val app: AppEntry, val iconBounds: Rect)

/** An app in the air between the drawer and the home screen. Positions are root coordinates. */
@Stable
private class Carry(val app: AppEntry, private val iconCenter: Offset, private val start: Offset) {
    /** Where the finger is. */
    var pointer by mutableStateOf(start)

    /** Once the finger lets go, the app glides on its own along this. */
    val landing = Animatable(Offset.Zero, Offset.VectorConverter)
    var landed by mutableStateOf(false)

    /** It lands inside an app or a folder, so it gets small instead of settling in a cell. */
    var into by mutableStateOf(false)

    /** How large it is drawn next to its size in a cell: a little larger in the hand, 1 once it lands. */
    val raise = Animatable(1f)

    /** Where it was let go and where it is going, once let go. Plain: read only while drawing. */
    var landFrom = Offset.Zero
    var landTo = Offset.Zero

    /** How much of its way it has come since it was let go, from 0 to 1. Read while drawing. */
    val travelled: Float
        get() {
            val whole = (landTo - landFrom).getDistance()
            return if (whole < 1f) 1f else (1f - (landTo - landing.value).getDistance() / whole).coerceIn(0f, 1f)
        }

    /** The middle of the carried app: it keeps the distance to the finger it was picked up with. */
    val center: Offset get() = if (landed) landing.value else iconCenter + (pointer - start)
}

/** How much larger an app carried out of the drawer or a folder is while in the hand. */
private const val CARRY_RAISE = 1.1f

/** How small an app carried in gets as it goes into an app or a folder. */
private const val CARRY_INTO = 0.45f

/**
 * How long a carried app that landed in its cell waits at most for the home screen to show it
 * there, as saved, before it makes way. It is usually there before it even lands.
 */
private const val HANDOVER_WAIT_MS = 800L

/**
 * Root of the launcher.
 *
 * [backdrop] is where the blurred wallpaper is put for all glass to show through; whoever calls
 * this also hands it down as `LocalBackdrop`.
 *
 * [refreshTick] changes whenever the launcher comes back to the front.
 * [homeTick] changes whenever the Home button is pressed (go back to the first screen).
 * [resumeTick] changes when the launcher is back in front without having been out of sight,
 * as when something that only covered part of it closes.
 * [enteredTick] changes when the device is done bringing the launcher's window in.
 */
@Composable
fun KiriApp(
    repository: AppRepository,
    settings: SettingsStore,
    backdrop: Backdrop,
    refreshTick: Int,
    homeTick: Int,
    resumeTick: Int = 0,
    enteredTick: Int = 0,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    // Where the list of settings was left, kept while the screens opened from it come and go.
    val settingsIndexScroll = rememberScrollState()

    val formFactor = remember(configuration) {
        FormFactor.of(
            isTelevision = context.isTelevision(),
            smallestWidthDp = configuration.smallestScreenWidthDp,
        )
    }
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val drawerProfile = remember(formFactor, landscape) {
        GridProfile(Surface.DRAWER, formFactor, landscape)
    }
    val homeProfile = remember(formFactor, landscape) {
        GridProfile(Surface.HOME, formFactor, landscape)
    }

    // Re-read the app list only when the system reports an app changed, never on ordinary Home presses.
    var catalog by remember(formFactor, repository) { mutableStateOf<AppRepository.Catalog?>(null) }
    LaunchedEffect(repository, repository.appChanges, formFactor) {
        catalog = repository.loadCatalog(formFactor)
    }
    val ownApps = catalog?.apps.orEmpty()
    val tvAppKeys = catalog?.tvAppKeys
    // The shortcuts other apps put on the home screen (a website added from a browser), shown
    // there like apps and never in the drawer. Null while Android does not tell: only the
    // home screen app may read them, and until then none is taken for gone.
    var ownShortcuts by remember { mutableStateOf<List<AppEntry>?>(null) }
    LaunchedEffect(repository.appChanges, repository.shortcutChanges, formFactor) {
        val pinned = if (formFactor == FormFactor.TV) null else repository.loadShortcuts()
        if (pinned != null) repository.pins.recover(pinned.mapTo(HashSet()) { it.key })
        ownShortcuts = if (formFactor == FormFactor.TV) emptyList() else pinned
    }

    // An app that turned to another of its icons (an activity-alias each, switched from inside
    // the app) or renamed its screen in an update is the same app under a new key: it keeps its
    // place on the home screen, its folder, its icon and its name. After the first list it waits
    // a moment, so an app that turns one icon off before turning the next on is seen done.
    val appListsSeen = remember { intArrayOf(0) }
    LaunchedEffect(ownApps) {
        if (ownApps.isEmpty()) return@LaunchedEffect
        if (appListsSeen[0]++ > 0) delay(APP_MOVE_SETTLE_MS)
        val installed = ownApps.mapTo(HashSet()) { it.key }
        settings.followMovedApps(installed) { packageName -> repository.mainEntryKey(packageName, formFactor) }
    }

    // On a TV: its inputs, and which apps were made for a TV (they fill its first home screen).
    val tvInputs = remember(formFactor) { if (formFactor == FormFactor.TV) TvInputs.of(context) else null }
    var inputs by remember { mutableStateOf<List<TvInput>?>(null) }
    LaunchedEffect(tvInputs, tvInputs?.changes) { inputs = tvInputs?.load() }

    // One atomic DataStore read for every launcher setting so cold start lands in a single frame
    // and settings screens never capture defaults before disk values arrive.
    val lastLoaded = remember { arrayOfNulls<LauncherSettings>(1) }
    val stored by remember(homeProfile, drawerProfile) {
        settings.snapshot(homeProfile, drawerProfile)
    }.collectAsState(initial = lastLoaded[0])
    if (stored != null) lastLoaded[0] = stored

    // A TV has a home screen of its own, made for a remote, with all its apps in it.
    val root = if (formFactor == FormFactor.TV) Screen.TV_HOME else Screen.HOME
    var stack by rememberSaveable(root, stateSaver = ScreenStackSaver) { mutableStateOf(listOf(root)) }
    val windowSize = windowDpSize()
    val wideSettings = root == Screen.HOME && canSplitSettings(windowSize, density.fontScale)
    val pop: () -> Unit = { stack = stack.backFromSetting(wideSettings) }
    // The gesture waiting to lock the screen while LOCK_DISCLOSURE is on show, by key: it is set
    // only once the person allows the service. Null when the service is only being turned on.
    var lockFor by rememberSaveable { mutableStateOf<String?>(null) }
    // Always handled: a home screen has nowhere to go back to.
    BackHandler { pop() }

    // Report the first usable launcher frame, not an empty surface waiting for settings or apps.
    ReportDrawnWhen { stored != null && catalog != null && (tvInputs == null || inputs != null) }
    val loaded = stored ?: return

    // The apps under the names the person gave them, everywhere: home screen, drawer and menus.
    val apps = remember(ownApps, loaded.appNames) { ownApps.named(loaded.appNames) }
    val shortcuts = remember(ownShortcuts, loaded.appNames) { ownShortcuts.orEmpty().named(loaded.appNames) }
    val appsByKey = remember(apps, shortcuts) { (apps + shortcuts).associateBy { it.key } }
    // The ones that are seen: a hidden app is in no drawer and on no home screen, but it is
    // still known, so a gesture can still open it and the list of hidden apps can show it.
    val hiddenApps = loaded.hiddenApps
    val shownApps = remember(apps, hiddenApps) { apps.shown(hiddenApps) }
    // Until the apps are read nothing is known to be missing, so nothing is hidden or dropped.
    // A shortcut is gone only when Android says so; while it cannot tell, every one stays.
    val shortcutsKnown = ownShortcuts != null
    val isInstalled = remember<InstalledCheck>(appsByKey, shortcutsKnown) {
        if (appsByKey.isEmpty()) {
            null
        } else {
            { key: String -> key in appsByKey || (!shortcutsKnown && PinnedShortcuts.isShortcut(key)) }
        }
    }

    // How icons look: the repository hands that to whatever draws an icon.
    LaunchedEffect(repository, loaded.iconSettings) {
        repository.iconSettings = loaded.iconSettings
    }

    // Turning with the device, or kept to portrait or to landscape, as chosen. A TV never turns.
    LaunchedEffect(loaded.screenTurn, root) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        ScreenTurns.hold(activity, if (root == Screen.TV_HOME) ScreenTurn.SYSTEM else loaded.screenTurn)
    }

    val drawerSpec = loaded.drawerSpec
    val homeSpec = loaded.homeSpec
    val homeGrid = GridSize(homeSpec.columns, homeSpec.rows)
    val savedHome = loaded.homeLayout
    val homeLayout = remember(savedHome, homeGrid, isInstalled) {
        savedHome.visibleOn(homeGrid, isInstalled)
    }
    // The home screen opens on the page chosen as the first one.
    var homePage by rememberSaveable { mutableIntStateOf(homeLayout.startPage) }
    // Whether the next page asked for is turned to at once rather than glided to: as Home
    // brings the launcher back from an app (non-observed, read once by the home screen).
    val pageAtOnce = remember { booleanArrayOf(false) }
    val gestures = loaded.gestures
    // The accessibility service is listed only while a gesture locks the screen or, on a TV, Kiri
    // is to come in place of the TV's own home screen, whatever changed that (the settings, a
    // backup put back).
    val tvHomeButton = formFactor == FormFactor.TV && loaded.tv.homeButton
    LaunchedEffect(gestures.locksScreen, tvHomeButton) {
        KiriAccessibilityService.offer(context, gestures.locksScreen || tvHomeButton)
    }
    val motion = loaded.motion
    val drawerLook = loaded.drawerLook
    val labelLook = loaded.labelLook
    val storedWallpaperSetup = loaded.wallpaperSetup
    val wallpaperStudio = remember { WallpaperStudio.of(context) }
    val widgets = remember { KiriWidgets.of(context) }
    // The widgets other apps offer, and what shows them.
    val systemWidgets = remember { SystemWidgets.of(context) }
    // The wallpaper as Kiri reads it, and its blurred picture for glass to show through.
    val wallpaper = remember { WallpaperSource.of(context) }
    // The person's pictures, which take turns as the wallpaper on the TV and on a phone.
    val albumPictures by remember { PictureAlbum.of(context) }.pictures.collectAsState()
    // Pictures added on the TV, or one shown now: its wallpaper is the person's pictures from then on.
    val showOwnPictures: () -> Unit = {
        if (loaded.tv.look.wallpaper != TvWallpaper.OWN) {
            scope.launch { settings.setTvLook(loaded.tv.look.copy(wallpaper = TvWallpaper.OWN)) }
        }
    }
    // A video sent to the TV, or one shown now: its wallpaper is the person's video from then on.
    val showOwnVideo: () -> Unit = {
        if (loaded.tv.look.wallpaper != TvWallpaper.VIDEO) {
            scope.launch { settings.setTvLook(loaded.tv.look.copy(wallpaper = TvWallpaper.VIDEO)) }
        }
    }
    val backups = remember { Backups.of(context) }
    val autoBackups = remember { AutoBackups.of(context) }
    val systemBlur = root == Screen.HOME && rememberSystemBlurEnabled()
    val blurRadiusPx = with(density) { drawerLook.blurDp.dp.toPx() }
    val deepBlurPx = with(density) { DEEP_BLUR.toPx() }
    val askWallpaperPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        scope.launch {
            backdrop.image = wallpaper.blurred(backdrop.screenSize, blurRadiusPx)
            backdrop.deepImage = wallpaper.blurred(backdrop.screenSize, deepBlurPx)
        }
    }
    val allowWallpaper: () -> Unit = {
        val permission = wallpaper.permissionToAsk
        if (permission != null) {
            runCatching { askWallpaperPermission.launch(permission) }
        } else {
            wallpaper.accessScreens().firstOrNull { screen -> runCatching { context.startActivity(screen) }.isSuccess }
        }
    }
    // The widget whose settings are open, by id, so it survives a rotation.
    var openWidgetId by rememberSaveable { mutableStateOf<String?>(null) }
    // The app whose icon is being chosen, by key.
    var iconPickerKey by rememberSaveable { mutableStateOf<String?>(null) }
    // Whose glass gets its colour: null for all glass, else an app or a widget (see GlassColorFor).
    var glassColorFor by rememberSaveable { mutableStateOf<String?>(null) }
    // What the long-press menu is about, if it is open.
    var menuTarget by remember { mutableStateOf<MenuTarget?>(null) }
    // An app held in the drawer (non-observed holder), and the app carried from there to the home screen.
    val drawerLift = remember { arrayOfNulls<DrawerLift>(1) }
    var carry by remember { mutableStateOf<Carry?>(null) }
    val dropZone = remember { HomeDropZone() }
    // The room the home grid has, as last laid out: the grid settings keep within it.
    var homeRoom by remember { mutableStateOf<HomeRoom?>(null) }
    val viewOnScreen = remember { IntArray(2) }
    // The folder that is open on the home screen, or on its way.
    val folderOpening = remember { FolderOpening(scope) }
    SideEffect {
        folderOpening.stiffnessScale = motion.stiffnessScale
        folderOpening.openDistancePx = with(density) { FOLDER_OPEN_DISTANCE.toPx() }
        folderOpening.closeDistancePx = with(density) { FOLDER_CLOSE_DISTANCE.toPx() }
    }
    // Every page small, to arrange them, coming out of the home screen or on its way back.
    val pagesOpening = remember { PagesOpening(scope) }
    SideEffect { pagesOpening.stiffnessScale = motion.stiffnessScale }
    // The wallpaper stays still while the pages are out, and glides back with the home screen.
    val pagesWallpaper = remember(wallpaper, backdrop) {
        PagesWallpaper(current = { backdrop.travel }) { position, pages ->
            backdrop.travel = wallpaper.scrollTo(view.windowToken, position, pages)
        }
    }
    // Leaving the pages: the home screen is already on the page it comes back to.
    LaunchedEffect(pagesOpening.leavingTo) {
        val to = pagesOpening.leavingTo ?: return@LaunchedEffect
        homePage = to
        pagesWallpaper.glideBack(PagesOpening.CLOSE_STIFFNESS * motion.stiffnessScale)
    }
    LaunchedEffect(pagesOpening.shown) {
        if (pagesOpening.shown) pagesWallpaper.hold() else pagesWallpaper.release()
    }

    val current = stack.last()
    val searchQuery = rememberSaveable { mutableStateOf("") }
    val searchPosition = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(Screen.SEARCH in stack) {
        if (Screen.SEARCH !in stack) {
            searchQuery.value = ""
            searchPosition.requestScrollToItem(0)
        }
    }
    val push: (Screen) -> Unit = { screen -> stack = stack + screen }
    /** Back to [screen], when it is on the way back; one step back otherwise. */
    val popTo: (Screen) -> Unit = { screen ->
        val at = stack.lastIndexOf(screen)
        if (at >= 0) stack = stack.take(at + 1) else pop()
    }

    // Keep the preview across rotation. Release its picture on every way out, including Back
    // on a remote. A restored navigation stack after process death has no open file.
    LaunchedEffect(current) {
        val preview = backups.opened
        if (current == Screen.BACKUP_RESTORE && preview == null) pop()
        if (Screen.BACKUP_RESTORE !in stack && preview != null) backups.discardPreview(preview)
    }

    // How far the launcher's screen is out of sight because of an app (see [homeAway]): it
    // goes while an app opens over it and comes back when the launcher is in front again.
    // `arrivedTick` is the return the animation belongs to: until the animation of a new
    // return has started, the screen is held out of sight instead of flashing whole.
    val appAway = remember { Animatable(0f) }
    val arrivedTick = remember { mutableIntStateOf(-1) }
    // Where it goes from and comes back to: the icon of the app last opened. Null is the middle.
    var appPivot by remember { mutableStateOf<Offset?>(null) }
    // Going out of sight for an app that is opening: it does not fade then (see [homeAway]).
    var leavingForApp by remember { mutableStateOf(false) }
    var launchTick by remember { mutableIntStateOf(0) }
    val comeBack: suspend () -> Unit = {
        leavingForApp = false
        steadily { appAway.animateTo(0f, homeReturnSpring(motion.home, motion.stiffnessScale)) }
    }

    fun unavailable(key: String, message: Int) {
        repository.invalidatePackage(key.substringBefore('/'), shortcutOnly = PinnedShortcuts.isShortcut(key))
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
    }

    fun systemAction(app: AppEntry, vararg intents: Intent) {
        if (intents.none { runCatching { context.startActivity(it) }.isSuccess }) {
            unavailable(app.key, R.string.action_failed)
        }
    }

    val launch: (AppEntry, Rect?) -> Unit = { app, iconBounds ->
        val started = runCatching {
            val options = appOpenOptions(view, iconBounds)
            if (app.isShortcut) {
                val bounds = iconBounds?.let {
                    android.graphics.Rect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt())
                }
                check(repository.startShortcut(app, bounds, options?.toBundle()))
            } else {
                context.startActivity(repository.launchIntent(app), options?.toBundle())
            }
        }.isSuccess
        if (!started) {
            unavailable(app.key, if (app.isShortcut) R.string.launch_shortcut_failed else R.string.launch_app_failed)
        } else if (motion.home != HomeStyle.NONE || folderOpening.shown != null) {
            // Even with motion off, a successful launch can take a folder out of sight.
            leavingForApp = true
            launchTick++
            if (motion.home != HomeStyle.NONE) {
                appPivot = iconBounds?.center
                scope.launch {
                    steadily {
                        appAway.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow * motion.stiffnessScale,
                                visibilityThreshold = 0.001f,
                            ),
                        )
                    }
                }
            }
        }
    }
    // An app that never came over the launcher (it failed to start, or showed nothing) leaves
    // the screen where it was: it comes back by itself.
    val activity = LocalActivity.current
    LaunchedEffect(launchTick) {
        if (launchTick == 0) return@LaunchedEffect
        delay(LAUNCH_PATIENCE_MS)
        val resumed = (activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true
        if (leavingForApp && resumed) comeBack()
    }
    // Something that only covered part of the launcher closed: the screen comes back.
    LaunchedEffect(resumeTick) {
        if (leavingForApp) comeBack()
    }

    // [at] is where on screen the gesture was made, when it has a place.
    val perform: (LauncherAction, Offset?) -> Unit = { action, at ->
        when (action) {
            LauncherAction.None -> Unit
            LauncherAction.OpenDrawer -> push(Screen.DRAWER)
            LauncherAction.OpenSettings -> push(Screen.SETTINGS)
            LauncherAction.OpenNotifications -> context.expandNotifications()
            // Not on yet: Android's settings are where it is turned on (in a build that has it).
            LauncherAction.LockScreen -> if (!KiriAccessibilityService.lockScreen() && KiriAccessibilityService.exists(context)) {
                lockFor = null
                push(Screen.LOCK_DISCLOSURE)
            }
            LauncherAction.OpenWidgets -> push(Screen.WIDGETS)
            LauncherAction.OpenPages -> if (root == Screen.HOME) {
                menuTarget = null
                folderOpening.closeNow()
                pagesOpening.show(homePage)
            }
            // The menu opens where the finger is, or in the middle when nothing says where.
            LauncherAction.OpenHomeMenu -> {
                val screen = backdrop.screenSize
                menuTarget = MenuTarget.Home(Rect(at ?: Offset(screen.width / 2f, screen.height * 0.6f), Size.Zero))
            }
            is LauncherAction.LaunchApp -> appsByKey[action.appKey]?.let { launch(it, null) }
                ?: unavailable(action.appKey, R.string.launch_app_failed)
        }
    }

    // Still open while a settings screen is over it, so it is there again when that closes.
    val drawerOpen = Screen.DRAWER in stack
    val drawerMotion = remember { DrawerMotion(initiallyOpen = drawerOpen, scope = scope) }
    val sheetEdge = remember(density) { SheetEdge(with(density) { SHEET_EDGE.toPx() }) }
    SideEffect { drawerMotion.stiffnessScale = motion.stiffnessScale }
    val flingPx = with(density) { 400.dp.toPx() }
    // Back, Home or an action changed whether the drawer is open: glide there.
    LaunchedEffect(drawerOpen) { drawerMotion.settle(drawerOpen) }

    // A finger let go of the drawer sheet: remember where it rests and let it glide there.
    val releaseDrawer: (Boolean, Float) -> Unit by rememberUpdatedState(
        { open: Boolean, velocityY: Float ->
            if (open && !drawerOpen) push(Screen.DRAWER)
            if (!open && current == Screen.DRAWER) pop()
            drawerMotion.settle(open, velocityY)
        },
    )
    // The swipes of the home screen, also for one made beside an open folder.
    val homeSwipes = HomeSwipes(
        onGesture = { gesture -> if (current == Screen.HOME) perform(gestures.actionFor(gesture), null) },
        // A swipe that opens the drawer carries the drawer along with the finger.
        onSwipeStart = { swipe -> current == Screen.HOME && gestures.actionFor(swipe) == LauncherAction.OpenDrawer },
        onSwipeMove = { alongPx -> drawerMotion.dragBy(-alongPx) },
        onSwipeEnd = { velocityAlongPx ->
            val open = drawerMotion.restsOpen(velocityUp = velocityAlongPx, wasOpen = false, flingPx = flingPx)
            releaseDrawer(open, -velocityAlongPx)
        },
    )
    val drawerPull = remember(drawerMotion, flingPx) {
        DrawerPull(
            isPulled = { drawerMotion.progress < 1f },
            dragBy = { deltaY -> drawerMotion.dragBy(deltaY) },
            release = { velocityY ->
                val open = drawerMotion.restsOpen(velocityUp = -velocityY, wasOpen = true, flingPx = flingPx)
                releaseDrawer(open, velocityY)
            },
        )
    }

    // Each time the launcher returns to the front, its screen comes back the chosen way.
    LaunchedEffect(refreshTick) {
        leavingForApp = false
        arrivedTick.intValue = refreshTick
        if (motion.home == HomeStyle.NONE) {
            appAway.snapTo(0f)
        } else {
            appAway.snapTo(1f)
            steadily { appAway.animateTo(0f, homeReturnSpring(motion.home, motion.stiffnessScale)) }
        }
        // Back in place: the next return that no app started (the screen turned on) comes
        // from the middle.
        appPivot = null
        // A page asked for from now on is glided to again.
        pageAtOnce[0] = false
    }
    val latestRefresh = rememberUpdatedState(refreshTick)
    val appAwayNow: () -> Float = remember { { if (arrivedTick.intValue == latestRefresh.value) appAway.value else 1f } }
    val homeVisible: () -> Boolean = remember { { appAwayNow() <= 0f } }
    // A Kiri live scene supplies its own glass colour on TV. The system wallpaper
    // copies are for settings only. Let the TV finish entering before preparing them.
    val deferBlur = root == Screen.TV_HOME && loaded.tv.look.wallpaper.live != null
    // Split into two effects so adjusting the drawer blur slider never re-blurs the deep settings image.
    LaunchedEffect(wallpaper, backdrop.screenSize, blurRadiusPx, refreshTick, wallpaper.changes, deferBlur) {
        if (deferBlur) snapshotFlow(homeVisible).first { it }
        backdrop.image = wallpaper.blurred(backdrop.screenSize, blurRadiusPx)
    }
    LaunchedEffect(wallpaper, backdrop.screenSize, deepBlurPx, refreshTick, wallpaper.changes, deferBlur) {
        if (deferBlur) snapshotFlow(homeVisible).first { it }
        backdrop.deepImage = wallpaper.blurred(backdrop.screenSize, deepBlurPx)
    }
    // Whether the drawer is all the way open, so that an app opened from it and closed again
    // takes only the drawer's apps away and back: the sheet itself stays (see [DrawerSurface]).
    val drawerHeld: () -> Boolean = { drawerMotion.progress >= 1f }

    // The first frame shown as the launcher comes back can be drawn before anything composed
    // here has heard of it: what it has to show is set as soon as the device says so.
    // - Out of sight, the screen is already as it will be when it starts coming back: no longer
    //   going for an app, so faded out as well. That frame showed it as it went instead
    //   (blurred and whole in Focus), and the next took it all away to fade it in again.
    // - Home bringing the launcher back from an app (still out of sight, or on its way back)
    //   closes the drawer at once and turns to the first page at once (below), so the screen
    //   comes back as it is going to stay. Before, they moved in the middle of it coming back.
    val homeFromAway = remember { booleanArrayOf(false) }
    DisposableEffect(activity) {
        val owner = activity as? ComponentActivity ?: return@DisposableEffect onDispose {}
        // Started and not yet in front: on its way back from out of sight.
        var comingBack = false
        val lifecycle = LifecycleEventObserver { _, event ->
            // Keep the folder in the outgoing frame until the app covers it. A translucent
            // activity may only pause us: close before its first returning frame as well.
            if (leavingForApp && (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_RESUME)) {
                folderOpening.closeNow()
            }
            when (event) {
                Lifecycle.Event.ON_START -> comingBack = true
                Lifecycle.Event.ON_RESUME -> comingBack = false
                Lifecycle.Event.ON_STOP -> leavingForApp = false
                else -> Unit
            }
        }
        val home = Consumer<Intent> { intent ->
            val isHome = intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)
            if (isHome && (comingBack || appAwayNow() > 0f)) {
                homeFromAway[0] = true
                drawerMotion.closeNow()
            }
        }
        owner.lifecycle.addObserver(lifecycle)
        owner.addOnNewIntentListener(home)
        onDispose {
            owner.lifecycle.removeObserver(lifecycle)
            owner.removeOnNewIntentListener(home)
        }
    }
    // Home takes the launcher back to its first screen. Deliberately not saved: after the
    // activity is recreated (a rotation), both counters start over together, so the restored
    // stack is kept.
    var lastHomeTick by remember { mutableIntStateOf(homeTick) }
    LaunchedEffect(homeTick) {
        if (lastHomeTick != homeTick) {
            lastHomeTick = homeTick
            pageAtOnce[0] = homeFromAway[0]
            homeFromAway[0] = false
            stack = listOf(root)
            homePage = homeLayout.startPage
            menuTarget = null
            folderOpening.closeNow()
            pagesOpening.closeNow()
        }
    }
    // Back from an app that just put a shortcut on the home screen: on the page it went to,
    // there at once as the screen comes back. After the effect of Home, which it overrides.
    LaunchedEffect(refreshTick, homeTick) {
        PinShortcutActivity.takeLandedPage()?.let { page ->
            if (root == Screen.HOME) {
                pageAtOnce[0] = true
                homePage = page
            }
        }
    }

    // Where the circle of the drawer opens from (see [DrawerStyle.REVEAL]): where the finger
    // last went down while the drawer was closed. Read only while drawing.
    val revealFrom = remember { arrayOf(Offset.Unspecified) }

    // Where each item goes when it moves on its own: as the drawer or an app comes over the
    // home screen in a wave (see [homeItemAway]), and as the apps arrive on the drawer (see
    // [drawerItemArriving]). Read only while drawing, so nothing is composed for it.
    val homeItemMove: ItemMove? = remember(motion.home) {
        if (motion.home != HomeStyle.WAVE) {
            null
        } else {
            { center ->
                val screen = backdrop.screenSize.toSize()
                val forApp = appAwayNow()
                if (forApp != 0f) {
                    homeItemAway(forApp, appPivot, screen, center, fades = !leavingForApp)
                } else {
                    homeItemAway(drawerMotion.progress, null, screen, center)
                }
            }
        }
    }
    val drawerItemMove: ItemMove? = remember(motion.home, motion.drawer) {
        val arriving = !motion.drawer.arrivesWhole
        val waving = motion.home == HomeStyle.WAVE
        if (!arriving && !waving) {
            null
        } else {
            { center ->
                val screen = backdrop.screenSize.toSize()
                if (arriving) drawerItemArriving(motion.drawer, drawerMotion.progress, revealFrom[0], screen, center)
                // As the whole of the drawer's apps (see `contentsAway`): back the way they went.
                if (waving) homeItemAway(appAwayNow(), appPivot, screen, center, fades = false)
            }
        }
    }

    // An app held in the drawer starts moving: the menu and the drawer make way for it.
    val beginCarry: (Carry) -> Unit by rememberUpdatedState(
        { active: Carry ->
            menuTarget = null
            carry = active
            if (current == Screen.DRAWER) pop()
        },
    )
    // Puts the app [appKey] into the app or folder [targetId] on the home screen: two apps make
    // a new folder, named after what they are when they are the same kind. Saves it, keeps the
    // other orientation in step, and returns the home screen as it will be.
    val mergeInto: (String, Long) -> HomeLayout? by rememberUpdatedState(
        { appKey: String, targetId: Long ->
            val target = homeLayout.item(targetId)?.content
            if (target !is ItemContent.App && target !is ItemContent.Folder) {
                null
            } else {
                val newId = if (target is ItemContent.App) newFolderId() else ""
                val newName = if (target is ItemContent.App) {
                    newFolderName(context, repository, appsByKey[target.appKey], appsByKey[appKey])
                } else {
                    ""
                }
                val left = homeLayout.folderOf(appKey)?.id
                val joined = (target as? ItemContent.Folder)?.id ?: newId
                val result = homeLayout.mergeApp(appKey, targetId, newId, newName)
                if (result == homeLayout) {
                    null
                } else {
                    scope.launch {
                        settings.editHome(homeProfile, isInstalled, folders = listOfNotNull(left, joined)) { layout, _ ->
                            layout.mergeApp(appKey, targetId, newId, newName)
                        }
                    }
                    result
                }
            }
        },
    )
    // The finger let go of it over the home screen: it lands on the cell underneath, or inside
    // the app or folder it was let go right on.
    val currentHome by rememberUpdatedState(homeLayout)
    val dropCarry: (Carry, Offset) -> Unit by rememberUpdatedState(
        { active: Carry, at: Offset ->
            val key = active.app.key
            val content = ItemContent.App(key)
            val onto = dropZone.cellAt(active.center)?.let { homeLayout.itemAt(it) }?.takeIf { item ->
                item.span == CellSpan.Single &&
                    homeLayout.canMerge(null, item.id) &&
                    (active.center - dropZone.centerOf(item.position)).getDistance() <
                    MERGE_REACH * dropZone.cellSize.minDimension
            }
            // Let go on the folder it came out of, it simply goes back in.
            val goingBack = (onto?.content as? ItemContent.Folder)?.appKeys?.contains(key) == true
            val merged = if (onto != null && !goingBack) mergeInto(key, onto.id) else null
            val inside = onto != null && (merged != null || goingBack)
            val cell = if (inside) null else dropZone.cellAt(at)
            // An app taken out of a folder leaves it in the other orientation too.
            val leaving = homeLayout.folderOf(key)?.id
            val next = if (cell != null) homeLayout.place(content, cell, homeGrid) else homeLayout
            val placed = next.items.firstOrNull { it.content == content }?.position
            val changed = cell != null && placed != null && next != homeLayout
            if (cell != null && changed) {
                scope.launch {
                    if (leaving != null) {
                        settings.editHome(homeProfile, isInstalled, folders = listOf(leaving)) { layout, grid ->
                            layout.place(content, cell, grid)
                        }
                    } else {
                        settings.placeOnHome(homeProfile, content, cell, isInstalled)
                    }
                }
            }
            scope.launch {
                val landOn = onto?.takeIf { inside }
                // Where it goes: into the app or folder it was let go on, or to its cell, also
                // when it was there already and nothing changed.
                val goal = landOn?.position ?: placed
                val from = active.center
                active.landing.snapTo(from)
                active.into = landOn != null
                active.landed = true
                if (goal == null) {
                    if (carry === active) carry = null
                    return@launch
                }
                val to = dropZone.centerOf(goal)
                active.landFrom = from
                active.landTo = to
                // No finger is at an edge any more: no page turns under it while it lands.
                active.pointer = to
                if (landOn == null && changed) homePage = goal.page
                val stiffness = Spring.StiffnessMediumLow * motion.stiffnessScale
                // It glides there and gets back to its size in the same stroke, both ending together.
                coroutineScope {
                    launch {
                        active.raise.animateTo(
                            targetValue = if (landOn != null) CARRY_INTO else 1f,
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = stiffness, visibilityThreshold = 0.001f),
                        )
                    }
                    active.landing.animateTo(
                        targetValue = to,
                        animationSpec = spring(
                            dampingRatio = 0.86f,
                            stiffness = stiffness,
                            visibilityThreshold = Offset(0.5f, 0.5f),
                        ),
                    )
                }
                // In its cell, it gives way only once the home screen shows the real one there,
                // in the same frame: until then that one is kept out of sight (`arrivingApp`).
                if (landOn == null) {
                    withTimeoutOrNull(HANDOVER_WAIT_MS) {
                        snapshotFlow { currentHome.items.any { it.content == content && it.position == goal } }
                            .first { it }
                    }
                }
                if (carry === active) carry = null
            }
            Unit
        },
    )
    // The widgets on the home screen, in the order they are met there, with what to call them.
    val placedWidgets = remember(homeLayout, systemWidgets.revision) {
        homeLayout.items
            .sortedWith(compareBy({ it.position.page }, { it.position.row }, { it.position.column }))
            .mapNotNull { item ->
                widgetFacts(context, item.content, widgets, systemWidgets)?.let { PlacedWidget(item, it) }
            }
    }
    // How large the cells of the home screen are: as laid out, or worked out before that.
    // A widget meets the icons: as wide as theirs from the first to the last, and as tall as
    // theirs with their names, from the top of the first row to the bottom of the last.
    val homeCells: () -> HomeCells = {
        val scale = density.density
        val cell = dropZone.cellSize
        val pad = HomeGridGeometry.CELL_PAD_DP
        if (cell.width > 0f && cell.height > 0f && dropZone.columns == homeGrid.columns && dropZone.rows == homeGrid.rows) {
            HomeCells(
                grid = homeGrid,
                cellWidthDp = cell.width / scale,
                cellHeightDp = (cell.height / scale - 2 * pad).coerceAtLeast(1f),
                gapDp = dropZone.gapXPx / scale,
                rowGapDp = dropZone.gapYPx / scale + 2 * pad,
            )
        } else {
            val names = if (homeSpec.showLabels) NAMES_GUESS_DP else 0f
            val room = HomeRoom(windowSize.width.value, windowSize.height.value, names)
            val geometry = HomeGridGeometry.of(homeSpec, room)
            HomeCells(
                grid = homeGrid,
                cellWidthDp = geometry.cellWidthDp,
                cellHeightDp = (geometry.cellHeightDp - 2 * pad).coerceAtLeast(1f),
                gapDp = geometry.gapXDp,
                rowGapDp = geometry.gapYDp + 2 * pad,
            )
        }
    }
    // A widget goes to the page the person was on, and the home screen comes back to show it.
    val addWidget: (ItemContent, CellSpan) -> Unit = { content, span ->
        scope.launch {
            val placed = settings.addToHome(homeProfile, content, homePage, isInstalled, span)
            stack = listOf(root)
            placed?.let { homePage = it.page }
            // Found no place: Android is not left remembering a copy that is nowhere.
            if (placed == null && content is ItemContent.AppWidget) systemWidgets.delete(content.appWidgetId)
        }
    }
    val widgetSetup = rememberWidgetSetup(
        system = systemWidgets,
        // The looks chosen for widgets that are gone go with them.
        // The widgets a restore may yet be undone to are kept too.
        placed = { settings.appWidgetIdsInUse()?.let { it + backups.widgetsKeptForUndo() }?.also { settings.keepWidgetLooksOf(it) } },
    ) { appWidgetId, info, replacing ->
        if (replacing != null) {
            // A widget Android forgot (after a restore) takes its new number where it stood.
            scope.launch { settings.renumberAppWidget(replacing, appWidgetId, info.provider.flattenToString()) }
        } else {
            addWidget(
                ItemContent.AppWidget(appWidgetId, info.provider.flattenToString()),
                info.startSpan(homeCells(), density.density),
            )
        }
    }
    val placeAgain: (Int, AppWidgetProviderInfo) -> Unit = { old, info -> widgetSetup.placeAgain(old, info) }
    val recent = rememberRecentEdits()
    val undoTimeout = rememberEditTimeout()
    fun offer(edit: RecentEdit?) = recent.offer(edit, undoTimeout())
    fun undo(edit: RecentEdit, after: () -> Unit = {}) {
        if (!recent.take(edit)) return
        scope.launch {
            val restored = try {
                settings.undo(edit)
            } catch (_: java.io.IOException) {
                false
            }
            if (restored) after()
            else android.widget.Toast.makeText(context, R.string.recent_conflict, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    // A widget of another app that leaves the home screen is also handed back to Android.
    val removeItem: (HomeItem) -> Unit = { item ->
        scope.launch {
            offer(settings.removeFromHome(homeProfile, item.content, isInstalled))
            val gone = (item.content as? ItemContent.AppWidget)?.appWidgetId ?: return@launch
            // Only once no arrangement shows it any more; when that cannot be told, it stays.
            val inUse = settings.appWidgetIdsInUse() ?: return@launch
            // Nor while a restore that can be undone may bring it back.
            if (gone !in inUse && gone !in backups.widgetsKeptForUndo()) {
                systemWidgets.delete(gone)
                settings.keepWidgetLooksOf(inUse)
            }
        }
    }
    // Opens what a widget has to adjust: Kiri's own screen for it, or the app's.
    val adjustWidget: (HomeItem) -> Unit = { item ->
        when (val content = item.content) {
            is ItemContent.Widget -> {
                openWidgetId = content.widgetId
                push(Screen.WIDGET_SETTINGS)
            }

            is ItemContent.AppWidget -> widgetSetup.adjust(content.appWidgetId)
            is ItemContent.App, is ItemContent.Folder -> Unit
        }
    }
    val incomingPointer: (() -> Offset)? = remember(carry) { carry?.let { active -> { active.pointer } } }

    // Panels, widgets and menus are made of the same tile of glass as the icons.
    val iconLook = loaded.iconSettings.look
    // What the TV's home screen does: the same as anywhere else in Kiri, by remote.
    val launchNow by rememberUpdatedState(launch)
    val tvActions = remember(repository, settings, tvInputs, recent, undoTimeout) {
        TvHomeActions(
            launch = { app, banner -> launchNow(app, banner) },
            watch = { input ->
                tvInputs?.watchIntents(input).orEmpty().any { intent -> runCatching { context.startActivity(intent) }.isSuccess }
            },
            openSettings = { push(Screen.SETTINGS) },
            editHome = { start, change -> scope.launch { offer(settings.editTvHome(start, change)) } },
            setBanner = { item, banner -> scope.launch { settings.setTvBanner(item, banner) } },
            setAppName = { app, name -> scope.launch { settings.setAppName(app.key, name) } },
            setInputName = { input, name -> scope.launch { settings.setTvInputName(input.id, name) } },
            hide = { app -> scope.launch { offer(settings.setAppHidden(app.key, true)) } },
            info = { app -> systemAction(app, repository.infoIntent(app)) },
            store = { app -> systemAction(app, *repository.storeIntents(app).toTypedArray()) },
            uninstall = { app -> systemAction(app, repository.uninstallIntent(app)) },
            canUninstall = { app -> repository.canUninstall(app) },
            editWidgets = { change -> scope.launch { offer(settings.editTvWidgets(change)) } },
            openWidgetSettings = { kind ->
                if (kind == TvWidgetKind.MARKET) {
                    openWidgetId = MarketWidgetSpec.SPEC.id
                    push(Screen.WIDGET_SETTINGS)
                }
            },
        )
    }
    // Stocks and currencies, as the TV's home screen draws them itself.
    val tvMarketRows: @Composable () -> List<MarketRow>? = {
        (widgets.byId(MarketWidgetSpec.SPEC.id) as? MarketWidget)?.liveRows()
    }
    val glassTile = remember(iconLook) { GlassBevel.Tile.of(iconLook) }
    // TV panels draw their own gradients. Phone menu bevels and shadows would occupy
    // the same workers the launcher needs for the first banners, without a consumer.
    if (root == Screen.HOME) LaunchedEffect(glassTile, density.density) {
        GlassPanes.prewarm(density.density, glassTile)
    }

    // Light or dark, as chosen. With nothing chosen, the device's; on a TV, dark.
    val theme = loaded.theme ?: Theme.default(tv = root == Screen.TV_HOME)
    val dark = theme.isDark(systemDark = isSystemInDarkTheme())

    // The colour seen most in the wallpaper, for glass that takes it: read from Kiri's blurred
    // picture of the wallpaper, or from the colours of Kiri's own live wallpaper.
    val wallpaperImage = backdrop.image
    val tvLook = loaded.tv.look
    val wallpaperHue by produceState<Float?>(null, wallpaperImage, loaded.liveLook, tvLook.wallpaper, tvLook.liveColor, root) {
        value = withContext(Dispatchers.Default) {
            when {
                root == Screen.TV_HOME && tvLook.wallpaper.live != null -> liveColorHue(tvLook.liveColor)
                wallpaperImage != null -> wallpaperHueOf(wallpaperImage)
                KiriLiveWallpaper.isOn(context) -> liveColorHue(loaded.liveLook.color)
                else -> null
            }
        }
    }
    val glassColors = remember(loaded.glassColor, wallpaperHue) { GlassColors(loaded.glassColor, wallpaperHue) }

    KiriTheme(dark = dark, labelLook = labelLook, glassTile = glassTile, glassColors = glassColors) {
        val settingsOpen = current != Screen.HOME && current != Screen.DRAWER && current != Screen.TV_HOME
        // The list keeps its place between its own screens, and starts from the top the next
        // time the settings are opened.
        val settingsTrail = LocalSettingsTrail.current
        LaunchedEffect(settingsOpen) {
            if (!settingsOpen) {
                settingsIndexScroll.scrollTo(0)
                // Opened again, they start at the top, not on the row last left from.
                settingsTrail.clear()
            }
        }
        val settingsVisibility = remember { MutableTransitionState(settingsOpen) }
        settingsVisibility.targetState = settingsOpen
        // The wallpaper uses light system icons. The light settings sheet needs dark icons
        // instead. Wait for it to cover the window and restore the previous flags on return.
        if (root != Screen.TV_HOME && !dark && settingsVisibility.currentState) {
            DisposableEffect(activity) {
                val bars = activity?.window?.insetsController
                val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                val previous = bars?.systemBarsAppearance ?: 0
                bars?.setSystemBarsAppearance(mask, mask)
                onDispose { bars?.setSystemBarsAppearance(previous, mask) }
            }
        }
        // Once the settings fully cover the screen, Home and Drawer stop drawing and taking focus
        // while staying composed in memory so returning is instant and preserves scroll position.
        val covered = settingsVisibility.currentState && settingsVisibility.targetState
        // The same, for what is only asked while drawing or moving the focus: no recomposition.
        val coveredNow = remember(settingsVisibility) {
            { settingsVisibility.currentState && settingsVisibility.targetState }
        }
        // Covered, Home and Drawer keep showing what they showed until then, so that a + or −
        // in the settings redraws only its preview and not every icon and name hidden behind
        // it. They catch up once, as the settings start to go.
        val behindHolder = remember { arrayOfNulls<Behind>(1) }
        val behind = behindHolder[0]?.takeIf { covered }
            ?: Behind(homeLayout, homeSpec, drawerSpec, drawerLook, labelLook, glassTile, loaded.iconSettings, loaded.folderLook, glassColors)
                .also { behindHolder[0] = it }
        // The settings screen on show. It outlives `current` so the last one can fade out.
        val lastSettings = remember { arrayOf(Screen.SETTINGS) }
        val shownSettings = when {
            settingsOpen -> current.also { lastSettings[0] = it }
            settingsVisibility.currentState -> lastSettings[0]
            else -> Screen.SETTINGS.also { lastSettings[0] = it }
        }
        val pace = motion.durationScale

        // The wallpaper blurs where the drawer is over it. When Kiri has its own blurred picture
        // of the wallpaper, the sheet of the drawer carries it (further down). When it has none,
        // as with a live wallpaper, the device is asked to blur, where it can: in steps, so
        // that the window is not asked for a new blur at every single frame.
        if (root == Screen.HOME) WallpaperBlur {
            val step = (drawerMotion.progress * BLUR_STEPS).roundToInt() / BLUR_STEPS
            if (covered || !systemBlur || backdrop.image != null) 0 else (blurRadiusPx * step).roundToInt()
        }
        // All the way open, the drawer covers the screen with Kiri's own blurred wallpaper: an app
        // opened from it closes back onto that glass, never onto the sharp wallpaper first.
        DrawerWindow(
            enabled = root == Screen.HOME,
            covers = { drawerHeld() && backdrop.image != null && !coveredNow() },
            enteredTick = enteredTick,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged {
                    drawerMotion.travelPx = it.height.toFloat().coerceAtLeast(1f)
                    backdrop.screenSize = it
                }
                .onGloballyPositioned {
                    view.getLocationOnScreen(viewOnScreen)
                    val origin = Offset(viewOnScreen[0].toFloat(), viewOnScreen[1].toFloat())
                    if (backdrop.windowOrigin != origin) backdrop.windowOrigin = origin
                }
                .onPreviewKeyEvent { event ->
                    // The Menu key of a remote or keyboard opens settings.
                    if (event.key == Key.Menu && event.type == KeyEventType.KeyUp && !settingsOpen && root != Screen.TV_HOME) {
                        push(Screen.SETTINGS)
                        true
                    } else {
                        false
                    }
                }
                // Carrying an app out of the drawer. This looks at the touches before anything
                // else does and, once the app moves, keeps them so that nothing else reacts.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        drawerLift[0] = null
                        // A touch while the drawer is closed may be what opens it.
                        if (drawerMotion.progress <= 0f) revealFrom[0] = down.position
                        var previous = down.position
                        var liftedAt: Offset? = null
                        var active: Carry? = null
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val lifted = drawerLift[0]
                                if (lifted == null) {
                                    if (!change.pressed) break
                                    previous = change.position
                                    continue
                                }
                                val start = liftedAt ?: previous.also { liftedAt = it }
                                var carried = active
                                if (carried == null) {
                                    if (!change.pressed) break
                                    val moved = (change.position - start).getDistance()
                                    if (moved <= viewConfiguration.touchSlop) continue
                                    carried = Carry(lifted.app, lifted.iconBounds.center, start)
                                    active = carried
                                    beginCarry(carried)
                                }
                                change.consume()
                                if (change.pressed) {
                                    carried.pointer = change.position
                                } else {
                                    dropCarry(carried, change.position)
                                    active = null
                                    break
                                }
                            }
                        } finally {
                            drawerLift[0] = null
                            // The touch was taken away before a drop: the app goes back.
                            val abandoned = active
                            if (abandoned != null && carry === abandoned) carry = null
                        }
                    }
                },
        ) {
            CompositionLocalProvider(
                LocalLabelLook provides behind.labelLook,
                LocalGlassTile provides behind.glassTile,
                LocalGlassColors provides behind.glassColors,
                LocalIconSettings provides behind.iconSettings,
                LocalFolderLook provides behind.folderLook,
                LocalFolderOpening provides folderOpening,
                // What is under the settings takes no focus: a remote moves only among them.
                LocalOutOfSight provides coveredNow,
                LocalWidgetLooks provides loaded.widgetLooks,
                LocalWidgetPlaceAgain provides placeAgain,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent { if (!covered) drawContent() }
                        .graphicsLayer {
                            if (covered) {
                                alpha = 0f
                            } else if (!drawerHeld()) {
                                homeAway(
                                    style = motion.home,
                                    away = appAwayNow(),
                                    pivot = appPivot,
                                    fades = !leavingForApp,
                                    byItem = root == Screen.HOME,
                                )
                            }
                        }
                        // A long-press menu is above this box. Keep the list drawn and its
                        // drag gestures alive, but do not announce actions under the menu.
                        .then(
                            if (covered || menuTarget is MenuTarget.App || menuTarget is MenuTarget.Home) {
                                Modifier.clearAndSetSemantics { }
                            } else Modifier,
                        ),
                ) {
                    if (root == Screen.HOME) CompositionLocalProvider(LocalItemMove provides homeItemMove) {
                        HomeSurface(
                            layout = behind.homeLayout,
                            appsByKey = appsByKey,
                            spec = behind.homeSpec,
                            repository = repository,
                            interactive = true,
                            page = homePage,
                            onPageChange = { homePage = it },
                            onLaunch = launch,
                            onItemLongPress = { item, anchor ->
                                menuTarget = when (val content = item.content) {
                                    is ItemContent.App -> appsByKey[content.appKey]?.let { MenuTarget.App(it, anchor) }
                                    is ItemContent.Widget, is ItemContent.AppWidget -> MenuTarget.Widget(item.id, anchor)
                                    is ItemContent.Folder -> MenuTarget.Folder(item.id, anchor)
                                }
                            },
                            // The menu opened by the long press makes way once the item is carried.
                            onDragStart = { menuTarget = null },
                            onMoveItem = { id, to ->
                                scope.launch { settings.moveOnHome(homeProfile, id, to, isInstalled) }
                            },
                            // Only the home screen itself listens: not while the drawer is over it.
                            onGesture = { gesture, at ->
                                if (current == Screen.HOME) perform(gestures.actionFor(gesture), at)
                            },
                            onSwipeStart = homeSwipes.onSwipeStart,
                            onSwipeMove = homeSwipes.onSwipeMove,
                            onSwipeEnd = homeSwipes.onSwipeEnd,
                            emptyHint = { homeHint(gestures, appsByKey) },
                            onChooseApps = { push(Screen.CHOOSE_APPS) },
                            // The home screen steps back as the drawer comes over it. A folder
                            // opening over it leaves every icon where it is and as large.
                            modifier = Modifier.graphicsLayer {
                                homeAway(motion.home, drawerMotion.progress, pivot = null, underDrawer = true, byItem = true)
                                // The pages draw it themselves while they are out.
                                if (pagesOpening.covering) alpha = 0f
                            },
                            widgets = widgets,
                            dropZone = dropZone,
                            incomingPointer = incomingPointer,
                            arrivingApp = carry?.takeIf { it.landed && !it.into }?.app?.key,
                            // A wallpaper that scrolls, or a live one that reacts, follows the pages.
                            // Glass is told too, to show the part of it that is now behind it.
                            onPagePosition = { position, pages ->
                                pagesWallpaper.report(position, pages, covered = pagesOpening.shown)
                            },
                            onMergeItem = { liftedId, targetId ->
                                (homeLayout.item(liftedId)?.content as? ItemContent.App)?.let { mergeInto(it.appKey, targetId) }
                            },
                            jumpToPage = { pagesOpening.shown || pageAtOnce[0].also { pageAtOnce[0] = false } },
                            onRoom = { homeRoom = it },
                        )
                    }
                    if (root == Screen.TV_HOME) {
                        TvHome(
                            apps = shownApps,
                            inputs = inputs,
                            tvAppKeys = tvAppKeys,
                            tv = loaded.tv,
                            repository = repository,
                            active = current == Screen.TV_HOME,
                            homeVisible = homeVisible,
                            homeTick = homeTick,
                            actions = tvActions,
                            marketRows = tvMarketRows,
                            undo = recent.current?.let { edit ->
                                edit.tvKey?.let { key -> TvUndo(key, edit.hidden) { after -> undo(edit, after) } }
                            },
                        )
                    }
                    // The drawer is always there, waiting out of sight, so that opening it only
                    // has to move it. Visibility semantics and focus are isolated so pulling the
                    // drawer up never recomposes KiriApp or HomeSurface on frame 1.
                    if (root != Screen.TV_HOME) DrawerVisibilityGate(
                        isShown = { drawerMotion.progress > 0f },
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent { if (drawerMotion.progress > 0f) drawContent() }
                            .graphicsLayer { drawerSheet(motion.drawer, drawerMotion.progress) },
                    ) {
                        CompositionLocalProvider(LocalItemMove provides drawerItemMove) {
                            DrawerSurface(
                                apps = shownApps,
                                spec = behind.drawerSpec,
                                look = behind.drawerLook,
                                repository = repository,
                                interactive = true,
                                onLaunch = launch,
                                onSearch = { push(Screen.SEARCH) },
                                // On a TV the drawer is the first screen: there is nothing to pull it
                                // down to, and no home screen to carry apps to yet.
                                pull = if (root == Screen.HOME) drawerPull else null,
                                settle = if (motion.drawer.arrivesWhole) ({ drawerMotion.progress }) else null,
                                // Over the open drawer only its apps go and come back with an
                                // app: its glass stays, so coming back never shows the bare
                                // wallpaper first. They come back the way they went, the other
                                // way round: without fading, as the app that covered them on the
                                // way out uncovers them on the way back.
                                contentsAway = {
                                    if (drawerHeld()) {
                                        homeAway(
                                            style = motion.home,
                                            away = appAwayNow(),
                                            pivot = appPivot,
                                            fades = false,
                                            byItem = root == Screen.HOME,
                                        )
                                    }
                                },
                                // The sheet is what blurs the wallpaper: the blurred picture is part
                                // of it, cut to it, and stays put on the screen while the sheet moves.
                                // As it rises its top edge is soft, never a line.
                                sheet = { tint ->
                                    val progress = drawerMotion.progress
                                    drawerGlass(motion.drawer, progress, tint, sheetEdge, revealFrom[0]) {
                                        val picture = backdrop.image
                                        if (picture != null) {
                                            heldStill(motion.drawer, progress) {
                                                drawWallpaper(picture, backdrop.travel, size.width, size.height)
                                            }
                                        }
                                    }
                                },
                                onLongPress = { app, iconBounds ->
                                    menuTarget = MenuTarget.App(app, iconBounds)
                                    if (root == Screen.HOME) drawerLift[0] = DrawerLift(app, iconBounds)
                                },
                            )
                        }
                    }
                    // Keep the folder above the drawer but inside the same app transition.
                    // In Focus this blurs both surfaces together in a single layer.
                    FolderLayer(folderOpening) { shown ->
                        val folder = homeLayout.folder(shown.folderId)
                        if (folder == null || current != Screen.HOME) {
                            LaunchedEffect(shown) { folderOpening.closeNow() }
                        } else {
                            val folderId = folder.id
                            val editFolder: ((HomeLayout, GridSize) -> HomeLayout) -> Unit = { change ->
                                scope.launch { settings.editHome(homeProfile, isInstalled, folders = listOf(folderId), change = change) }
                            }
                            Box(Modifier.fillMaxSize().graphicsLayer {
                                // Wave moves individual home items instead of their common layer.
                                // Move the open panel as one item around the tapped app.
                                val wave = if (motion.home == HomeStyle.WAVE) appAwayNow() else 0f
                                if (wave != 0f) {
                                    homeAway(motion.home, wave, appPivot, fades = !leavingForApp)
                                } else {
                                    homeAway(motion.home, drawerMotion.progress, pivot = null, underDrawer = true)
                                }
                            }) {
                                FolderOverlay(
                                    opening = folderOpening,
                                    folder = folder,
                                    appsByKey = appsByKey,
                                    spec = homeSpec,
                                    repository = repository,
                                    onLaunch = launch,
                                    onRename = { name -> editFolder { layout, _ -> layout.renameFolder(folderId, name) } },
                                    onReorder = { order -> editFolder { layout, _ -> layout.reorderFolder(folderId, order) } },
                                    onCarryOut = { app, bounds -> drawerLift[0] = DrawerLift(app, bounds) },
                                    // The same menu as an app has on the home screen, closed once it is carried.
                                    onAppLongPress = { app, bounds -> menuTarget = MenuTarget.App(app, bounds) },
                                    onAppDragStart = { menuTarget = null },
                                    // A swipe beside the folder closes it and does what it does on the home screen.
                                    homeSwipes = homeSwipes,
                                )
                            }
                        }
                    }
                }
            }

            // Every page small, over the home screen.
            if (pagesOpening.shown && root == Screen.HOME) {
                LaunchedEffect(current) { if (current != Screen.HOME) pagesOpening.closeNow() }
                BackHandler(enabled = pagesOpening.open) { pagesOpening.close() }
                // The small pages are drawn as the home screen draws itself.
                CompositionLocalProvider(
                    LocalIconSettings provides loaded.iconSettings,
                    LocalFolderLook provides loaded.folderLook,
                    LocalFolderOpening provides folderOpening,
                    LocalWidgetLooks provides loaded.widgetLooks,
                ) {
                    PagesOverlay(
                        opening = pagesOpening,
                        layout = homeLayout,
                        appsByKey = appsByKey,
                        spec = homeSpec,
                        repository = repository,
                        widgets = widgets,
                        onEdit = { change, gone ->
                            scope.launch {
                                settings.editHome(homeProfile, isInstalled) { layout, _ -> change(layout) }
                                // The widgets of other apps on a page taken away go back to Android.
                                val goneWidgets = gone.mapNotNull { (it.content as? ItemContent.AppWidget)?.appWidgetId }
                                if (goneWidgets.isEmpty()) return@launch
                                val inUse = settings.appWidgetIdsInUse() ?: return@launch
                                goneWidgets.filter { it !in inUse }.forEach { systemWidgets.delete(it) }
                                settings.keepWidgetLooksOf(inUse)
                            }
                        },
                    )
                }
            }

            // The app carried out of the drawer or a folder, above everything it flies over,
            // drawn as it will be in its cell on the home screen.
            carry?.let { active ->
                LaunchedEffect(active) {
                    if (!active.landed) active.raise.animateTo(CARRY_RAISE, spring(stiffness = Spring.StiffnessMediumLow))
                }
                CompositionLocalProvider(LocalFolderLook provides loaded.folderLook) {
                    CarriedAppFace(
                        app = active.app,
                        layout = homeLayout,
                        appsByKey = appsByKey,
                        spec = homeSpec,
                        repository = repository,
                        zone = dropZone,
                        center = { active.center },
                        modifier = Modifier.graphicsLayer {
                            scaleX = active.raise.value
                            scaleY = active.raise.value
                            // Going into an app or a folder, it fades out entirely as it arrives.
                            if (active.into) alpha = 1f - smoothStep(INTO_FADE_FROM, 1f, active.travelled)
                        },
                    )
                }
            }

            AnimatedVisibility(
                visibleState = settingsVisibility,
                enter = fadeIn(tween((200 * pace).roundToInt())) +
                    slideInVertically(tween((280 * pace).roundToInt())) { it / 12 },
                exit = fadeOut(tween((160 * pace).roundToInt())) +
                    slideOutVertically(tween((220 * pace).roundToInt())) { it / 12 },
            ) {
                // All settings lie on one sheet of glass. It stays put while one screen fades
                // into the next, so the sharp wallpaper never flashes between them. Also blocks
                // pointer events from leaking to the hidden Home/Drawer kept alive underneath.
                val index: @Composable (Boolean) -> Unit = { split ->
                    val parent = stack.indexOf(Screen.SETTINGS)
                    val leaveIndex: () -> Unit = {
                        if (split && parent > 0) stack = stack.take(parent) else pop()
                    }
                    val choose: (Screen) -> Unit = { target ->
                        if (split && parent > 0) stack = stack.selectSetting(target) else push(target)
                    }
                    SettingsIndexScreen(
                        onBack = leaveIndex,
                        onSearch = { choose(Screen.SEARCH) },
                        onOpenHomeGrid = if (root == Screen.HOME) { { choose(Screen.HOME_GRID_SETTINGS) } } else null,
                        onOpenDrawerGrid = if (root == Screen.TV_HOME) null else { { choose(Screen.DRAWER_GRID_SETTINGS) } },
                        onOpenGestures = if (root == Screen.HOME) { { choose(Screen.GESTURE_SETTINGS) } } else null,
                        onOpenDrawerLook = if (root == Screen.TV_HOME) null else { { choose(Screen.DRAWER_LOOK_SETTINGS) } },
                        // A TV's banners and wallpaper are in "TV screen"; the icons, the
                        // names and the wallpaper of a phone are not on it.
                        onOpenIcons = if (root == Screen.TV_HOME) null else { { choose(Screen.ICON_LOOK_SETTINGS) } },
                        onOpenMotion = { choose(Screen.MOTION_SETTINGS) },
                        onOpenWallpaper = if (root == Screen.TV_HOME) null else { { choose(Screen.WALLPAPER_SETTINGS) } },
                        onOpenTypography = if (root == Screen.TV_HOME) null else { { choose(Screen.TYPOGRAPHY_SETTINGS) } },
                        onOpenWidgets = if (root == Screen.HOME) { { choose(Screen.WIDGETS) } } else null,
                        onOpenFolders = if (root == Screen.HOME) { { choose(Screen.FOLDER_SETTINGS) } } else null,
                        onOpenHiddenApps = { choose(Screen.HIDDEN_APPS) },
                        hiddenApps = apps.size - shownApps.size,
                        onOpenBackup = { choose(Screen.BACKUP) },
                        lastBackupAt = backups.last?.at,
                        scroll = settingsIndexScroll,
                        homeSummary = stringResource(R.string.index_home_values, homeSpec.columns, homeSpec.rows, homeSpec.iconSizeDp),
                        drawerSummary = stringResource(R.string.index_drawer_values, drawerSpec.columns, drawerSpec.iconSizeDp),
                        glassSummary = stringResource(R.string.index_glass_values, drawerLook.blurDp, drawerLook.opacityPercent),
                        onOpenAppIcon = { choose(Screen.APP_ICON_SETTINGS) },
                        theme = theme,
                        onTheme = { chosen -> scope.launch { settings.setTheme(chosen) } },
                        screenTurn = loaded.screenTurn,
                        onScreenTurn = if (root == Screen.TV_HOME) null else { chosen -> scope.launch { settings.setScreenTurn(chosen) } },
                        onOpenGlassColor = {
                            glassColorFor = null
                            choose(Screen.GLASS_COLOR_SETTINGS)
                        },
                        glassColorSummary = glassColorSummary(loaded.glassColor),
                        onOpenTvScreen = if (root == Screen.TV_HOME) { { choose(Screen.TV_SCREEN_SETTINGS) } } else null,
                        onOpenTvHomeButton = if (root == Screen.TV_HOME) { { choose(Screen.TV_HOME_BUTTON) } } else null,
                        tvHomeButtonSummary = if (root == Screen.TV_HOME) {
                            val home = remember(refreshTick, resumeTick) { HomeButton.state(context) }
                            // Asked of Android only while Kiri is to come in place of the other.
                            val serviceRunning = if (tvHomeButton) rememberServiceSeen(refreshTick, resumeTick).running else false
                            when {
                                home.route == HomeRoute.KIRI || (serviceRunning && home.other != null) ->
                                    stringResource(R.string.tv_home_summary_kiri)
                                tvHomeButton -> stringResource(R.string.tv_home_summary_waiting)
                                else -> stringResource(
                                    R.string.tv_home_summary_other,
                                    home.otherName ?: stringResource(R.string.tv_home_tv_own),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
                // Keep both panes in place until the transition out of settings finishes.
                val sidebarVisible = remember { booleanArrayOf(false) }
                if (settingsOpen) sidebarVisible[0] = root == Screen.HOME && Screen.SETTINGS in stack &&
                    shownSettings != Screen.BACKUP_RESTORE && shownSettings != Screen.LOCK_DISCLOSURE
                SettingsPanes(
                    screen = shownSettings,
                    allowSplit = sidebarVisible[0],
                    index = { index(true) },
                    modifier = Modifier
                        .fillMaxSize()
                        .kiriSheet()
                        .pointerInput(Unit) {
                            awaitEachGesture { awaitFirstDown(requireUnconsumed = false) }
                        },
                ) { destination, split ->
                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            // Going deeper comes in from the right; going back, from the left.
                            val back = targetState == Screen.SETTINGS ||
                                (targetState == Screen.WIDGETS && initialState == Screen.WIDGET_SETTINGS) ||
                                (targetState == Screen.BACKUP && initialState == Screen.BACKUP_RESTORE) ||
                                (targetState == Screen.BACKUP && initialState == Screen.BACKUP_AUTO) ||
                                (targetState == Screen.TV_SCREEN_SETTINGS && initialState == Screen.TV_READING) ||
                                (targetState == Screen.TV_SCREEN_SETTINGS && initialState == Screen.TV_ALBUM) ||
                                (targetState == Screen.TV_ALBUM && initialState == Screen.TV_PICTURE) ||
                                (targetState == Screen.TV_ALBUM && initialState == Screen.TV_SEND) ||
                                (targetState == Screen.TV_PICTURE && initialState == Screen.TV_SEND) ||
                                (targetState == Screen.TV_SCREEN_SETTINGS && initialState == Screen.TV_VIDEO) ||
                                (targetState == Screen.TV_VIDEO && initialState == Screen.TV_VIDEO_SEND) ||
                                (targetState == Screen.WALLPAPER_SETTINGS && initialState == Screen.WALLPAPER_ROTATION) ||
                                (targetState == Screen.ICON_PICKER && initialState == Screen.GLASS_COLOR_SETTINGS) ||
                                initialState == Screen.LOCK_DISCLOSURE
                            val direction = if (back) -1 else 1
                            val slide = tween<IntOffset>((280 * pace).roundToInt())
                            val arriving = fadeIn(tween((220 * pace).roundToInt())) +
                                slideInHorizontally(slide) { direction * it / 5 }
                            val leaving = fadeOut(tween((140 * pace).roundToInt())) +
                                slideOutHorizontally(slide) { -direction * it / 5 }
                            arriving togetherWith leaving
                        },
                        label = "settings",
                    ) { screen ->
                        when (screen) {
                            Screen.SETTINGS -> if (!split) index(false)
                            Screen.SEARCH -> LauncherSearchScreen(
                                apps = shownApps,
                                repository = repository,
                                tv = root == Screen.TV_HOME,
                                query = searchQuery,
                                position = searchPosition,
                                onBack = pop,
                                onLaunch = { app -> launch(app, null) },
                                onSetting = { target ->
                                    if (target == Screen.GLASS_COLOR_SETTINGS) glassColorFor = null
                                    push(target)
                                },
                            )

                            Screen.CHOOSE_APPS -> ChooseAppsScreen(
                                apps = shownApps,
                                home = homeLayout,
                                repository = repository,
                                onBack = pop,
                                onAdd = { keys ->
                                    scope.launch {
                                        val first = settings.addAppsToHome(homeProfile, keys, homePage, isInstalled)
                                        if (stack.last() == Screen.CHOOSE_APPS) {
                                            first?.let { homePage = it.page }
                                            pop()
                                        }
                                    }
                                },
                            )

                            Screen.TV_READING -> TvReadingScreen(
                                initial = loaded.tv.look.reading,
                                longestName = remember(shownApps) { shownApps.maxByOrNull { it.label.length }?.label },
                                onBack = pop,
                                onSave = { reading ->
                                    scope.launch { settings.setTvLook(loaded.tv.look.copy(reading = reading)) }
                                    pop()
                                },
                            ) { reading, modifier ->
                                TvHomePreview(
                                    apps = shownApps,
                                    inputs = inputs,
                                    tv = loaded.tv.copy(look = loaded.tv.look.copy(reading = reading)),
                                    repository = repository,
                                    marketRows = tvMarketRows,
                                    modifier = modifier,
                                )
                            }

                            Screen.TV_SCREEN_SETTINGS -> TvScreenSettings(
                                onOpenReading = { push(Screen.TV_READING) },
                                look = loaded.tv.look,
                                onChange = { look -> scope.launch { settings.setTvLook(look) } },
                                widgets = loaded.tv.widgets,
                                onWidgets = { next -> scope.launch { settings.setTvWidgets(next) } },
                                rotation = loaded.pictures.rotation,
                                onRotation = { next -> scope.launch { settings.setRotation(next) } },
                                onOpenPictures = { push(Screen.TV_ALBUM) },
                                onOpenVideo = { push(Screen.TV_VIDEO) },
                                onBack = pop,
                                preview = { modifier ->
                                    TvHomePreview(
                                        apps = shownApps,
                                        inputs = inputs,
                                        tv = loaded.tv,
                                        repository = repository,
                                        marketRows = tvMarketRows,
                                        modifier = modifier,
                                    )
                                },
                            )

                            // Pictures added or shown now: the wallpaper is the person's pictures from then on.
                            Screen.TV_ALBUM -> TvAlbumScreen(
                                onAdd = { push(Screen.TV_PICTURE) },
                                onShown = showOwnPictures,
                                onBack = pop,
                            )

                            Screen.TV_PICTURE -> TvPictureScreen(
                                onAdded = {
                                    showOwnPictures()
                                    pop()
                                },
                                onSend = { push(Screen.TV_SEND) },
                                onBack = pop,
                            )

                            Screen.TV_SEND -> TvSendScreen(
                                onAdded = showOwnPictures,
                                onDone = { popTo(Screen.TV_ALBUM) },
                                onBack = pop,
                            )

                            // A video sent or shown now: the wallpaper is the person's video from then on.
                            Screen.TV_VIDEO -> TvVideoScreen(
                                shown = loaded.tv.look.wallpaper == TvWallpaper.VIDEO,
                                onShow = showOwnVideo,
                                onSend = { push(Screen.TV_VIDEO_SEND) },
                                onBack = pop,
                            )

                            Screen.TV_VIDEO_SEND -> TvSendScreen(
                                kind = DropKind.VIDEO,
                                onAdded = showOwnVideo,
                                onDone = { popTo(Screen.TV_VIDEO) },
                                onBack = pop,
                            )

                            Screen.APP_ICON_SETTINGS -> AppIconScreen(onBack = pop)

                            // Android's own way first; where the TV's own home screen outranks
                            // every choice, Kiri in its place, once what that takes is said.
                            Screen.TV_HOME_BUTTON -> {
                                // Android was asked and kept the other home screen.
                                var asked by rememberSaveable { mutableStateOf(false) }
                                var looks by remember { mutableIntStateOf(0) }
                                val home = remember(refreshTick, resumeTick, looks) { HomeButton.state(context) }
                                val serviceOn = remember(refreshTick, resumeTick, looks, tvHomeButton) {
                                    KiriAccessibilityService.isOn(context)
                                }
                                val askIntent = remember(home) { HomeButton.askIntent(context) }
                                val settingsIntent = remember(home, askIntent) {
                                    if (askIntent == null) HomeButton.settingsIntent(context) else null
                                }
                                val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                                    asked = true
                                    looks++
                                }
                                val service = rememberServiceSeen(refreshTick, resumeTick)
                                val takenOver = tvHomeButton && service.running && home.other != null
                                // On in Android's settings, yet not started: after the moment it
                                // takes to start, the screen says what helps.
                                val stuck = tvHomeButton && serviceOn && service.stopped
                                val step = when {
                                    home.route == HomeRoute.KIRI || takenOver -> HomeButtonStep.DONE
                                    tvHomeButton -> HomeButtonStep.WAITING
                                    home.route == HomeRoute.ASK_ANDROID && !asked && (askIntent != null || settingsIntent != null) ->
                                        HomeButtonStep.ASK_ANDROID
                                    else -> HomeButtonStep.TAKE_OVER
                                }
                                val otherIcon = remember(home.other?.packageName) {
                                    home.other?.let { HomeButton.icon(context, it.packageName) }
                                }
                                val kiriIcon = remember { HomeButton.icon(context, context.packageName) }
                                TvHomeButtonScreen(
                                    step = step,
                                    route = home.route,
                                    asked = asked,
                                    takenOver = takenOver,
                                    stuck = stuck,
                                    otherName = home.otherName,
                                    otherIcon = otherIcon,
                                    kiriIcon = kiriIcon,
                                    onAskAndroid = when {
                                        askIntent != null -> { { runCatching { ask.launch(askIntent) }.onFailure { asked = true } } }
                                        settingsIntent != null -> {
                                            {
                                                asked = true
                                                runCatching { context.startActivity(settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                            }
                                        }
                                        else -> null
                                    },
                                    askOpensSettings = askIntent == null,
                                    onAllow = {
                                        scope.launch { settings.setTvHomeButton(true) }
                                        scope.launch { KiriAccessibilityService.offerAndOpenSettings(context) }
                                    },
                                    onOpenAccessibility = { scope.launch { KiriAccessibilityService.offerAndOpenSettings(context) } },
                                    onTurnOff = { scope.launch { settings.setTvHomeButton(false) } },
                                    onBack = pop,
                                )
                            }

                            // Allowed: the gesture is set, the service listed, and Android's settings
                            // open on it. Not allowed: everything stays as it was.
                            Screen.LOCK_DISCLOSURE -> LockDisclosureScreen(
                                forGesture = lockFor,
                                onAllow = {
                                    Gesture.entries.firstOrNull { it.key == lockFor }?.let { gesture ->
                                        scope.launch { settings.setGesture(gesture, LauncherAction.LockScreen) }
                                    }
                                    lockFor = null
                                    pop()
                                    scope.launch { KiriAccessibilityService.offerAndOpenSettings(context) }
                                },
                                onDecline = {
                                    lockFor = null
                                    pop()
                                },
                            )

                            Screen.GESTURE_SETTINGS -> GestureSettingsScreen(
                                gestures = gestures,
                                appsByKey = appsByKey,
                                onChange = { gesture, action ->
                                    val needsService = action == LauncherAction.LockScreen &&
                                        KiriAccessibilityService.exists(context) && !KiriAccessibilityService.isOn(context)
                                    if (needsService) {
                                        // First what the service is for; the gesture is set once it is allowed.
                                        lockFor = gesture.key
                                        push(Screen.LOCK_DISCLOSURE)
                                    } else {
                                        scope.launch { settings.setGesture(gesture, action) }
                                        if (action == LauncherAction.LockScreen) KiriAccessibilityService.offer(context, true)
                                    }
                                },
                                onBack = pop,
                                lockReady = remember(refreshTick, gestures) { KiriAccessibilityService.isOn(context) },
                                onTurnOnLock = {
                                    lockFor = null
                                    push(Screen.LOCK_DISCLOSURE)
                                },
                                canLock = remember(context) { KiriAccessibilityService.exists(context) },
                            )

                            Screen.MOTION_SETTINGS -> MotionSettingsScreen(
                                motion = motion,
                                onChange = { next -> scope.launch { settings.setMotion(next) } },
                                onBack = pop,
                                tv = root == Screen.TV_HOME,
                            )

                            Screen.DRAWER_LOOK_SETTINGS -> DrawerLookScreen(
                                look = drawerLook,
                                onChange = { next -> scope.launch { settings.setDrawerLook(next) } },
                                onBack = pop,
                                systemBlur = systemBlur,
                                reading = wallpaper.reading,
                                onAllowWallpaper = allowWallpaper,
                                canAllowWallpaper = wallpaper.canAsk,
                                onOpenWallpaper = { push(Screen.WALLPAPER_SETTINGS) },
                                preview = { draft ->
                                    WallpaperStandIn(Modifier.fillMaxSize(), blurred = true) {
                                        DrawerSurface(
                                            apps = shownApps,
                                            spec = drawerSpec,
                                            look = draft,
                                            repository = repository,
                                            interactive = false,
                                            onLaunch = { _, _ -> },
                                        )
                                    }
                                },
                            )

                            Screen.ICON_LOOK_SETTINGS -> {
                                val icons = loaded.iconSettings
                                IconLookScreen(
                                    look = icons.look,
                                    onChange = { next -> scope.launch { settings.setIconLook(next) } },
                                    onBack = pop,
                                    ownSizes = (icons.artPercents.keys + icons.grounds.keys).size,
                                    onClearOwnSizes = { scope.launch { settings.clearIconArts() } },
                                    preview = {
                                        // The apps of the home screen first: they are the ones seen most.
                                        val samples = remember(homeLayout, shownApps) {
                                            val onHome = homeLayout.items.mapNotNull { item ->
                                                (item.content as? ItemContent.App)?.let { appsByKey[it.appKey] }
                                            }
                                            (onHome + shownApps).distinctBy { it.key }.take(ICON_SAMPLES)
                                        }
                                        IconSamples(
                                            apps = samples,
                                            spec = homeSpec.copy(showLabels = false),
                                            repository = repository,
                                            labelStyle = homeLabelStyle(),
                                        )
                                    },
                                )
                            }

                            Screen.TYPOGRAPHY_SETTINGS -> TypographyScreen(
                                look = labelLook,
                                onChange = { next -> scope.launch { settings.setLabelLook(next) } },
                                onBack = pop,
                                preview = {
                                    // Real apps with their names, the ones of the home screen first.
                                    val samples = remember(homeLayout, shownApps) {
                                        val onHome = homeLayout.items.mapNotNull { item ->
                                            (item.content as? ItemContent.App)?.let { appsByKey[it.appKey] }
                                        }
                                        (onHome + shownApps).distinctBy { it.key }.take(ICON_SAMPLES)
                                    }
                                    IconSamples(
                                        apps = samples,
                                        spec = homeSpec.copy(showLabels = true),
                                        repository = repository,
                                        labelStyle = homeLabelStyle(),
                                    )
                                },
                            )

                            Screen.WALLPAPER_SETTINGS -> WallpaperScreen(
                                setup = storedWallpaperSetup,
                                studio = wallpaperStudio,
                                screen = backdrop.screenSize,
                                onChange = { next -> scope.launch { settings.setWallpaperSetup(next) } },
                                // Glass shows the new wallpaper from now on.
                                onApplied = { wallpaper.changed() },
                                onOpenLive = { push(Screen.LIVE_WALLPAPER_SETTINGS) },
                                onOpenRotation = { push(Screen.WALLPAPER_ROTATION) },
                                rotationSummary = if (loaded.pictures.on && KiriLiveWallpaper.isOn(context)) {
                                    stringResource(
                                        R.string.rotation_row_on,
                                        pluralStringResource(R.plurals.pictures_count, albumPictures.size, albumPictures.size),
                                        everyName(loaded.pictures.rotation.minutes),
                                    )
                                } else {
                                    stringResource(R.string.rotation_row_off)
                                },
                                onBack = pop,
                            )

                            Screen.WALLPAPER_ROTATION -> RotationScreen(
                                look = loaded.pictures,
                                screen = backdrop.screenSize,
                                onChange = { next ->
                                    scope.launch {
                                        if (next.rotation != loaded.pictures.rotation) settings.setRotation(next.rotation)
                                        if (next.setup != loaded.pictures.setup) settings.setPicturesSetup(next.setup)
                                        if (next.on != loaded.pictures.on) settings.setPicturesOn(next.on)
                                        // Glass shows the picture as it is drawn now.
                                        wallpaper.changed()
                                    }
                                },
                                onBack = pop,
                            )

                            Screen.LIVE_WALLPAPER_SETTINGS -> LiveWallpaperScreen(
                                look = loaded.liveLook,
                                screen = backdrop.screenSize,
                                onChange = { next ->
                                    scope.launch {
                                        settings.setLiveLook(next)
                                        // Glass shows a still picture of it: drawn again.
                                        wallpaper.changed()
                                    }
                                },
                                onBack = pop,
                                showsPictures = loaded.pictures.on,
                                // The scene takes the wallpaper back from the pictures.
                                onUse = {
                                    scope.launch {
                                        settings.setPicturesOn(false)
                                        wallpaper.changed()
                                    }
                                },
                            )

                            Screen.FOLDER_SETTINGS -> FolderSettingsScreen(
                                look = loaded.folderLook,
                                onChange = { next -> scope.launch { settings.setFolderLook(next) } },
                                onBack = pop,
                                preview = { draft ->
                                    FolderSamples(
                                        layout = homeLayout,
                                        apps = shownApps,
                                        appsByKey = appsByKey,
                                        spec = homeSpec,
                                        look = draft,
                                        repository = repository,
                                    )
                                },
                            )

                            Screen.WIDGET_SETTINGS -> openWidgetId?.let(widgets::byId)?.Settings(onBack = pop)

                            Screen.HIDDEN_APPS -> HiddenAppsScreen(
                                apps = apps,
                                hidden = hiddenApps,
                                repository = repository,
                                onHiddenChange = { app, hidden -> scope.launch { settings.setAppHidden(app.key, hidden) } },
                                onBack = pop,
                            )

                            Screen.ICON_PICKER -> iconPickerKey?.let { appsByKey[it] }?.let { app ->
                                val icons = loaded.iconSettings
                                IconPickerScreen(
                                    app = app,
                                    apps = apps,
                                    homeSpec = homeSpec,
                                    labelStyle = homeLabelStyle(),
                                    current = icons.choices[app.key],
                                    artPercent = icons.artPercents[app.key],
                                    sharedArtPercent = icons.look.artPercent,
                                    ground = icons.grounds[app.key],
                                    repository = repository,
                                    onChoose = { choice ->
                                        scope.launch { settings.setIconChoice(app.key, choice) }
                                        pop()
                                    },
                                    onArtChange = { percent -> scope.launch { settings.setIconArt(app.key, percent) } },
                                    onGroundChange = { ground -> scope.launch { settings.setIconGround(app.key, ground) } },
                                    onRename = { name -> scope.launch { settings.setAppName(app.key, name) } },
                                    onBack = pop,
                                    glassColor = icons.colors[app.key] ?: GlassColor.AsAll,
                                    onOpenGlassColor = {
                                        glassColorFor = GlassColorFor.app(app.key)
                                        push(Screen.GLASS_COLOR_SETTINGS)
                                    },
                                )
                            }

                            Screen.GLASS_COLOR_SETTINGS -> {
                                val forApp = GlassColorFor.appOf(glassColorFor)?.let { appsByKey[it] }
                                val forWidget = GlassColorFor.widgetOf(glassColorFor)?.let { itemId ->
                                    homeLayout.item(itemId)?.content as? ItemContent.AppWidget
                                }
                                val samples = remember(homeLayout, shownApps) {
                                    val onHome = homeLayout.items.mapNotNull { item ->
                                        (item.content as? ItemContent.App)?.let { appsByKey[it.appKey] }
                                    }
                                    (onHome + shownApps).distinctBy { it.key }.take(GLASS_SAMPLE_APPS)
                                }
                                when {
                                    forApp != null -> {
                                        val icons = loaded.iconSettings
                                        val iconPx = with(density) { homeSpec.iconSizeDp.dp.roundToPx() }
                                        val shown by rememberAppIcon(forApp, repository, iconPx)
                                        GlassColorScreen(
                                            title = stringResource(R.string.glass_color_of, forApp.label),
                                            color = icons.colors[forApp.key] ?: GlassColor.AsAll,
                                            choices = GlassColor.ONE,
                                            onChange = { next -> scope.launch { settings.setIconGlassColor(forApp.key, next) } },
                                            onBack = pop,
                                            note = if (shown?.plate == false) stringResource(R.string.glass_color_icon_off_glass) else null,
                                            preview = { draft ->
                                                // Its icon with the colour being chosen, beside some with that of all glass.
                                                val drafted = remember(icons, draft) { icons.copy(colors = icons.colors + (forApp.key to draft)) }
                                                CompositionLocalProvider(LocalIconSettings provides drafted) {
                                                    GlassSamples(
                                                        panes = emptyList(),
                                                        apps = listOf(forApp),
                                                        spec = homeSpec.copy(showLabels = true),
                                                        repository = repository,
                                                        labelStyle = homeLabelStyle(),
                                                    )
                                                }
                                            },
                                        )
                                    }

                                    forWidget != null -> {
                                        val content = forWidget
                                        val facts = remember(content, systemWidgets.revision) {
                                            widgetFacts(context, content, widgets, systemWidgets)
                                        }
                                        val label = facts?.label.orEmpty()
                                        val look = loaded.widgetLooks[content.appWidgetId] ?: WidgetLook.AsMade
                                        GlassColorScreen(
                                            title = stringResource(R.string.glass_color_of, label),
                                            color = look.color,
                                            choices = GlassColor.ONE,
                                            onChange = { next -> scope.launch { settings.setWidgetLook(content.appWidgetId, look.copy(color = next)) } },
                                            onBack = pop,
                                            preview = { draft ->
                                                GlassSamples(
                                                    panes = listOf((look.glass ?: GlassStyle.DEFAULT) to label),
                                                    apps = emptyList(),
                                                    spec = homeSpec,
                                                    repository = repository,
                                                    labelStyle = homeLabelStyle(),
                                                    finish = LocalGlassColors.current.finishOf(draft),
                                                )
                                            },
                                        )
                                    }

                                    // The app or the widget went away while this was open.
                                    glassColorFor != null -> LaunchedEffect(Unit) { pop() }

                                    else -> GlassColorScreen(
                                        title = stringResource(R.string.glass_color),
                                        color = loaded.glassColor,
                                        choices = GlassColor.ALL_GLASS,
                                        onChange = { next -> scope.launch { settings.setGlassColor(next) } },
                                        onBack = pop,
                                        preview = { draft ->
                                            // Each style of glass, and the icons of the home screen.
                                            val drafted = remember(draft, wallpaperHue) { GlassColors(draft, wallpaperHue) }
                                            CompositionLocalProvider(LocalGlassColors provides drafted) {
                                                GlassSamples(
                                                    panes = GlassStyle.entries.map { it to stringResource(it.labelRes()) },
                                                    apps = if (root == Screen.TV_HOME) emptyList() else samples,
                                                    spec = homeSpec.copy(showLabels = false),
                                                    repository = repository,
                                                    labelStyle = homeLabelStyle(),
                                                )
                                            }
                                        },
                                    )
                                }
                            }

                            Screen.HOME_GRID_SETTINGS -> GridSettingsScreen(
                                profile = homeProfile,
                                spec = homeSpec,
                                onSpecChange = { next -> scope.launch { settings.setGridSpec(homeProfile, next) } },
                                onBack = pop,
                                room = homeRoom,
                                preview = { draft ->
                                    // An empty home screen would show nothing to adjust, so the
                                    // preview then borrows the first apps of the drawer.
                                    val shown = remember(savedHome, draft.columns, draft.rows, isInstalled, shownApps) {
                                        val grid = GridSize(draft.columns, draft.rows)
                                        savedHome.visibleOn(grid, isInstalled).takeIf { it.items.isNotEmpty() }
                                            ?: shownApps.take(grid.columns * grid.rows).fold(HomeLayout()) { layout, app ->
                                                layout.add(ItemContent.App(app.key), grid)
                                            }
                                    }
                                    WallpaperStandIn(Modifier.fillMaxSize()) {
                                        CompositionLocalProvider(LocalFolderLook provides loaded.folderLook) {
                                            HomeSurface(
                                                layout = shown,
                                                appsByKey = appsByKey,
                                                spec = draft,
                                                repository = repository,
                                                interactive = false,
                                                page = homePage,
                                                onPageChange = {},
                                                onLaunch = { _, _ -> },
                                                onItemLongPress = { _, _ -> },
                                                onDragStart = {},
                                                onMoveItem = { _, _ -> },
                                                onGesture = { _, _ -> },
                                                onSwipeStart = { false },
                                                onSwipeMove = {},
                                                onSwipeEnd = {},
                                                emptyHint = { "" },
                                                widgets = widgets,
                                                onRoom = { homeRoom = it },
                                            )
                                        }
                                    }
                                },
                            )

                            Screen.DRAWER_GRID_SETTINGS -> GridSettingsScreen(
                                profile = drawerProfile,
                                spec = drawerSpec,
                                onSpecChange = { next -> scope.launch { settings.setGridSpec(drawerProfile, next) } },
                                onBack = pop,
                                preview = { draft ->
                                    WallpaperStandIn(Modifier.fillMaxSize(), blurred = true) {
                                        DrawerSurface(
                                            apps = shownApps,
                                            spec = draft,
                                            look = drawerLook,
                                            repository = repository,
                                            interactive = false,
                                            onLaunch = { _, _ -> },
                                        )
                                    }
                                },
                            )

                            Screen.WIDGETS -> WidgetsScreen(
                                placed = placedWidgets,
                                apps = apps,
                                repository = repository,
                                kiri = widgets,
                                system = systemWidgets,
                                cells = homeCells,
                                onAdd = { offer ->
                                    val own = offer.kiri
                                    val theirs = offer.system
                                    if (own != null) {
                                        addWidget(ItemContent.Widget(own.spec.id), offer.startSpan(homeCells(), density.density))
                                    } else if (theirs != null) {
                                        widgetSetup.add(theirs)
                                    }
                                },
                                onShow = { item ->
                                    stack = listOf(root)
                                    homePage = item.position.page
                                },
                                onAdjust = adjustWidget,
                                onRemove = removeItem,
                                onBack = pop,
                            )

                            Screen.BACKUP -> BackupScreen(
                                backups = backups,
                                formFactor = formFactor,
                                appNames = { (apps + shortcuts).associate { it.key to it.label } },
                                isInstalled = { it in appsByKey },
                                screen = backdrop.screenSize,
                                canSeeFiles = wallpaper.canRead(),
                                onAllowFiles = allowWallpaper,
                                canAllowFiles = wallpaper.canAsk,
                                onOpened = { push(Screen.BACKUP_RESTORE) },
                                auto = autoBackups,
                                onOpenAuto = { push(Screen.BACKUP_AUTO) },
                                onBack = pop,
                            )

                            Screen.BACKUP_AUTO -> AutoBackupScreen(
                                auto = autoBackups,
                                backups = backups,
                                formFactor = formFactor,
                                onBack = pop,
                            )

                            // The backup as it was when the screen came: it stays while the screen leaves.
                            Screen.BACKUP_RESTORE -> remember { backups.opened }?.let { opened ->
                                RestoreScreen(
                                    backups = backups,
                                    opened = opened,
                                    screen = backdrop.screenSize,
                                    onRestored = pop,
                                    onBack = pop,
                                )
                            }

                            Screen.HOME, Screen.DRAWER, Screen.TV_HOME -> Unit
                        }
                    }
                }
            }

            // The long-press menu. What it shows is kept while it fades out after closing.
            val closeMenu = { menuTarget = null }
            val openMenu: MenuContent? = when (val target = menuTarget) {
                null -> null

                is MenuTarget.App -> {
                    val app = target.app
                    val content = ItemContent.App(app.key)
                    val homeAction = when {
                        root != Screen.HOME -> null

                        homeLayout.contains(content) ->
                            MenuAction(stringResource(R.string.action_remove_from_home), Glyph.CLOSE) {
                                closeMenu()
                                scope.launch { offer(settings.removeFromHome(homeProfile, content, isInstalled)) }
                            }

                        else -> MenuAction(stringResource(R.string.action_add_to_home), Glyph.PLUS) {
                            closeMenu()
                            scope.launch {
                                val placed = settings.addToHome(homeProfile, content, homePage, isInstalled)
                                // Show the result: back to the home screen, on the app's page.
                                stack = listOf(root)
                                placed?.let { homePage = it.page }
                            }
                        }
                    }
                    val editAction = MenuAction(stringResource(R.string.action_edit_app), Glyph.EDIT) {
                        closeMenu()
                        iconPickerKey = app.key
                        push(Screen.ICON_PICKER)
                    }
                    // Out of the drawer and off the home screen; the settings bring it back. A
                    // shortcut is in no drawer: taking it off the home screen is all there is.
                    val hideAction = if (app.isShortcut) {
                        null
                    } else {
                        MenuAction(stringResource(R.string.action_hide_app), Glyph.HIDE) {
                            closeMenu()
                            drawerLift[0] = null
                            scope.launch { offer(settings.setAppHidden(app.key, true)) }
                        }
                    }
                    // What the system does with the app, side by side at the bottom.
                    val infoAction = MenuAction(stringResource(R.string.action_app_info), Glyph.INFO) {
                        closeMenu()
                        systemAction(app, repository.infoIntent(app))
                    }
                    val storeAction = MenuAction(stringResource(R.string.action_store_page), Glyph.STORE) {
                        closeMenu()
                        systemAction(app, *repository.storeIntents(app).toTypedArray())
                    }
                    val canUninstall = remember(app.packageName, repository.appChanges) { !app.isShortcut && repository.canUninstall(app) }
                    val uninstallAction = if (canUninstall) {
                        MenuAction(stringResource(R.string.action_uninstall), Glyph.UNINSTALL) {
                            closeMenu()
                            systemAction(app, repository.uninstallIntent(app))
                        }
                    } else {
                        null
                    }
                    MenuContent(
                        title = app.label,
                        anchor = target.anchor,
                        actions = listOfNotNull(homeAction, editAction, hideAction),
                        // What the system does with an app is not for a shortcut: its app would
                        // be the one uninstalled.
                        quickActions = if (app.isShortcut) emptyList() else listOfNotNull(infoAction, storeAction, uninstallAction),
                        app = app,
                    )
                }

                is MenuTarget.Widget -> {
                    val item = homeLayout.item(target.itemId)
                    val content = item?.content
                    val facts = remember(content, systemWidgets.revision) {
                        content?.let { widgetFacts(context, it, widgets, systemWidgets) }
                    }
                    val limits = remember(content, homeGrid, systemWidgets.revision) {
                        content?.let { sizeLimits(it, widgets, systemWidgets, homeCells(), density.density) }
                    }
                    if (item == null || facts == null || limits == null) {
                        null
                    } else {
                        val (smallest, largest) = limits
                        // One step of its size, or null where the widget or the grid goes no further.
                        val step: (Int, Int) -> (() -> Unit)? = { columns, rows ->
                            WidgetCells.stepped(item.span, columns, rows, smallest, largest)?.let { span ->
                                { scope.launch { settings.resizeOnHome(homeProfile, item.id, span, isInstalled) } }
                            }
                        }
                        val settingsAction = if (facts.adjustable) {
                            MenuAction(stringResource(R.string.action_widget_settings), Glyph.TUNE) {
                                closeMenu()
                                adjustWidget(item)
                            }
                        } else {
                            null
                        }
                        val removeAction = MenuAction(stringResource(R.string.action_remove_from_home), Glyph.CLOSE) {
                            closeMenu()
                            removeItem(item)
                        }
                        // A widget of another app can be dressed like one of Kiri's own.
                        val lookAction = if (content is ItemContent.AppWidget) {
                            MenuAction(stringResource(R.string.widget_look), Glyph.SHAPES) {
                                menuTarget = MenuTarget.Look(item.id, target.anchor)
                            }
                        } else {
                            null
                        }
                        MenuContent(
                            title = facts.label,
                            anchor = target.anchor,
                            actions = listOfNotNull(lookAction, settingsAction, removeAction),
                            steppers = listOf(
                                MenuStepper(
                                    label = stringResource(R.string.widget_width),
                                    valueText = "${item.span.columns}",
                                    onDecrease = step(-1, 0),
                                    onIncrease = step(1, 0),
                                ),
                                MenuStepper(
                                    label = stringResource(R.string.widget_height),
                                    valueText = "${item.span.rows}",
                                    onDecrease = step(0, -1),
                                    onIncrease = step(0, 1),
                                ),
                            ),
                            packageName = facts.packageName,
                        )
                    }
                }

                is MenuTarget.Folder -> {
                    val folder = homeLayout.item(target.itemId)?.content as? ItemContent.Folder
                    if (folder == null) {
                        null
                    } else {
                        val folderId = folder.id
                        val editFolder: ((HomeLayout, GridSize) -> HomeLayout) -> Unit = { change ->
                            scope.launch { settings.editHome(homeProfile, isInstalled, folders = listOf(folderId), change = change) }
                        }
                        val renameAction = MenuAction(stringResource(R.string.action_rename_folder), Glyph.EDIT) {
                            closeMenu()
                            folderOpening.open(folderId, target.anchor, renaming = true)
                        }
                        val undoAction = MenuAction(stringResource(R.string.action_undo_folder), Glyph.SHAPES) {
                            closeMenu()
                            editFolder { layout, grid -> layout.dissolveFolder(folderId, grid) }
                        }
                        val removeAction = MenuAction(stringResource(R.string.action_remove_from_home), Glyph.CLOSE) {
                            closeMenu()
                            editFolder { layout, _ -> layout.withoutFolder(folderId) }
                        }
                        // Its own ground, or none of its own to follow all folders.
                        val grounds = listOf<FolderGround?>(null) + FolderGround.entries
                        val at = grounds.indexOf(folder.ground)
                        val groundStep: (Int) -> (() -> Unit)? = { step ->
                            val next = at + step
                            if (next in grounds.indices) {
                                { editFolder { layout, _ -> layout.setFolderGround(folderId, grounds[next]) } }
                            } else {
                                null
                            }
                        }
                        MenuContent(
                            title = folderName(folder),
                            anchor = target.anchor,
                            actions = listOf(renameAction, undoAction, removeAction),
                            steppers = listOf(
                                MenuStepper(
                                    label = stringResource(R.string.folder_ground_own),
                                    valueText = folder.ground?.let { stringResource(it.labelRes()) }
                                        ?: stringResource(R.string.folder_ground_shared),
                                    onDecrease = groundStep(-1),
                                    onIncrease = groundStep(1),
                                    values = grounds.map { ground ->
                                        ground?.let { stringResource(it.labelRes()) } ?: stringResource(R.string.folder_ground_shared)
                                    },
                                    named = true,
                                ),
                            ),
                            folder = folder,
                        )
                    }
                }

                // How a widget of another app is dressed. The menu sits next to the widget, which
                // changes as the choices are made: it is its own preview.
                is MenuTarget.Look -> {
                    val item = homeLayout.item(target.itemId)
                    val content = item?.content as? ItemContent.AppWidget
                    val facts = remember(content, systemWidgets.revision) {
                        content?.let { widgetFacts(context, it, widgets, systemWidgets) }
                    }
                    if (item == null || content == null || facts == null) {
                        null
                    } else {
                        val look = loaded.widgetLooks[content.appWidgetId] ?: WidgetLook.AsMade
                        val wear: (WidgetLook?) -> (() -> Unit)? = { next ->
                            next?.let { { scope.launch { settings.setWidgetLook(content.appWidgetId, it) } } }
                        }
                        val glass = look.glass
                        val glassStepper = MenuStepper(
                            label = stringResource(R.string.widget_look_glass),
                            valueText = stringResource(glass?.labelRes() ?: R.string.widget_look_as_made),
                            onDecrease = wear(look.withGlassStepped(-1)),
                            onIncrease = wear(look.withGlassStepped(1)),
                            values = WidgetLook.GLASSES.map { stringResource(it?.labelRes() ?: R.string.widget_look_as_made) },
                            named = true,
                        )
                        // Without glass the widget is as its app made it: nothing else to choose.
                        val dressed = if (glass == null) {
                            emptyList()
                        } else {
                            listOfNotNull(
                                eitherStepper(
                                    label = stringResource(R.string.widget_look_background),
                                    first = stringResource(R.string.widget_look_hidden),
                                    second = stringResource(R.string.widget_look_shown),
                                    isSecond = look.ownBackground,
                                ) { wear(look.copy(ownBackground = it)) },
                                // On its own background a widget keeps the colours made for it.
                                if (look.ownBackground) {
                                    null
                                } else {
                                    eitherStepper(
                                        label = stringResource(R.string.widget_look_colors),
                                        first = stringResource(R.string.widget_look_as_made),
                                        second = stringResource(R.string.app_name),
                                        isSecond = look.kiriColors,
                                    ) { wear(look.copy(kiriColors = it)) }
                                },
                                eitherStepper(
                                    label = stringResource(R.string.widget_look_font),
                                    first = stringResource(R.string.widget_look_as_made),
                                    second = stringResource(R.string.app_name),
                                    isSecond = look.kiriFont,
                                ) { wear(look.copy(kiriFont = it)) },
                                MenuStepper(
                                    label = stringResource(R.string.widget_look_margin),
                                    valueText = "${look.marginLevel}",
                                    onDecrease = wear(look.withMarginStepped(-1)),
                                    onIncrease = wear(look.withMarginStepped(1)),
                                ),
                            )
                        }
                        // Dressed in glass, it can have a colour of its own: on a screen of its own,
                        // for the wheel.
                        val colorAction = if (glass == null) {
                            null
                        } else {
                            MenuAction(stringResource(R.string.glass_color), Glyph.COLOR) {
                                closeMenu()
                                glassColorFor = GlassColorFor.widget(item.id)
                                push(Screen.GLASS_COLOR_SETTINGS)
                            }
                        }
                        MenuContent(
                            title = stringResource(R.string.widget_look_of, facts.label),
                            anchor = target.anchor,
                            actions = listOfNotNull(
                                MenuAction(stringResource(R.string.action_back), Glyph.BACK) {
                                    menuTarget = MenuTarget.Widget(item.id, target.anchor)
                                },
                                colorAction,
                            ),
                            steppers = listOf(glassStepper) + dressed,
                            packageName = facts.packageName,
                        )
                    }
                }

                // The home screen itself: the ways into what is arranged from here.
                is MenuTarget.Home -> MenuContent(
                    title = stringResource(R.string.settings_home),
                    anchor = target.anchor,
                    actions = listOf(
                        MenuAction(stringResource(R.string.choose_apps), Glyph.PLUS) {
                            closeMenu()
                            push(Screen.CHOOSE_APPS)
                        },
                        MenuAction(stringResource(R.string.widgets_title), Glyph.WIDGETS) {
                            closeMenu()
                            push(Screen.WIDGETS)
                        },
                        MenuAction(stringResource(R.string.pages_title), Glyph.PAGES) {
                            closeMenu()
                            perform(LauncherAction.OpenPages, null)
                        },
                        MenuAction(stringResource(R.string.settings_wallpaper), Glyph.PICTURE) {
                            closeMenu()
                            push(Screen.WALLPAPER_SETTINGS)
                        },
                        MenuAction(stringResource(R.string.settings_title), Glyph.TUNE) {
                            closeMenu()
                            push(Screen.SETTINGS)
                        },
                    ),
                )
            }
            // Kept outside of observed state on purpose: it is rebuilt at every pass, and noting
            // each one as a change would ask for yet another pass, without end.
            val lastMenu = remember { arrayOfNulls<MenuContent>(1) }
            var menuLeaving by remember { mutableStateOf(false) }
            if (openMenu != null) lastMenu[0] = openMenu
            LaunchedEffect(openMenu != null) {
                if (openMenu != null) menuLeaving = true
            }
            val menu = openMenu ?: if (menuLeaving) lastMenu[0] else null
            if (menu != null) {
                val menuApp = menu.app
                val menuFolder = menu.folder
                val folderIconPx = with(density) { homeSpec.iconSizeDp.dp.roundToPx() }
                val menuPackage = menu.packageName
                val launchers = remember(apps) { apps.associateBy { it.packageName } }
                val header: @Composable () -> Unit = {
                    if (menuApp != null) {
                        AppIcon(menuApp, repository, 32.dp)
                    } else if (menuPackage != null) {
                        PackageIcon(menuPackage, launchers, repository, 32.dp)
                    } else if (menuFolder != null) {
                        FolderFace(
                            folder = menuFolder,
                            appsByKey = appsByKey,
                            repository = repository,
                            iconSizePx = folderIconPx,
                            look = loaded.folderLook,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                ItemMenu(
                    title = menu.title,
                    actions = menu.actions,
                    steppers = menu.steppers,
                    quickActions = menu.quickActions,
                    anchor = menu.anchor,
                    visible = openMenu != null,
                    onDismiss = closeMenu,
                    onHidden = { menuLeaving = false },
                    speed = motion.stiffnessScale,
                    header = if (menuApp != null || menuPackage != null || menuFolder != null) header else null,
                )
            } else if ((current == Screen.HOME || current == Screen.DRAWER) && carry == null) {
                recent.current?.let { edit ->
                    UndoPill(edit.hidden, { undo(edit) }, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
}

/**
 * Isolates the hidden/shown toggle of the drawer so switching from closed to open only updates
 * this thin wrapper's semantics, never recomposing KiriApp or HomeSurface. The apps of a closed
 * drawer take no focus: each one asks [LocalOutOfSight] when the focus looks for a place.
 */
@Composable
private fun DrawerVisibilityGate(
    isShown: () -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shown by remember(isShown) { derivedStateOf(isShown) }
    // Give UI Automator a stable marker even when the user hides the search shortcut.
    val gate = if (shown) modifier.semantics {
        testTagsAsResourceId = true
        testTag = "kiri_drawer"
    } else modifier.clearAndSetSemantics { }
    val outer = LocalOutOfSight.current
    val outOfSight = remember(outer, isShown) { { outer() || !isShown() } }
    CompositionLocalProvider(LocalOutOfSight provides outOfSight) {
        Box(gate) { content() }
    }
}

/** A choice between two in a menu: minus goes to the [first], plus to the [second]. */
private fun eitherStepper(
    label: String,
    first: String,
    second: String,
    isSecond: Boolean,
    choose: (second: Boolean) -> (() -> Unit)?,
): MenuStepper = MenuStepper(
    label = label,
    valueText = if (isSecond) second else first,
    onDecrease = if (isSecond) choose(false) else null,
    onIncrease = if (isSecond) null else choose(true),
    values = listOf(first, second),
    named = true,
)

/**
 * What Home and Drawer show while the settings cover them: what they showed when the settings
 * came over them (see `behind` in [KiriApp]).
 */
@Immutable
private class Behind(
    val homeLayout: HomeLayout,
    val homeSpec: GridSpec,
    val drawerSpec: GridSpec,
    val drawerLook: DrawerLook,
    val labelLook: LabelLook,
    val glassTile: GlassBevel.Tile?,
    val iconSettings: IconSettings,
    val folderLook: FolderLook,
    val glassColors: GlassColors,
)

/**
 * How long a new list of apps must stand before what an app moved to is followed: an app
 * switching its icon turns two entries on and off, and between the two it may list neither.
 */
private const val APP_MOVE_SETTLE_MS = 1_000L

/** How tall names are guessed to be, room above them included, before the home screen was laid out. */
private const val NAMES_GUESS_DP = 38f

/** How long an opened app has to come over the launcher before its screen comes back. */
private const val LAUNCH_PATIENCE_MS = 1500L

/** How finely the blur follows the drawer: this many steps between closed and open. */
private const val BLUR_STEPS = 20f

/** How many apps show the look of icons while it is adjusted. */
private const val ICON_SAMPLES = 8

/** An id for a new folder: the same in both orientations, never one of the characters saved around it. */
private fun newFolderId(): String = "f" + UUID.randomUUID().toString().replace("-", "").take(12)

/**
 * A name for a folder made of [first] and [second]: what they both are, when their makers say
 * they are the same kind of app, and otherwise just "Folder".
 */
private fun newFolderName(context: Context, repository: AppRepository, first: AppEntry?, second: AppEntry?): String {
    val kinds = listOfNotNull(first, second).map { repository.category(it) }.distinct()
    val name = when (kinds.singleOrNull()) {
        ApplicationInfo.CATEGORY_GAME -> R.string.folder_games
        ApplicationInfo.CATEGORY_AUDIO -> R.string.folder_music
        ApplicationInfo.CATEGORY_VIDEO -> R.string.folder_video
        ApplicationInfo.CATEGORY_IMAGE -> R.string.folder_photos
        ApplicationInfo.CATEGORY_SOCIAL -> R.string.folder_social
        ApplicationInfo.CATEGORY_NEWS -> R.string.folder_news
        ApplicationInfo.CATEGORY_MAPS -> R.string.folder_maps
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> R.string.folder_productivity
        else -> R.string.folder_default
    }
    return context.getString(name)
}

/** How much the wallpaper is blurred under the sheet of the settings: only its colours stay. */
private val DEEP_BLUR = 64.dp

/**
 * Where the drawer sheet is between closed (0) and fully open (1).
 *
 * A finger moves it directly with [dragBy]; when the finger lets go, or when the drawer is
 * opened or closed some other way, [settle] glides it the rest of the way on a spring that
 * starts at the speed the finger had.
 */
@Stable
private class DrawerMotion(initiallyOpen: Boolean, private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(if (initiallyOpen) 1f else 0f)
        private set

    /** How many pixels the sheet travels from closed to open: the height of the screen. */
    var travelPx = 1f

    /** The person's choice of speed, as a factor on the stiffness of the spring. */
    var stiffnessScale = 1f

    private var settling: Job? = null
    private var settlingTo = progress

    /** Moves the sheet by [deltaY] pixels (down is positive). Returns the pixels it used. */
    fun dragBy(deltaY: Float): Float {
        settling?.cancel()
        val from = progress
        progress = (from - deltaY / travelPx).coerceIn(0f, 1f)
        return (from - progress) * travelPx
    }

    /** Whether a sheet released at [velocityUp] pixels a second should end up open. */
    fun restsOpen(velocityUp: Float, wasOpen: Boolean, flingPx: Float): Boolean = when {
        velocityUp > flingPx -> true
        velocityUp < -flingPx -> false
        wasOpen -> progress > 0.75f
        else -> progress > 0.2f
    }

    /** Closes the sheet at once, as when it is out of sight. */
    fun closeNow() {
        settling?.cancel()
        settlingTo = 0f
        progress = 0f
    }

    fun settle(open: Boolean, velocityY: Float = 0f) {
        val target = if (open) 1f else 0f
        if (settling?.isActive == true && settlingTo == target) return
        settling?.cancel()
        settlingTo = target
        settling = scope.launch {
            animate(
                initialValue = progress,
                targetValue = target,
                initialVelocity = -velocityY / travelPx,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow * stiffnessScale,
                    visibilityThreshold = 0.0005f,
                ),
            ) { value, _ -> progress = value.coerceIn(0f, 1f) }
        }
    }
}

/** How the drawer answers a finger that pulls it down from the top of its list. */
@Immutable
class DrawerPull(
    val isPulled: () -> Boolean,
    val dragBy: (deltaY: Float) -> Float,
    val release: (velocityY: Float) -> Unit,
)

/**
 * The app drawer: every app, full screen, on a sheet of tinted glass over the wallpaper.
 * Pulling down while already at the top of the list drags the whole sheet down with the finger.
 *
 * [settle] says how far open the sheet is, for the apps to settle onto it a moment after it
 * arrives (see [drawerContents]). Without it the apps are simply there, as in a preview.
 *
 * [sheet] draws the glass of the sheet, given its tint: what it shows through itself (the
 * blurred wallpaper) under the tint. Without it the sheet is only the tint, as in a preview.
 *
 * [contentsAway] moves the apps alone, over a sheet that stays: as an app opened from the
 * drawer comes and goes.
 */
@Composable
fun DrawerSurface(
    apps: List<AppEntry>,
    spec: GridSpec,
    look: DrawerLook,
    repository: AppRepository,
    interactive: Boolean,
    onLaunch: (app: AppEntry, iconBounds: Rect?) -> Unit,
    modifier: Modifier = Modifier,
    pull: DrawerPull? = null,
    onLongPress: ((app: AppEntry, iconBounds: Rect) -> Unit)? = null,
    settle: (() -> Float)? = null,
    sheet: (DrawScope.(tint: Color) -> Unit)? = null,
    contentsAway: (GraphicsLayerScope.() -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
) {
    // The sheet is glass too: it takes the colour and clarity of all glass.
    val finish = LocalGlassColors.current.finish
    val glass = look.glass.spec(finish.opacityOf(look.opacityPercent), finish.tint)
    val currentPull by rememberUpdatedState(pull)

    val sheetScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val sheet = currentPull ?: return Offset.Zero
                // Scrolling back up while the sheet is part of the way down lifts the sheet first.
                return if (source == NestedScrollSource.UserInput && available.y < 0f && sheet.isPulled()) {
                    Offset(0f, sheet.dragBy(available.y))
                } else {
                    Offset.Zero
                }
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val sheet = currentPull ?: return Offset.Zero
                // The list is at its top and the finger still pulls down: the sheet goes along.
                return if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    Offset(0f, sheet.dragBy(available.y))
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val sheet = currentPull ?: return Velocity.Zero
                if (!sheet.isPulled()) return Velocity.Zero
                sheet.release(available.y)
                return available
            }
        }
    }

    // The drawer keeps clear of the system bars at its sides. At the top and bottom the grid
    // reaches under them, and the apps are scrolled on to the edges of the screen: into a soft
    // mist under the status bar. A preview sits inside a screen that already made room, so the
    // same room is taken by value in both.
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val sides = Modifier.padding(
        start = bars.calculateStartPadding(direction),
        end = bars.calculateEndPadding(direction),
    )
    val insetModifier = if (interactive) sides.nestedScroll(sheetScroll) else sides

    Box(
        modifier = modifier
            .fillMaxSize()
            // The glass of the sheet: what it shows through itself, under its tint.
            .drawBehind { sheet?.invoke(this, glass.fill) ?: drawRect(glass.fill) }
            .then(insetModifier),
    ) {
        // The sheet is the glass here, with the blurred wallpaper behind all of it. Glass on
        // the sheet, such as the plate of an icon, only adds its tint: showing the wallpaper
        // again would cut a hole in the sheet.
        CompositionLocalProvider(LocalBackdrop provides null) {
            Box(
                Modifier
                    .fillMaxSize()
                    // Read only while drawing: the apps follow the sheet without being rebuilt.
                    .graphicsLayer {
                        settle?.let { drawerContents(it()) }
                        contentsAway?.invoke(this)
                    },
            ) {
                AppGrid(
                    apps = apps,
                    spec = spec,
                    repository = repository,
                    labelStyle = appLabelStyle().copy(color = glass.content),
                    interactive = interactive,
                    onLaunch = onLaunch,
                    onLongPress = onLongPress,
                    topRoom = bars.calculateTopPadding(),
                    bottomRoom = bars.calculateBottomPadding(),
                    onSearch = onSearch,
                )
            }
        }
    }
}

/**
 * Whose glass the colour screen is for, kept as text so it survives a rotation: nothing for all
 * glass, else one app's icon or one widget of the home screen.
 */
private object GlassColorFor {
    private const val APP = "app:"
    private const val WIDGET = "widget:"

    fun app(appKey: String): String = APP + appKey

    fun widget(itemId: Long): String = WIDGET + itemId

    fun appOf(text: String?): String? = text?.takeIf { it.startsWith(APP) }?.removePrefix(APP)

    fun widgetOf(text: String?): Long? = text?.takeIf { it.startsWith(WIDGET) }?.removePrefix(WIDGET)?.toLongOrNull()
}

/** How many icons the colour of all glass is tried on. */
private const val GLASS_SAMPLE_APPS = 4
