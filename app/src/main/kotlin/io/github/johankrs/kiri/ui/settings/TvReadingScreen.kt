package io.github.johankrs.kiri.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.tv.TvReading
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import io.github.johankrs.kiri.ui.tv.focusRing

/** Draft only. Apply commits all three settings together. Back and Cancel never touch DataStore. */
@Composable
internal fun TvReadingScreen(
    initial: TvReading,
    longestName: String?,
    onBack: () -> Unit,
    onSave: (TvReading) -> Unit,
    preview: @Composable (TvReading, Modifier) -> Unit,
) {
    var encoded by rememberSaveable { mutableStateOf(initial.encode()) }
    val reading = TvReading.decode(encoded)
    val colors = KiriTheme.colors
    val controls: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier = modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsGroup {
                StepperCard(
                    label = stringResource(R.string.tv_reading_type),
                    valueText = "${reading.textPercent}%",
                    canDecrease = reading.size > TvReading.SIZES.first,
                    canIncrease = reading.size < TvReading.SIZES.last,
                    onDecrease = { encoded = reading.copy(size = reading.size - 1).encode() },
                    onIncrease = { encoded = reading.copy(size = reading.size + 1).encode() },
                    values = TvReading.SIZES.map { "${TvReading(size = it).textPercent}%" },
                    modifier = Modifier.fillMaxWidth(),
                )
                ToggleCard(
                    label = stringResource(R.string.tv_reading_contrast),
                    summary = stringResource(R.string.tv_reading_contrast_note),
                    checked = reading.contrast,
                    onCheckedChange = { encoded = reading.copy(contrast = it).encode() },
                    modifier = Modifier.fillMaxWidth(),
                )
                StepperCard(
                    label = stringResource(R.string.tv_reading_margin),
                    valueText = "${reading.margin}%",
                    canDecrease = reading.margin > TvReading.MARGINS.first,
                    canIncrease = reading.margin < TvReading.MARGINS.last,
                    onDecrease = { encoded = reading.copy(margin = reading.margin - 1).encode() },
                    onIncrease = { encoded = reading.copy(margin = reading.margin + 1).encode() },
                    values = TvReading.MARGINS.map { "$it%" },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            BasicText(
                stringResource(R.string.tv_reading_compare),
                style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            ReadingButton(stringResource(R.string.tv_reading_apply), Modifier.fillMaxWidth(), primary = true) { onSave(reading) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingButton(stringResource(R.string.tv_reading_defaults), Modifier.weight(1f)) { encoded = TvReading().encode() }
                ReadingButton(stringResource(R.string.tv_reading_cancel), Modifier.weight(1f), onClick = onBack)
            }
        }
    }

    SettingsScaffold(stringResource(R.string.tv_reading), onBack, focusFirst = true) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val name = longestName ?: stringResource(R.string.tv_reading_sample)
            if (maxWidth > 680.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                        preview(reading, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)))
                        Samples(reading, name)
                    }
                    controls(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Samples(reading, name)
                    controls(Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Samples(reading: TvReading, name: String) {
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }
            .padding(horizontal = 8.dp + (reading.margin * 4).dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        for (light in listOf(true, false)) {
            val art = if (light) Color(0xFFF7FAFA) else Color(0xFF0E202A)
            val ink = if (light && !reading.contrast) Color(0xFF12242F) else Color.White
            val shape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier.weight(1f).heightIn(min = 72.dp)
                    .drawWithContent {
                        drawContent()
                        val width = if (reading.contrast) 4.dp else 2.dp
                        focusRing(Color.White, size, 12.dp.toPx(), width.toPx(), 0.75.dp.toPx(), reading.contrast)
                    }.background(art, shape).padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    name, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = KiriType.body.copy(
                        color = ink, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium,
                        fontSize = (14f * reading.textScale).sp, lineHeight = (17f * reading.textScale).sp,
                    ),
                    modifier = Modifier.background(
                        if (reading.contrast) Color(0xE60D1519) else Color.Transparent, RoundedCornerShape(6.dp),
                    ).padding(horizontal = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun ReadingButton(text: String, modifier: Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val colors = KiriTheme.colors
    Box(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(if (primary) colors.accent else colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = KiriType.value.copy(color = if (primary) colors.onAccent else colors.onSurface))
    }
}
