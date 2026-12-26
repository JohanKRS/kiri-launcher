package io.github.johankrs.kiri.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.johankrs.kiri.core.AppNames
import io.github.johankrs.kiri.core.FormFactor
import io.github.johankrs.kiri.core.GridProfile
import io.github.johankrs.kiri.core.HiddenApps
import io.github.johankrs.kiri.core.Surface
import io.github.johankrs.kiri.core.look.GlassColor
import io.github.johankrs.kiri.core.look.IconChoice
import io.github.johankrs.kiri.core.look.IconGround
import io.github.johankrs.kiri.core.look.IconLook
import io.github.johankrs.kiri.core.look.WidgetLook
import io.github.johankrs.kiri.core.tv.TvBanner
import io.github.johankrs.kiri.core.tv.TvHomeItems
import io.github.johankrs.kiri.core.tv.TvInputNames
import io.github.johankrs.kiri.core.tv.TvItem
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsSnapshotTest {
    private val home = GridProfile(Surface.HOME, FormFactor.TV, true)
    private val drawer = home.copy(surface = Surface.DRAWER)
    private val apps = List(120) { TvItem.App("test/Channel$it") }
    private val hdmi = TvItem.Input("hdmi1")
    private val widget = WidgetLook(marginLevel = 2)
    private val icon = IconChoice("test.pack", "custom")
    private val firstKey = apps.first().appKey
    private val before = mutablePreferencesOf().apply {
        this[stringPreferencesKey(TvHomeItems.KEY)] = TvHomeItems.encode(TvHomeItems(apps + hdmi))
        this[stringPreferencesKey(TvInputNames.storageKey(hdmi.inputId))] = "Console"
        this[stringPreferencesKey(WidgetLook.storageKey(18))] = widget.encode()
        this[stringPreferencesKey(IconChoice.storageKey(firstKey))] = icon.stored
        this[stringPreferencesKey(IconLook.appGroundKey(firstKey))] = IconGround.GLASS.key
        this[stringPreferencesKey(GlassColor.appKey(firstKey))] = GlassColor.Plain.encode()
        for ((index, app) in apps.withIndex()) {
            this[stringPreferencesKey(AppNames.storageKey(app.appKey))] = "Canal $index"
            this[stringPreferencesKey(TvBanner.storageKey(app.key))] = TvBanner.Kiri.stored
            this[intPreferencesKey(IconLook.appArtKey(app.appKey))] = 90
        }
    }.toPreferences()
    private val after = before.toMutablePreferences().apply {
        this[booleanPreferencesKey(HiddenApps.storageKey(apps.first().appKey))] = true
        this[stringPreferencesKey(TvHomeItems.KEY)] = TvHomeItems.encode(TvHomeItems(apps.drop(1) + hdmi))
    }.toPreferences()

    private class Store(override val data: Flow<Preferences>) : DataStore<Preferences> {
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = error("read only")
    }

    @Test fun homeButtonUsesTheSavedChoiceAndIgnoresTheOldFirstRunFlag() = runBlocking {
        val offered = booleanPreferencesKey("tv.button.home.offered")
        val enabled = booleanPreferencesKey("tv.button.home")
        val store = SettingsStore(Store(flow {
            emit(mutablePreferencesOf())
            emit(mutablePreferencesOf(offered to true))
            emit(mutablePreferencesOf(offered to true, enabled to true))
            emit(mutablePreferencesOf(enabled to true))
            emit(mutablePreferencesOf())
        }))
        val choices = listOf(false, true, false)
        assertEquals(choices, store.tvHomeButton.toList())
        assertEquals(choices, store.snapshot(home, drawer).toList().map { it.tv.homeButton })
    }

    @Test fun eachReadIsAtomicAndAnIdenticalUpdateDoesNotRedraw() = runBlocking {
        var subscriptions = 0
        val source = Store(flow {
            subscriptions++
            emit(before)
            emit(before)
            emit(after)
        })
        val frames = SettingsStore(source).snapshot(home, drawer).toList()
        assertEquals(1, subscriptions)
        assertEquals(2, frames.size)
        assertEquals(emptySet(), frames[0].hiddenApps)
        assertEquals(apps + hdmi, frames[0].tv.home?.items)
        assertEquals(setOf(apps.first().appKey), frames[1].hiddenApps)
        assertEquals(apps.drop(1) + hdmi, frames[1].tv.home?.items)
        for (frame in frames) {
            assertEquals("Console", frame.tv.inputNames[hdmi.inputId])
            assertEquals(widget, frame.widgetLooks[18])
            assertEquals(120, frame.appNames.size)
            assertEquals(120, frame.tv.banners.size)
            assertEquals("Canal 119", frame.appNames[apps.last().appKey])
            assertEquals(TvBanner.Kiri, frame.tv.banners[apps.last().key])
            assertEquals(icon, frame.iconSettings.choices[firstKey])
            assertEquals(IconGround.GLASS, frame.iconSettings.grounds[firstKey])
            assertEquals(GlassColor.Plain, frame.iconSettings.colors[firstKey])
            assertEquals(90, frame.iconSettings.artPercents[firstKey])
        }
    }
}
