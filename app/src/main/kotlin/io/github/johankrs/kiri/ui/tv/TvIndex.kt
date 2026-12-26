package io.github.johankrs.kiri.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.LocalSearch
import io.github.johankrs.kiri.core.tv.TvAllPlacement

@Immutable
internal data class TvJump(val label: String, val target: Int)

/** Each destination refers to the same sorted, visible catalog as the grid. */
@Composable
internal fun rememberTvIndex(inputs: Int, apps: List<AppEntry>): List<TvJump> {
    if (inputs + apps.size <= TvAllPlacement.COLUMNS || apps.isEmpty()) return emptyList()
    val first = stringResource(if (inputs > 0) R.string.tv_section_inputs else R.string.tv_index_first)
    val last = stringResource(R.string.tv_index_last)
    return remember(inputs, apps, first, last) {
        buildList {
            add(TvJump(first, 0))
            for ((initial, index) in LocalSearch.initials(apps.map { it.label })) add(TvJump(initial, inputs + index))
            add(TvJump(last, inputs + apps.lastIndex))
        }
    }
}

/** Replaces the heading while choosing a jump. The grid keeps its original scroll and selection. */
@Composable
internal fun TvIndex(
    jumps: List<TvJump>,
    selected: Int,
    choose: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val units = LocalTvUnits.current
    val count = minOf(jumps.size, 14)
    val first = (selected - count / 2).coerceIn(0, jumps.size - count)
    val shape = RoundedCornerShape(units.dp(11f))
    val text = TextStyle(fontFamily = TvFont, fontSize = units.sp(16f), fontWeight = FontWeight.Medium)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(units.dp(8f))) {
        Row(horizontalArrangement = Arrangement.spacedBy(units.dp(7f)), verticalAlignment = Alignment.CenterVertically) {
            for (i in first until first + count) {
                val destination = jumps[i]
                val current = i == selected
                val wide = i == 0 || i == jumps.lastIndex
                Box(
                    modifier = Modifier
                        .size(units.dp(if (wide) 104f else 43f), units.dp(38f))
                        .background(if (current) Color.White else Color.White.copy(alpha = 0.11f), shape)
                        .tvAction(destination.label, current, { choose(i) }),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        destination.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = text.copy(color = if (current) Color(0xFF132D35) else Color.White),
                    )
                }
            }
        }
        BasicText(
            stringResource(R.string.tv_index_hint),
            style = text.copy(fontSize = units.sp(13.5f), color = Color.White.copy(alpha = 0.82f)),
        )
    }
}

@Composable
internal fun TvIndexButton(open: () -> Unit, modifier: Modifier = Modifier) {
    val units = LocalTvUnits.current
    val title = stringResource(R.string.tv_index_title)
    BasicText(
        text = "↑  $title",
        maxLines = 1,
        modifier = modifier
            .background(Color.White.copy(alpha = 0.11f), RoundedCornerShape(units.dp(14f)))
            .tvAction(title, false, open)
            .padding(horizontal = units.dp(17f), vertical = units.dp(10f)),
        style = TextStyle(fontFamily = TvFont, fontWeight = FontWeight.Medium, fontSize = units.sp(15f), color = Color.White),
    )
}
