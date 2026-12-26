package io.github.johankrs.kiri.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@LargeTest
@RunWith(AndroidJUnit4::class)
class KiriProfile {
    @get:Rule val profile = BaselineProfileRule()

    @Test fun launcherAndCatalog() = profile.collect(
        packageName = TARGET,
        // Dependencies already ship their own rules. Keep generated rules restricted to Kiri.
        filterPredicate = { it.substringBefore("->").contains("Lio/github/johankrs/kiri/") },
    ) {
        device.openKiri()
        device.openCatalog()
        device.browseCatalog(keyDelayMs)
        device.returnFromCatalog()
    }
}
