package io.github.johankrs.kiri.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@LargeTest
@RunWith(AndroidJUnit4::class)
class KiriBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()

    @Test fun coldWithoutProfile() = cold(CompilationMode.None())

    @Test fun coldWithProfile() = cold(CompilationMode.Partial(BaselineProfileMode.Require))

    @OptIn(ExperimentalMetricApi::class)
    private fun cold(compilation: CompilationMode) = benchmark.measureRepeated(
        packageName = TARGET,
        metrics = listOf(StartupTimingMetric(), TraceSectionMetric("Kiri.settings.snapshot")),
        iterations = 5,
        startupMode = StartupMode.COLD,
        compilationMode = compilation,
        setupBlock = { pressHome() },
    ) {
        launchKiri()
    }

    @Test fun catalogWithoutProfile() = catalog(CompilationMode.None())

    @Test fun catalogWithProfile() = catalog(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun catalog(compilation: CompilationMode) = navigation(compilation) {
        device.openCatalog()
        device.browseCatalog()
        device.returnFromCatalog()
    }

    @Test fun tvHomeWithProfile() {
        assumeTrue(isTv)
        navigation(CompilationMode.Partial(BaselineProfileMode.Require)) {
            repeat(4) {
                repeat(4) { device.pressDPadRight() }
                repeat(4) { device.pressDPadLeft() }
            }
            device.waitForIdle()
        }
    }

    @OptIn(ExperimentalMetricApi::class)
    private fun navigation(
        compilation: CompilationMode,
        journey: MacrobenchmarkScope.() -> Unit,
    ) = benchmark.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric(), MemoryUsageMetric(MemoryUsageMetric.Mode.Max)),
        iterations = 5,
        compilationMode = compilation,
        setupBlock = {
            killProcess()
            device.openKiri()
        },
        measureBlock = journey,
    )
}
