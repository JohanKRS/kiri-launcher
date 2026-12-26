package io.github.johankrs.kiri.benchmark

import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

internal const val TARGET = "io.github.johankrs.kiri.debug"
private const val ACTIVITY = "io.github.johankrs.kiri.MainActivity"
private val all = Pattern.compile("All apps|Todos os apps")
// The index is intentionally absent when a TV has just one row.
private val caption = Pattern.compile("OK (opens|abre)[.].*", Pattern.DOTALL)
private val indexHint = Pattern.compile(".*(Choose a letter|Escolher uma letra).*", Pattern.DOTALL)
private val prompt = Pattern.compile("Home button|Botão Home")
private val search = Pattern.compile("Search apps and settings|Buscar apps e ajustes")
private val waitMs = InstrumentationRegistry.getArguments().getString("kiri.waitMs")?.toLongOrNull() ?: 15_000L

internal fun launcherIntent(): Intent = Intent(Intent.ACTION_MAIN)
    .addCategory(Intent.CATEGORY_HOME)
    .setClassName(TARGET, ACTIVITY)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

internal val isTv: Boolean
    get() {
        val context = InstrumentationRegistry.getInstrumentation().context
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
        return uiMode.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

internal fun MacrobenchmarkScope.launchKiri() {
    startActivityAndWait(launcherIntent())
    device.waitForKiri()
}

/**
 * Catalog setup and ART collection have no startup timing metric. Wait for the real UI here.
 * Older TV releases may return incomplete gfxinfo frame rows before the first draw.
 * The timed startup benchmark still uses AndroidX startActivityAndWait.
 */
internal fun UiDevice.openKiri() {
    val intent = launcherIntent()
    val result = executeShellCommand(
        "am start -W -a ${intent.action} -c ${Intent.CATEGORY_HOME} -f ${intent.flags} -n $TARGET/$ACTIVITY",
    )
    check(!result.contains("Error:")) { result }
    waitForKiri()
}

// The Android accessibility bridge can represent a selected Compose button as checked.
private fun UiDevice.hasSelection(catalog: Boolean = false): Boolean {
    // Refresh the actual node before sending OK. A cached selector can still report the
    // previous tile for several key events when the virtual TV is busy.
    if (catalog) {
        val tile = findObject(By.pkg(TARGET).clickable(true).desc(all)) ?: return false
        return try {
            tile.isChecked || tile.isSelected
        } catch (_: StaleObjectException) {
            false
        }
    }
    fun tile() = By.pkg(TARGET).clickable(true)
    return hasObject(tile().checked(true)) || hasObject(tile().selected(true))
}

// UiDevice.pressDPadCenter waits for dispatch of DOWN before it even sends UP. Under
// software emulation this can turn a short press into a long one. Queue both together.
private fun shortOk() {
    val input = InstrumentationRegistry.getInstrumentation().uiAutomation
    val now = SystemClock.uptimeMillis()
    for (action in KeyEvent.ACTION_DOWN..KeyEvent.ACTION_UP) {
        val event = KeyEvent(
            now, now, action, KeyEvent.KEYCODE_DPAD_CENTER, 0, 0,
            KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_DPAD,
        )
        check(input.injectInputEvent(event, false)) { "Could not send OK event $action" }
    }
}

private fun UiDevice.waitForKiri() {
    check(wait(Until.hasObject(By.pkg(TARGET)), waitMs)) { "Kiri did not come to the foreground" }
    waitForIdle()
    if (isTv) {
        val offer = By.pkg(TARGET).text(prompt)
        check(wait({ hasObject(offer) || hasSelection() }, waitMs)) {
            "The TV did not show a home tile or the Home button offer"
        }
        if (hasObject(offer)) {
            // Back declines the optional first-run offer without opening Android's settings.
            pressBack()
            check(wait(Until.gone(offer), waitMs))
        }
        check(wait({ hasSelection() }, waitMs))
        waitForIdle()
    } else {
        // On a cold start the package window can be visible while the first settings
        // snapshot is still loading. Wait for Choose apps or a real home item.
        check(wait(Until.hasObject(By.pkg(TARGET).clickable(true)), waitMs)) {
            "The phone home screen did not show any controls"
        }
        waitForIdle()
    }
}

internal fun UiDevice.openCatalog() {
    if (isTv) {
        // All apps is last. Down reaches the bottom of a grid and has no effect on
        // a carousel. Right advances in either case. Never confirm a different tile.
        for (step in 0..30) {
            if (hasSelection(catalog = true)) break
            pressDPadDown()
            pressDPadRight()
        }
        check(hasSelection(catalog = true)) { "All apps was not selected on the TV home screen" }
        shortOk()
        check(wait(Until.hasObject(By.pkg(TARGET).text(caption)), waitMs)) { "TV catalog did not open" }
    } else {
        // Stay clear of the centered Choose apps button on a fresh home screen.
        val x = displayWidth / 5
        check(swipe(x, displayHeight * 4 / 5, x, displayHeight / 5, 20)) { "Drawer swipe failed" }
        check(wait(Until.hasObject(By.pkg(TARGET).text(search)), waitMs)) { "Drawer did not open" }
    }
    waitForIdle()
}

// Only the smoke test and profile generator can opt into slower remote input on software
// emulators. Timed benchmarks always run the same unpaced journey.
internal val keyDelayMs: Long
    get() = InstrumentationRegistry.getArguments().getString("kiri.keyDelayMs")
        ?.toLongOrNull()?.coerceIn(0L, 15_000L) ?: 0L

internal fun UiDevice.browseCatalog(delayMs: Long = 0L) {
    if (isTv) {
        repeat(16) { step ->
            if (delayMs > 0L) SystemClock.sleep(delayMs)
            check(if (step < 8) pressDPadDown() else pressDPadUp()) { "D-pad step $step failed" }
        }
    } else {
        val x = displayWidth / 2
        val y = displayHeight / 4
        swipe(x, 3 * y, x, y, 24)
        waitForIdle()
        swipe(x, y, x, 3 * y, 24)
    }
    waitForIdle()
}

internal fun UiDevice.returnFromCatalog() {
    // On a short list Up may have reached the index. Only close that extra layer when
    // it is actually present. A late catalog frame must never cause an extra Back at home.
    if (isTv && hasObject(By.pkg(TARGET).text(indexHint))) {
        pressBack()
        check(wait(Until.hasObject(By.pkg(TARGET).text(caption)), waitMs)) { "TV index did not close" }
    }
    pressBack()
    waitForIdle()
    if (isTv) {
        check(wait({ hasSelection(catalog = true) }, waitMs)) {
            "The TV did not return to the All apps tile"
        }
    } else {
        check(wait(Until.gone(By.pkg(TARGET).text(search)), waitMs)) { "Drawer did not close" }
        check(hasObject(By.pkg(TARGET))) { "Kiri was no longer in the foreground" }
    }
}
