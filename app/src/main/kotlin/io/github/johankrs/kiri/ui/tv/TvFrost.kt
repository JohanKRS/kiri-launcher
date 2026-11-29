package io.github.johankrs.kiri.ui.tv

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import io.github.johankrs.kiri.ui.theme.Backdrop

/**
 * How far the wallpaper behind the glass of the TV's home screen is blurred, in units: about
 * as frosted as the glass of a phone, for a screen seen from across the room.
 */
internal const val TV_FROST_BLUR = 40f

/**
 * Makes this the screen that [frost] is laid over: its pictures of the wallpaper are as large
 * as this, from its top left corner, wherever this is on the window (a preview is smaller, and
 * somewhere inside the settings). The glass in it finds its piece of them from there.
 */
internal fun Modifier.frostOver(frost: Backdrop): Modifier = this
    .onSizeChanged { frost.screenSize = it }
    .onGloballyPositioned {
        val at = it.positionInRoot()
        val origin = Offset(-at.x, -at.y)
        if (frost.windowOrigin != origin) frost.windowOrigin = origin
    }
