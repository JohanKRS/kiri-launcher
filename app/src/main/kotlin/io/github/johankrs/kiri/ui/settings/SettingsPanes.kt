package io.github.johankrs.kiri.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.ui.Screen
import io.github.johankrs.kiri.ui.settingLinks
import io.github.johankrs.kiri.ui.theme.KiriTheme

/** Full app size for scaled previews. In multi-window mode this can differ from the display. */
@Composable
internal fun windowDpSize(): DpSize {
    val pixels = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) {
        DpSize(pixels.width.coerceAtLeast(1).toDp(), pixels.height.coerceAtLeast(1).toDp())
    }
}

private val LocalPane = compositionLocalOf<DpSize?> { null }
internal val LocalSelectedSetting = compositionLocalOf<String?> { null }

@Composable
internal fun settingsRoom(): DpSize = LocalPane.current ?: windowDpSize()

@Composable
internal fun settingsWide(): Boolean {
    val room = settingsRoom()
    return room.width > room.height && room.width >= 580.dp
}

/**
 * Both sizes share the navigation stack, scroll and detail slot. Moving the divider or rotating
 * cannot send the person back to the index. The television keeps its full-width remote layout.
 */
@Composable
internal fun SettingsPanes(
    screen: Screen,
    allowSplit: Boolean,
    modifier: Modifier = Modifier,
    index: @Composable () -> Unit,
    detail: @Composable (Screen, Boolean) -> Unit,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val split = allowSplit && canSplitSettings(DpSize(maxWidth, maxHeight), LocalDensity.current.fontScale)
        val active = if (split && screen == Screen.SETTINGS) FirstDetail else screen
        val narrowList = !split && (screen == Screen.SETTINGS || screen == Screen.SEARCH || screen == Screen.CHOOSE_APPS)
        val width = when {
            split -> 1400.dp
            narrowList -> 700.dp
            else -> maxWidth
        }
        val sidebar = (maxWidth * 0.31f).coerceIn(308.dp, 414.dp)
        Row(Modifier.widthIn(max = width).fillMaxSize()) {
            if (split) {
                val context = LocalContext.current
                val config = LocalConfiguration.current
                val titles = remember(context, config) {
                    settingLinks(false) { context.getString(it) }.associate { it.destination to it.title }
                }
                Box(Modifier.width(sidebar).fillMaxHeight()) {
                    CompositionLocalProvider(LocalSelectedSetting provides titles[active]) { index() }
                }
                Spacer(Modifier.fillMaxHeight().width(1.dp).background(KiriTheme.colors.divider))
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                CompositionLocalProvider(LocalPane provides DpSize(maxWidth, maxHeight)) {
                    detail(active, split)
                }
            }
        }
    }
}

internal val FirstDetail = Screen.DRAWER_LOOK_SETTINGS

internal fun canSplitSettings(size: DpSize, fontScale: Float): Boolean =
    size.height >= 480.dp && size.width >= 960.dp * fontScale.coerceAtLeast(1f)

/** Sidebar rows are siblings. Keep the selection explicit even when it matches the initial preview. */
internal fun List<Screen>.selectSetting(target: Screen): List<Screen> {
    val index = indexOf(Screen.SETTINGS)
    return if (index < 0) this + target else take(index + 1) + target
}

internal fun List<Screen>.backFromSetting(split: Boolean): List<Screen> = when {
    size <= 1 -> this
    split && size > 2 && last() == FirstDetail && this[lastIndex - 1] == Screen.SETTINGS -> dropLast(2)
    else -> dropLast(1)
}
