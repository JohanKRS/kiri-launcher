package io.github.johankrs.kiri.benchmark

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Test
import org.junit.runner.RunWith

/** Run just the UI journey on an installed build before spending time on repeated measurements. */
@RunWith(AndroidJUnit4::class)
class CatalogJourneyTest {
    @Test fun openBrowseAndReturn() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.openKiri()
        device.openCatalog()
        device.browseCatalog(keyDelayMs)
        device.returnFromCatalog()
    }
}
