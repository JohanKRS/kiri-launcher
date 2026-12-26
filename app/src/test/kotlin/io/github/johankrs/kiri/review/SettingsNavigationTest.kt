package io.github.johankrs.kiri.review

import io.github.johankrs.kiri.ui.Screen
import io.github.johankrs.kiri.ui.settings.FirstDetail
import io.github.johankrs.kiri.ui.settings.backFromSetting
import io.github.johankrs.kiri.ui.settings.selectSetting
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsNavigationTest {
    @Test fun switchingCategoriesReplacesTheDetailAndKeepsTheDrawer() {
        val origin = listOf(Screen.HOME, Screen.DRAWER)
        val index = origin + Screen.SETTINGS
        val next = (index + Screen.SEARCH + Screen.BACKUP).selectSetting(Screen.HOME_GRID_SETTINGS)
        assertEquals(index + Screen.HOME_GRID_SETTINGS, next)
        val chosen = next.selectSetting(FirstDetail)
        assertEquals(index + FirstDetail, chosen)
        assertEquals(index, chosen.backFromSetting(split = false))
        assertEquals(origin, chosen.backFromSetting(split = true))
        assertEquals(index, next.backFromSetting(split = true))
    }
}
