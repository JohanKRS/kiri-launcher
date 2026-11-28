package io.github.johankrs.kiri.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.GlassStyle
import io.github.johankrs.kiri.core.GridSpec
import io.github.johankrs.kiri.core.look.GlassFinish
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import io.github.johankrs.kiri.ui.theme.LocalGlassColors
import io.github.johankrs.kiri.ui.theme.backdrop
import io.github.johankrs.kiri.ui.theme.kiriGlass
import io.github.johankrs.kiri.ui.theme.spec

/**
 * Glass to see a colour on before it is chosen: a pane for each of [panes] (its style and what
 * is written on it), as widgets and menus are, and under them the icons of [apps] as the home
 * screen shows them. All over the blurred wallpaper, as on the home screen.
 *
 * The panes take [finish], or else the colour of all glass; the icons take theirs as always,
 * from [LocalGlassColors] and their own colours.
 */
@Composable
internal fun GlassSamples(
    panes: List<Pair<GlassStyle, String>>,
    apps: List<AppEntry>,
    spec: GridSpec,
    repository: AppRepository,
    labelStyle: TextStyle,
    modifier: Modifier = Modifier,
    finish: GlassFinish? = null,
) {
    val paneFinish = finish ?: LocalGlassColors.current.finish
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(SamplesShape)
            .background(KiriTheme.colors.previewBackdrop)
            .backdrop()
            .padding(14.dp),
    ) {
        if (panes.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                for ((style, name) in panes) {
                    SamplePane(
                        style = style,
                        name = name,
                        finish = paneFinish,
                        tall = panes.size == 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        if (apps.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth(),
            ) {
                for (app in apps) {
                    AppCell(
                        app = app,
                        spec = spec,
                        labelStyle = labelStyle,
                        labelHeight = 0.dp,
                        repository = repository,
                        interactive = false,
                        onClick = {},
                        modifier = Modifier.width((spec.iconSizeDp + CELL_ROOM).dp),
                    )
                }
            }
        }
    }
}

/** One pane: its name, and faint lines where a widget or a menu would have its text. */
@Composable
private fun SamplePane(style: GlassStyle, name: String, finish: GlassFinish, tall: Boolean, modifier: Modifier = Modifier) {
    val ink = style.spec().content
    Box(
        modifier
            .height(if (tall) 112.dp else 88.dp)
            .kiriGlass(style, PaneShape, finish = finish),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            BasicText(
                text = name,
                style = KiriType.body.copy(color = ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Line(ink, 0.72f)
            Spacer(Modifier.height(7.dp))
            Line(ink, 0.46f)
            if (tall) {
                Spacer(Modifier.height(7.dp))
                Line(ink, 0.6f)
            }
        }
    }
}

@Composable
private fun Line(ink: Color, share: Float) {
    Box(
        Modifier
            .fillMaxWidth(share)
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(ink.copy(alpha = 0.3f)),
    )
}

private val SamplesShape = RoundedCornerShape(20.dp)
private val PaneShape = RoundedCornerShape(22.dp)

/** Room beside an icon in its cell, as on the home screen. */
private const val CELL_ROOM = 20
