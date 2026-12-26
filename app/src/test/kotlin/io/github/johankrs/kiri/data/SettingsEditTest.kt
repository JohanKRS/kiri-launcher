package io.github.johankrs.kiri.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.GridProfile
import io.github.johankrs.kiri.core.PinnedShortcuts
import io.github.johankrs.kiri.core.Surface
import io.github.johankrs.kiri.core.backup.BackupPart
import io.github.johankrs.kiri.core.layout.ItemContent
import io.github.johankrs.kiri.core.look.Theme
import io.github.johankrs.kiri.core.tv.TvHomeItems
import io.github.johankrs.kiri.core.tv.TvItem
import io.github.johankrs.kiri.core.tv.TvWidgetKind
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsEditTest {
    @get:Rule val folder = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings by lazy {
        SettingsStore(PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "edits.preferences_pb") })
    }
    private val portrait = GridProfile(Surface.HOME, FormFactor.PHONE, false)
    private val landscape = portrait.copy(landscape = true)
    private val drawer = portrait.copy(surface = Surface.DRAWER)
    private val app = ItemContent.App("org.example/App")
    private val tv = TvHomeItems(listOf(TvItem.Input("HDMI"), TvItem.App(app.appKey), TvItem.Input("antenna")))

    @After fun close() = scope.cancel()

    @Test fun drawerSearchSurvivesBackupAndDoesNotChangeOtherGrids() = runBlocking {
        val initial = settings.snapshot(portrait, drawer).first()
        val hidden = initial.drawerSpec.copy(showSearchBar = false, searchGapDp = 11)
        settings.setGridSpec(drawer, hidden)
        val backup = checkNotNull(settings.dumpAll())
        val rotated = drawer.copy(landscape = true)
        val other = settings.snapshot(landscape, rotated).first().drawerSpec
        assertTrue(other.showSearchBar)
        assertEquals(initial.drawerSpec.searchGapDp, other.searchGapDp)
        settings.setGridSpec(drawer, initial.drawerSpec)
        settings.restore(backup, setOf(BackupPart.HOME))
        val restored = settings.snapshot(portrait, drawer).first()
        assertEquals(hidden, restored.drawerSpec)
        assertEquals(initial.homeSpec, restored.homeSpec)
        settings.setGridSpec(drawer, restored.drawerSpec.copy(showSearchBar = true))
        assertEquals(11, settings.snapshot(portrait, drawer).first().drawerSpec.searchGapDp)
    }

    @Test fun undoHideRestoresFoldersBothOrientationsAndTvInOneEdit() = runBlocking {
        val group = ItemContent.Folder("f", "Trabalho", listOf("other/App", app.appKey))
        settings.addToHome(portrait, group, 0, null)
        settings.addToHome(landscape, ItemContent.App("another/App"), 0, null)
        settings.editTvHome(tv) { it }
        val before = settings.dumpAll()
        val edit = checkNotNull(settings.setAppHidden(app.appKey, true))
        assertEquals(TvItem.App(app.appKey).key, edit.tvKey)
        assertEquals(tv.without(TvItem.App(app.appKey)), settings.snapshot(portrait, drawer).first().tv.home)
        assertTrue(settings.undo(edit))
        assertEquals(before, settings.dumpAll())
        assertFalse(settings.undo(edit))
    }

    @Test fun restorePinnedShortcutAndKeepLaterTheme() = runBlocking {
        val site = ItemContent.App(PinnedShortcuts.key("browser", "place/a #1"))
        settings.addToHome(portrait, app, 0, null)
        settings.addToHome(portrait, site, 0, null)
        val before = settings.snapshot(portrait, drawer).first().homeLayout
        val edit = checkNotNull(settings.removeFromHome(portrait, site, null))
        assertFalse(settings.snapshot(portrait, drawer).first().homeLayout.contains(site))
        settings.setTheme(Theme.DARK)
        assertTrue(settings.undo(edit))
        val after = settings.snapshot(portrait, drawer).first()
        assertEquals(before, after.homeLayout)
        assertEquals(Theme.DARK, after.theme)
    }

    @Test fun selectManyPreservesBothProfilesAndSkipsUnavailableAndHiddenApps() = runBlocking {
        settings.addToHome(portrait, app, 0, null)
        settings.addToHome(landscape, ItemContent.App("org.example/Second"), 0, null)
        val original = listOf(portrait, landscape).associateWith { settings.snapshot(it, drawer).first().homeLayout }
        val add = listOf(app.appKey, "new/One", "new/Two", "new/Three", "missing/App", "new/One")
        settings.setAppHidden("new/Two", true)
        assertNotNull(settings.addAppsToHome(portrait, add, 0) { it != "missing/App" })
        for ((profile, layout) in original) {
            val updated = settings.snapshot(profile, drawer).first().homeLayout
            assertEquals(layout.items, updated.items.take(layout.items.size))
            assertEquals(layout.appKeys + setOf("new/One", "new/Three"), updated.appKeys)
        }
    }

    @Test fun laterMoveOrAddCannotBeLost() = runBlocking {
        settings.editTvHome(tv) { it }
        val edit = checkNotNull(settings.editTvHome(tv) { it.without(TvItem.Input("HDMI")) })
        settings.editTvHome(tv) { it.with(TvItem.Input("HDMI2")) }
        val next = settings.dumpAll()
        assertFalse(settings.undo(edit))
        assertEquals(next, settings.dumpAll())
        val widget = checkNotNull(settings.editTvWidgets { it.without(TvWidgetKind.CLOCK) })
        assertTrue(settings.undo(widget))
        assertEquals(next, settings.dumpAll())
    }
}
