package io.github.johankrs.kiri.core.backup

import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.HiddenApps
import io.github.johankrs.kiri.core.PinnedShortcuts
import io.github.johankrs.kiri.core.layout.GridSize
import io.github.johankrs.kiri.core.layout.HomeLayout
import io.github.johankrs.kiri.core.layout.HomeLayoutCodec
import io.github.johankrs.kiri.core.layout.ItemContent
import io.github.johankrs.kiri.core.tv.TvHomeItems
import io.github.johankrs.kiri.core.tv.TvItem
import io.github.johankrs.kiri.core.tv.TvLook
import io.github.johankrs.kiri.core.tv.TvWallpaper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RestorePreviewTest {
    private val a = "gallery/Main"
    private val shortcut = PinnedShortcuts.key("browser", "kiri")
    private val home = HomeLayout().add(ItemContent.App(shortcut), GridSize(4, 6))
    private val tv = TvHomeItems(listOf(TvItem.Input("HDMI1"), TvItem.App(a)))
    private val tvSettings = mapOf(
        TvHomeItems.KEY to StoredValue.Text(TvHomeItems.encode(tv)),
        TvLook.KEY_WALLPAPER to StoredValue.Text(TvWallpaper.VIDEO.key),
    )
    private val phone = mapOf("home.phone.portrait.layout" to StoredValue.Text(HomeLayoutCodec.encode(home)))
    private val backup = Backup(
        BackupInfo(1, "A", FormFactor.TV, "1"),
        phone + tvSettings + (HiddenApps.storageKey(a) to StoredValue.Flag(true)), emptyMap(),
    )

    @Test fun selectedProfilesAndOnlyTheirMediaAreCompared() {
        val before = mutableMapOf<String, StoredValue>()
        val preview = RestorePreview.compare(before, emptyMap(), backup, setOf(BackupPart.HOME), FormFactor.PHONE)
        assertTrue(preview.externalVideo)
        assertFalse(preview.externalAlbum)
        assertEquals(setOf(a, shortcut), preview.apps)
        assertEquals(listOf(FormFactor.PHONE, FormFactor.TV), preview.homes.map { it.device })
        assertNull(preview.homes.first().before)
        assertEquals(1, preview.homes.last().after?.apps)
        assertTrue(before.isEmpty())
        val disabled = RestorePreview.compare(before, emptyMap(), backup, emptySet(), FormFactor.PHONE)
        assertFalse(disabled.externalVideo)
        assertTrue(disabled.homes.isEmpty())
        assertTrue(disabled.apps.isEmpty())
        assertEquals(disabled.before, disabled.after)
    }

    @Test fun hiddenChangesAreVisibleEvenWithHomeTurnedOff() {
        val original = tvSettings + phone
        val info = RestorePreview.compare(original, emptyMap(), backup, setOf(BackupPart.HIDDEN), FormFactor.TV)
        assertEquals(1, info.homes.size)
        val change = info.homes.single()
        assertEquals(1, change.before?.apps)
        assertEquals(0, change.after?.apps)
        assertFalse(info.externalVideo)
        assertEquals(1, info.changes[BackupPart.HIDDEN])
        val selected = setOf(BackupPart.HIDDEN, BackupPart.HOME)
        val all = RestorePreview.compare(original, emptyMap(), backup, selected, FormFactor.TV)
        assertEquals(setOf(shortcut), all.apps)
        assertEquals(tvSettings + phone, original)
    }
}
