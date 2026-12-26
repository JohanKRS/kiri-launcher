package io.github.johankrs.kiri

import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.GridProfile
import io.github.johankrs.kiri.core.PinnedShortcuts
import io.github.johankrs.kiri.core.Surface
import io.github.johankrs.kiri.core.layout.startPage
import io.github.johankrs.kiri.core.look.GlassBevel
import io.github.johankrs.kiri.core.look.Theme
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.data.IconPicture
import io.github.johankrs.kiri.data.SettingsStore
import io.github.johankrs.kiri.data.WallpaperSource
import io.github.johankrs.kiri.ui.LocalIconSettings
import io.github.johankrs.kiri.ui.PinSheet
import io.github.johankrs.kiri.ui.theme.Backdrop
import io.github.johankrs.kiri.ui.theme.GlassColors
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.LocalBackdrop
import io.github.johankrs.kiri.ui.theme.wallpaperHueOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Where Android sends an app that asks to put a shortcut on the home screen: a browser adding
 * a website ("Add to home screen"), a contacts app adding a person, a maps app a route. Its
 * being here is what tells apps that Kiri takes shortcuts at all: without it, browsers do not
 * even offer to add one. Android asks only the home screen app chosen in its settings.
 *
 * It shows over the app that asked (see [PinSheet]), and on "Add" tells Android to keep the
 * shortcut for Kiri and puts it in the first free place of the home screen from its main page,
 * where Home shows it next (see [takeLandedPage]). The home screen of a TV takes no shortcuts.
 */
class PinShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val request = runCatching { getSystemService(LauncherApps::class.java)?.getPinItemRequest(intent) }.getOrNull()
        val shortcut = request
            ?.takeIf { it.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT && it.isValid }
            ?.shortcutInfo
            // Kiri shows the apps of the device's owner only, not those of a work profile.
            ?.takeIf { it.userHandle == Process.myUserHandle() }
        if (request == null || shortcut == null || isTelevision()) {
            finish()
            return
        }
        val repository = AppRepository.of(this)
        val settings = SettingsStore.of(this)
        val source = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(shortcut.`package`, 0)).toString()
        }.getOrNull()

        setContent {
            val backdrop = remember { Backdrop() }
            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                PinShortcutScreen(
                    shortcut = shortcut,
                    source = source,
                    repository = repository,
                    settings = settings,
                    backdrop = backdrop,
                    accept = { runCatching { request.accept() }.getOrDefault(false) },
                    onDone = { finish() },
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Left without an answer (Home, another app): nothing is added, and nothing waits behind.
        if (!isChangingConfigurations && !isFinishing) finish()
    }

    companion object {
        @Volatile
        private var landedPage: Int? = null

        /**
         * The page of the home screen a shortcut was last put on, once: the home screen goes
         * there when it is next in front, so the new shortcut is seen. Null when none was put
         * there since it last asked.
         */
        fun takeLandedPage(): Int? = landedPage.also { landedPage = null }

        /** A shortcut was just put on [page] of the home screen (see [takeLandedPage]). */
        internal fun landedOn(page: Int?) {
            landedPage = page
        }
    }
}

/**
 * The sheet that asks whether to add [shortcut], with the look of the home screen as the
 * person set it. [accept] tells Android to keep the shortcut and answers whether it did.
 */
@Composable
private fun PinShortcutScreen(
    shortcut: ShortcutInfo,
    source: String?,
    repository: AppRepository,
    settings: SettingsStore,
    backdrop: Backdrop,
    accept: () -> Boolean,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val application = context.applicationContext
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val formFactor = remember(configuration) {
        FormFactor.of(isTelevision = false, smallestWidthDp = configuration.smallestScreenWidthDp)
    }
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val homeProfile = remember(formFactor, landscape) { GridProfile(Surface.HOME, formFactor, landscape) }
    val drawerProfile = remember(formFactor, landscape) { GridProfile(Surface.DRAWER, formFactor, landscape) }
    val stored by remember(homeProfile, drawerProfile) { settings.snapshot(homeProfile, drawerProfile) }.collectAsState(initial = null)
    val loaded = stored ?: return

    // The wallpaper, blurred as the drawer blurs it, for the window onto the home screen.
    val wallpaper = remember { WallpaperSource.of(context) }
    val blurPx = with(density) { loaded.drawerLook.blurDp.dp.toPx() }
    LaunchedEffect(backdrop.screenSize, blurPx) {
        backdrop.image = wallpaper.blurred(backdrop.screenSize, blurPx)
    }
    val image = backdrop.image
    val wallpaperHue by produceState<Float?>(null, image) {
        value = image?.let { withContext(Dispatchers.Default) { wallpaperHueOf(it) } }
    }

    val label = remember(shortcut) { repository.shortcutEntry(shortcut).label }
    val iconPx = with(density) { loaded.homeSpec.iconSizeDp.dp.roundToPx() }
    val icon by produceState<IconPicture?>(null, shortcut, iconPx, loaded.iconSettings) {
        value = repository.renderShortcut(shortcut, iconPx, loaded.iconSettings)
    }

    var visible by remember { mutableStateOf(true) }
    var answered by remember { mutableStateOf(false) }
    val theme = loaded.theme ?: Theme.default(tv = false)
    val glassTile = remember(loaded.iconSettings.look) { GlassBevel.Tile.of(loaded.iconSettings.look) }
    val glassColors = remember(loaded.glassColor, wallpaperHue) { GlassColors(loaded.glassColor, wallpaperHue) }

    KiriTheme(
        dark = theme.isDark(systemDark = isSystemInDarkTheme()),
        labelLook = loaded.labelLook,
        glassTile = glassTile,
        glassColors = glassColors,
    ) {
        CompositionLocalProvider(LocalIconSettings provides loaded.iconSettings) {
            Box(Modifier.fillMaxSize().onSizeChanged { backdrop.screenSize = it }) {
                PinSheet(
                    label = label,
                    source = source,
                    icon = icon,
                    spec = loaded.homeSpec,
                    visible = visible,
                    speed = loaded.motion.stiffnessScale,
                    onAdd = {
                        if (!answered) {
                            answered = true
                            val result = repository.pins.submit(
                                homeProfile, PinnedShortcuts.key(shortcut.`package`, shortcut.id), loaded.homeLayout.startPage,
                                accept = { accept().also { if (it) repository.noteShortcutAdded(shortcut) } },
                                onFailure = {
                                    application.mainExecutor.execute {
                                        android.widget.Toast.makeText(application, R.string.pin_failed, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                },
                            )
                            // Only the closing animation depends on this composition.
                            scope.launch {
                                result.await()
                                visible = false
                            }
                        }
                    },
                    onCancel = {
                        if (!answered) {
                            answered = true
                            visible = false
                        }
                    },
                    onHidden = onDone,
                )
            }
        }
    }
}
