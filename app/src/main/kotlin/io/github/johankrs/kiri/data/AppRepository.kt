package io.github.johankrs.kiri.data

import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.LruCache
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.PinnedShortcuts
import io.github.johankrs.kiri.core.look.IconChoice
import io.github.johankrs.kiri.core.look.IconSettings
import io.github.johankrs.kiri.core.sortedByLabel
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/**
 * Reads the installed apps and their icons from the system, always off the main thread.
 *
 * One instance serves the whole process, so rotating the screen or switching themes never drops
 * rendered icons or re-parses icon packs.
 */
@Stable
class AppRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager
    private val launcherApps: LauncherApps? = appContext.getSystemService(LauncherApps::class.java)
    private val iconCacheKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
        .toInt()
        .coerceIn(MIN_ICON_CACHE_KB, MAX_ICON_CACHE_KB)
    private val icons = object : LruCache<String, IconPicture>(iconCacheKb) {
        override fun sizeOf(key: String, value: IconPicture): Int =
            value.bitmap.width * value.bitmap.height * 4 / 1024 + 1
    }

    /**
     * Icons are dressed on a few cores, never all of them: two are left to the UI thread and the
     * RenderThread. A phone with eight cores gets four, a TV with four gets two.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val iconDispatcher = Dispatchers.Default.limitedParallelism(
        (Runtime.getRuntime().availableProcessors() - 2).coerceIn(MIN_ICON_THREADS, MAX_ICON_THREADS),
    )
    private val renderScope = CoroutineScope(SupervisorJob() + iconDispatcher)
    private val inFlight = ConcurrentHashMap<String, Deferred<IconPicture?>>()

    /** One full-quality banner per TV entry and package revision, charged once to the LRU. */
    private val banners = object : LruCache<String, AppBanner>(BANNER_CACHE_KB) {
        override fun sizeOf(key: String, value: AppBanner): Int =
            (value.picture?.let { it.width * it.height * 4 / 1024 } ?: 0) + 1
    }

    /** Reads icon packs, for apps whose icon was changed. */
    val iconPacks = IconPacks(appContext)

    /**
     * How icons look: the look they all share, and what was chosen for single apps, by
     * `AppEntry.key`. Null until the saved settings were read: until then no icon is shown, so
     * none is seen changing right after it appears. It is observable state: what draws an icon
     * is redrawn when something about it changes.
     */
    var iconSettings: IconSettings? by mutableStateOf(null)

    /** The icon picked for each app that has one, or null while that is not known yet. */
    val iconChoices: Map<String, IconChoice>? get() = iconSettings?.choices

    // Read only by the art that depends on this package. Changing one app must not reload the grid.
    private val revisions = ConcurrentHashMap<String, MutableIntState>()

    fun revision(packageName: String): Int = revisions.computeIfAbsent(packageName) { mutableIntStateOf(0) }.intValue

    fun artRevision(app: AppEntry, settings: IconSettings?): Long {
        val pack = settings?.choices?.get(app.key)?.pack
        return (revision(app.packageName).toLong() shl 32) or ((pack?.let(::revision) ?: 0).toLong() and 0xffffffffL)
    }

    /** Package callbacks and failures on launch both arrive on the main thread. */
    internal fun invalidatePackage(packageName: String, shortcutOnly: Boolean = false) {
        revisions[packageName]?.let { it.intValue++ }
        if (!shortcutOnly) {
            iconPacks.invalidate(packageName)
            appChanges++
        } else shortcutChanges++
    }

    /** Goes up when an app is installed, updated, removed, (un)suspended or needs rechecking. */
    var appChanges by mutableIntStateOf(0)
        private set

    /**
     * Goes up when the shortcuts other apps put on the home screen may have changed: one was
     * added, or its app changed it. See [loadShortcuts].
     */
    var shortcutChanges by mutableIntStateOf(0)
        private set

    /** The shortcuts on the home screen as Android last told them, by `AppEntry.key`. */
    private val shortcuts = ConcurrentHashMap<String, ShortcutInfo>()

    internal val pins = ShortcutPins(java.io.File(appContext.noBackupFilesDir, "pins")) { profile, key, page ->
        val placed = SettingsStore.of(appContext).addToHome(
            profile, io.github.johankrs.kiri.core.layout.ItemContent.App(key), page, isInstalled = null,
        )
        io.github.johankrs.kiri.PinShortcutActivity.landedOn(placed?.page)
    }

    init {
        val launcherApps = launcherApps
        if (launcherApps != null) {
            val main = Handler(Looper.getMainLooper())
            runCatching {
                launcherApps.registerCallback(
                    object : LauncherApps.Callback() {
                        override fun onPackageRemoved(packageName: String, user: UserHandle) = invalidatePackage(packageName)
                        override fun onPackageAdded(packageName: String, user: UserHandle) = invalidatePackage(packageName)
                        override fun onPackageChanged(packageName: String, user: UserHandle) = invalidatePackage(packageName)

                        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
                            packageNames.forEach { invalidatePackage(it) }

                        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
                            packageNames.forEach { invalidatePackage(it) }

                        override fun onPackagesSuspended(packageNames: Array<out String>, user: UserHandle) =
                            packageNames.forEach { invalidatePackage(it) }
                        override fun onPackagesUnsuspended(packageNames: Array<out String>, user: UserHandle) =
                            packageNames.forEach { invalidatePackage(it) }

                        // Only the home screen app hears this, and only about its shortcuts.
                        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) {
                            main.post { forgetShortcutIcons(packageName, shortcuts) }
                        }
                    },
                    main,
                )
            }
        }
    }

    /** Releases memory when the system asks (important on lower-RAM devices such as Android TVs). */
    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            iconPacks.trimMemory(aggressive = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            icons.trimToSize(icons.maxSize() / 2)
            banners.trimToSize(banners.maxSize() / 2)
            IconRenderer.clearCaches()
        }
    }

    data class Catalog(val apps: List<AppEntry>, val tvAppKeys: Set<String>?)

    suspend fun loadApps(formFactor: FormFactor): List<AppEntry> = loadCatalog(formFactor).apps

    suspend fun loadCatalog(formFactor: FormFactor): Catalog = withContext(Dispatchers.Default) {
        val tv = if (formFactor == FormFactor.TV) query(Intent.CATEGORY_LEANBACK_LAUNCHER) else null
        val entries = if (tv != null) {
            // Prefer an app's TV entry, but keep sideloaded apps that only have a phone entry.
            val tvPackages = tv.mapTo(HashSet()) { it.packageName }
            tv + query(Intent.CATEGORY_LAUNCHER).filter { it.packageName !in tvPackages }
        } else {
            query(Intent.CATEGORY_LAUNCHER)
        }
        Catalog(entries.distinctBy { it.key }.sortedByLabel(), tv?.mapTo(LinkedHashSet()) { it.key })
    }

    /** A larger home banner also fits the catalog. Never stretch a smaller one for a higher zoom. */
    fun cachedBanner(app: AppEntry, widthPx: Int): AppBanner? = readyBanner(bannerKey(app), widthPx)

    private fun bannerKey(app: AppEntry) = "${app.key}@${revision(app.packageName)}"

    private fun readyBanner(key: String, widthPx: Int): AppBanner? =
        banners.get(key)?.takeIf { it.picture == null || it.picture.width >= widthPx }

    /**
     * The banner [app] came with for a TV's home screen, [widthPx] wide and 16:9: the one of its
     * TV entry, or else the one of the whole app. Many apps made for phones have none.
     */
    suspend fun loadBanner(app: AppEntry, widthPx: Int): AppBanner {
        val key = bannerKey(app)
        readyBanner(key, widthPx)?.let { return it }
        return withContext(iconDispatcher) {
            readyBanner(key, widthPx)?.let { return@withContext it }
            val drawable = runCatching { packageManager.getActivityBanner(app.componentName()) }.getOrNull()
                ?: runCatching { packageManager.getApplicationBanner(app.packageName) }.getOrNull()
            val picture = drawable?.let { art ->
                runCatching { art.toBitmap(widthPx, (widthPx * 9 + 8) / 16).asImageBitmap() }.getOrNull()
            }
            // The catalog and the fading home can finish in either order. A smaller
            // request finishing last must not replace the sharper image or evict it.
            synchronized(banners) {
                val current = banners.get(key)
                if (current?.picture != null && (picture == null || current.picture.width >= picture.width)) {
                    current
                } else {
                    AppBanner(picture).also { banners.put(key, it) }
                }
            }
        }
    }

    /** The icon if it was already made at this size. Instant, so it can be asked while drawing. */
    fun cachedIcon(app: AppEntry, sizePx: Int, settings: IconSettings): IconPicture? =
        icons.get(cacheKey(app, sizePx, settings))

    /**
     * The icon of [app] dressed in the look of [settings]: the one picked for it, or its own
     * when none was picked or the picked one is gone (the icon pack was uninstalled, for example).
     * Concurrent requests for the same icon share one render pass.
     */
    suspend fun loadIcon(app: AppEntry, sizePx: Int, settings: IconSettings): IconPicture? {
        if (sizePx <= 0) return null
        val cacheKey = cacheKey(app, sizePx, settings)
        icons.get(cacheKey)?.let { return it }
        // The render is made lazily and only started once it is in the map: a render that
        // finished at once could otherwise try to take itself out of the map before it was put
        // there, and stay in it for good.
        var made: Deferred<IconPicture?>? = null
        val deferred = inFlight.computeIfAbsent(cacheKey) {
            renderScope.async(start = CoroutineStart.LAZY) {
                icons.get(cacheKey) ?: runCatching {
                    val drawable = settings.choices[app.key]?.let { iconPacks.drawable(it) }
                        ?: ownDrawable(app)
                    IconRenderer.render(
                        drawable = drawable,
                        size = sizePx,
                        look = settings.look,
                        appArtPercent = settings.artPercents[app.key],
                        appGround = settings.grounds[app.key],
                    )
                }.getOrNull()?.also { icons.put(cacheKey, it) }
            }.also { made = it }
        }
        if (deferred === made) {
            deferred.invokeOnCompletion { inFlight.remove(cacheKey, deferred) }
            deferred.start()
        }
        return deferred.await()
    }

    /** The icon [app] came with, untouched: no pack, no shape, no glass. */
    suspend fun loadOwnIcon(app: AppEntry, sizePx: Int): ImageBitmap? = withContext(iconDispatcher) {
        runCatching {
            ownDrawable(app).toBitmap(sizePx, sizePx).asImageBitmap()
        }.getOrNull()
    }

    /** The icon [app] came with: a shortcut's own picture, or else its app's. */
    private fun ownDrawable(app: AppEntry): Drawable =
        if (app.isShortcut) shortcutDrawable(app) else packageManager.getActivityIcon(app.componentName())

    /**
     * The picture of the shortcut [app], as its app made it, or else the icon of that app:
     * a shortcut that cannot be read (Kiri is not the home screen app just now) still shows
     * where it comes from.
     */
    private fun shortcutDrawable(app: AppEntry): Drawable {
        val info = shortcuts[app.key]
        val own = info?.let { shortcut -> runCatching { launcherApps?.getShortcutIconDrawable(shortcut, ICON_DPI) }.getOrNull() }
        return own ?: packageManager.getApplicationIcon(app.packageName)
    }

    /**
     * The picture of [shortcut], a shortcut an app asks to put on the home screen, dressed in
     * the look of [settings] like the icons already there. Null when it has none.
     */
    suspend fun renderShortcut(shortcut: ShortcutInfo, sizePx: Int, settings: IconSettings): IconPicture? = withContext(iconDispatcher) {
        runCatching {
            // The app's own icon stands in for a picture that cannot be read.
            val drawable = runCatching { launcherApps?.getShortcutIconDrawable(shortcut, ICON_DPI) }.getOrNull()
                ?: packageManager.getApplicationIcon(shortcut.`package`)
            IconRenderer.render(drawable = drawable, size = sizePx, look = settings.look, appArtPercent = null, appGround = null)
        }.getOrNull()
    }

    /**
     * The shortcuts other apps put on the home screen, as entries Kiri shows like apps (see
     * [PinnedShortcuts]), each named as its app named it. Null when Android does not tell:
     * only the home screen app may read them. They are never in the drawer.
     */
    suspend fun loadShortcuts(): List<AppEntry>? = withContext(Dispatchers.Default) {
        val launcherApps = launcherApps ?: return@withContext null
        if (!runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)) return@withContext null
        val query = LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
        val found = runCatching { launcherApps.getShortcuts(query, Process.myUserHandle()) }.getOrNull()
            ?: return@withContext null
        val byKey = found.filter { it.isEnabled }.associateBy { PinnedShortcuts.key(it.`package`, it.id) }
        shortcuts.keys.retainAll(byKey.keys)
        shortcuts.putAll(byKey)
        byKey.values.map(::shortcutEntry).sortedByLabel()
    }

    /** [info] as an entry Kiri shows like an app. */
    fun shortcutEntry(info: ShortcutInfo): AppEntry = AppEntry(
        packageName = info.`package`,
        activityName = PinnedShortcuts.activityName(info.id),
        label = (info.shortLabel?.takeIf { it.isNotBlank() } ?: info.longLabel ?: "").toString(),
    )

    /**
     * A shortcut was just put on the home screen: it is read again. Android tells as much only
     * to a home screen in front, and Kiri may not be.
     */
    fun noteShortcutAdded(info: ShortcutInfo) {
        shortcuts[PinnedShortcuts.key(info.`package`, info.id)] = info
        Handler(Looper.getMainLooper()).post { invalidatePackage(info.`package`, shortcutOnly = true) }
    }

    /**
     * The shortcuts of [packageName] changed; [now] are the ones it has now. The pictures of
     * those that changed are made again the next time they are shown.
     */
    private fun forgetShortcutIcons(packageName: String, now: List<ShortcutInfo>) {
        val fresh = now.associateBy { PinnedShortcuts.key(it.`package`, it.id) }
        val known = shortcuts.keys.filter { it.startsWith("$packageName/") }
        for (appKey in known) {
            val after = fresh[appKey]
            if (after != null && after.lastChangedTimestamp == shortcuts[appKey]?.lastChangedTimestamp) continue
            if (after != null) shortcuts[appKey] = after else shortcuts.remove(appKey)
        }
        invalidatePackage(packageName, shortcutOnly = true)
    }

    /**
     * Opens the shortcut [app], growing out of [sourceBounds] on screen. False when Android would
     * not: Kiri is not the home screen app, or the shortcut was taken away or turned off.
     */
    fun startShortcut(app: AppEntry, sourceBounds: Rect?, options: Bundle?): Boolean {
        val id = PinnedShortcuts.idOf(app.key) ?: return false
        val launcherApps = launcherApps ?: return false
        return runCatching {
            launcherApps.startShortcut(app.packageName, id, sourceBounds, options, Process.myUserHandle())
        }.isSuccess
    }

    /** Everything the picture of an icon depends on. Another app's settings are not part of it. */
    private fun cacheKey(app: AppEntry, sizePx: Int, settings: IconSettings): String {
        val look = settings.look
        return "${app.key}@${artRevision(app, settings)}@$sizePx@${settings.choices[app.key]?.stored.orEmpty()}" +
            "@${look.shape.key}.${look.glassUse.key}.${look.glass.key}.${look.glassOpacity}.${look.artPercent}" +
            "@${look.relief.key}.${look.edgeLight.key}.${look.edgeWidth}.${look.shadow.key}" +
            "@${settings.artPercents[app.key] ?: ""}@${settings.grounds[app.key]?.key.orEmpty()}"
    }

    /**
     * The entry Android opens for [packageName] as a whole, by `AppEntry.key`: on a TV its TV
     * entry first. Null when it has none, or the package is not there.
     */
    fun mainEntryKey(packageName: String, formFactor: FormFactor): String? = runCatching {
        val tv = if (formFactor == FormFactor.TV) packageManager.getLeanbackLaunchIntentForPackage(packageName) else null
        (tv ?: packageManager.getLaunchIntentForPackage(packageName))?.component?.let { "${it.packageName}/${it.className}" }
    }.getOrNull()

    fun launchIntent(app: AppEntry): Intent = Intent(Intent.ACTION_MAIN)
        .setComponent(app.componentName())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    /** The system screen about [app], where it can also be uninstalled. */
    fun infoIntent(app: AppEntry): Intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.fromParts("package", app.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Ways to show the page of [app] in a store, best first: in the Play Store, then in any
     * store app, then on the Play Store's website. The first one that opens is enough.
     */
    fun storeIntents(app: AppEntry): List<Intent> {
        val market = "market://details?id=${app.packageName}".toUri()
        val web = "https://play.google.com/store/apps/details?id=${app.packageName}".toUri()
        return listOf(
            Intent(Intent.ACTION_VIEW, market).setPackage(PLAY_STORE),
            Intent(Intent.ACTION_VIEW, market),
            Intent(Intent.ACTION_VIEW, web),
        ).onEach { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    }

    /** Asks Android to uninstall [app]: it shows its own confirmation first. */
    fun uninstallIntent(app: AppEntry): Intent = Intent(Intent.ACTION_DELETE)
        .setData(Uri.fromParts("package", app.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Whether [app] can be uninstalled. Apps that came with the system cannot (Android would only
     * offer to remove their updates), so they are not offered for it.
     */
    fun canUninstall(app: AppEntry): Boolean = runCatching {
        packageManager.getApplicationInfo(app.packageName, 0).flags and ApplicationInfo.FLAG_SYSTEM == 0
    }.getOrDefault(false)

    /**
     * What kind of app [app] is, as its maker declared it: one of the `ApplicationInfo.CATEGORY_`
     * values, `CATEGORY_UNDEFINED` when it says nothing. A new folder is named after it.
     */
    @Suppress("DEPRECATION")
    fun category(app: AppEntry): Int = runCatching {
        val info = packageManager.getApplicationInfo(app.packageName, 0)
        if (info.flags and ApplicationInfo.FLAG_IS_GAME != 0) ApplicationInfo.CATEGORY_GAME else info.category
    }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)

    private fun query(category: String): List<AppEntry> =
        packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)
            .filter { it.activityInfo.packageName != appContext.packageName }
            .map { info ->
                AppEntry(
                    packageName = info.activityInfo.packageName,
                    activityName = info.activityInfo.name,
                    label = info.loadLabel(packageManager).toString(),
                )
            }

    private fun AppEntry.componentName() = ComponentName(packageName, activityName)

    companion object {
        private const val PLAY_STORE = "com.android.vending"

        /**
         * The density shortcut pictures are read at: the sharpest a phone has, so a picture made
         * of an app's resources stays sharp at the largest icon size.
         */
        private const val ICON_DPI = DisplayMetrics.DENSITY_XXXHIGH

        /** Bounds for the rendered-icon cache, scaled to the device's heap. */
        private const val MIN_ICON_CACHE_KB = 12 * 1024
        private const val MAX_ICON_CACHE_KB = 32 * 1024

        /** Room for the banners of apps on a TV: some forty at the sizes the TV draws them. */
        private const val BANNER_CACHE_KB = 12 * 1024

        /** Bounds for how many icons are dressed at once. */
        private const val MIN_ICON_THREADS = 2
        private const val MAX_ICON_THREADS = 4

        @Volatile
        private var instance: AppRepository? = null

        fun of(context: Context): AppRepository = instance ?: synchronized(this) {
            instance ?: AppRepository(context.applicationContext).also { instance = it }
        }
    }
}

/** The banner an app came with for a TV: [picture] is null when it has none. */
class AppBanner(val picture: ImageBitmap?)
