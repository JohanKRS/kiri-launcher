package io.github.johankrs.kiri.core.backup

import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.look.PictureWallpaper
import io.github.johankrs.kiri.core.tv.TvHomeItems
import io.github.johankrs.kiri.core.tv.TvLook
import io.github.johankrs.kiri.core.tv.TvWallpaper
import io.github.johankrs.kiri.core.tv.TvWidgets

/** A difference in a specific saved layout. An absent layout is different from a deliberately empty one. */
data class HomeChange(
    val device: FormFactor,
    val landscape: Boolean?,
    val before: HomeCount?,
    val after: HomeCount?,
)

/** Read-only projection of the actual restore plan. No key values are included in the comparison. */
data class RestorePreview(
    val before: BackupSummary,
    val after: BackupSummary,
    val changes: Map<BackupPart, Int>,
    val homes: List<HomeChange>,
    val apps: Set<String>,
    val externalAlbum: Boolean,
    val externalVideo: Boolean,
) {
    companion object {
        fun compare(
            current: Map<String, StoredValue>,
            currentMarket: Map<String, StoredValue>,
            backup: Backup,
            parts: Set<BackupPart>,
            device: FormFactor,
        ): RestorePreview {
            val next = BackupPlan.restore(current, backup.settings, parts)
            val market = if (BackupPart.MARKET in parts) backup.market else currentMarket
            val changes = (current.keys + next.keys).filter { current[it] != next[it] }
                .groupingBy(BackupPart::of).eachCount().toMutableMap()
            changes[BackupPart.MARKET] = (currentMarket.keys + market.keys).count {
                !BackupPart.isMarketSecret(it) && currentMarket[it] != market[it]
            }
            val homes = buildList {
                for (factor in listOf(FormFactor.PHONE, FormFactor.TABLET)) {
                    for (landscape in listOf(false, true)) {
                        val orientation = if (landscape) "landscape" else "portrait"
                        val key = "home." + factor.name.lowercase() + "." + orientation + BackupPart.LAYOUT_SUFFIX
                        if (current[key] == next[key]) continue
                        fun count(values: Map<String, StoredValue>) =
                            values[key]?.let { BackupSummary.of(mapOf(key to it), emptyMap(), factor).home }
                        add(HomeChange(factor, landscape, count(current), count(next)))
                    }
                }
                if (current[TvHomeItems.KEY] != next[TvHomeItems.KEY] || current[TvWidgets.KEY] != next[TvWidgets.KEY]) {
                    fun tv(values: Map<String, StoredValue>) = BackupSummary.of(
                        values.filterKeys { it == TvHomeItems.KEY || it == TvWidgets.KEY }, emptyMap(), FormFactor.TV,
                    ).home
                    add(HomeChange(FormFactor.TV, null, tv(current), tv(next)))
                }
            }
            val home = BackupPart.HOME in parts
            val wallpaper = if (home) (backup.settings[TvLook.KEY_WALLPAPER] as? StoredValue.Text)?.value else null
            val album = BackupPart.WALLPAPER in parts && backup.settings[PictureWallpaper.KEY_ON] == StoredValue.Flag(true)
            return RestorePreview(
                before = BackupSummary.of(current, currentMarket, device),
                after = BackupSummary.of(next, market, device),
                changes = changes,
                homes = homes,
                apps = if (home) BackupSummary.allApps(backup.settings).intersect(BackupSummary.allApps(next)) else emptySet(),
                externalAlbum = album || wallpaper == TvWallpaper.OWN.key,
                externalVideo = wallpaper == TvWallpaper.VIDEO.key,
            )
        }
    }
}
