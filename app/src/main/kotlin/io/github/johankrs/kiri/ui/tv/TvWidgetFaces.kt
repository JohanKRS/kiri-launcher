package io.github.johankrs.kiri.ui.tv

import io.github.johankrs.kiri.core.GlassStyle
import io.github.johankrs.kiri.core.look.GlassFinish
import io.github.johankrs.kiri.ui.theme.LocalBackdrop
import io.github.johankrs.kiri.ui.theme.backdrop
import io.github.johankrs.kiri.ui.theme.spec
import io.github.johankrs.kiri.ui.theme.LocalGlassColors
import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.zIndex
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.tv.TvArrange
import io.github.johankrs.kiri.core.tv.TvBox
import io.github.johankrs.kiri.core.tv.TvLook
import io.github.johankrs.kiri.core.tv.TvWidget
import io.github.johankrs.kiri.core.tv.TvWidgetKind
import io.github.johankrs.kiri.widgets.market.MarketRow
import io.github.johankrs.kiri.widgets.market.Trend
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * The widgets over the TV's home screen, each in its [boxes] place (units). [focused] and
 * [moving] are the keys of the widget with the focus and of the one being moved, if any.
 * [marketRows] gives the lines of stocks and currencies, kept up to date while they are shown.
 * [shadow] is how dark their shadow is, as a share of the usual one (see `TvLook.shadowAmount`).
 */
@Composable
internal fun TvWidgetsBand(
    widgets: List<TvWidget>,
    boxes: List<TvBox>,
    focused: String?,
    moving: String?,
    marketRows: @Composable () -> List<MarketRow>?,
    shadow: Float = 1f,
    onWidget: ((TvWidget) -> Unit)? = null,
) {
    widgets.forEachIndexed { index, widget ->
        val box = boxes.getOrNull(index) ?: return@forEachIndexed
        androidx.compose.runtime.key(widget.kind) {
            WidgetSlot(widget, box, focused == widget.key, moving == widget.key, marketRows, shadow, onWidget)
        }
    }
}

/**
 * The stocks widget as the TV's home screen shows it, at its middle size and as large as fits
 * in the space given: for its settings, where the widget of a phone would say nothing true.
 */
@Composable
fun TvMarketPreview(rows: List<MarketRow>?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val widget = TvWidget(TvWidgetKind.MARKET, 1)
        // Room around it for its shadow; never larger than on a TV twice as wide as usual.
        val unit = minOf(maxWidth / (widget.width + 40f), maxHeight / (TvArrange.WIDGET_HEIGHT + 40f), 2.dp)
        val density = LocalDensity.current
        val units = remember(unit, density) { TvUnits(unit, density) }
        // Over the settings, not over a wallpaper: its glass is only tinted.
        CompositionLocalProvider(LocalTvUnits provides units, LocalBackdrop provides null) {
            Box(Modifier.size(units.dp(widget.width), units.dp(TvArrange.WIDGET_HEIGHT))) {
                WidgetSlot(
                    widget = widget,
                    box = TvBox(0f, 0f, widget.width, TvArrange.WIDGET_HEIGHT),
                    focused = false,
                    moving = false,
                    marketRows = { rows },
                    shadow = 1f,
                )
            }
        }
    }
}

@Composable
private fun WidgetSlot(
    widget: TvWidget,
    box: TvBox,
    focused: Boolean,
    moving: Boolean,
    marketRows: @Composable () -> List<MarketRow>?,
    shadow: Float,
    onWidget: ((TvWidget) -> Unit)? = null,
) {
    val units = LocalTvUnits.current
    val open = onWidget?.let { use -> { use(widget) } }
    val glide = spring<Float>(dampingRatio = 0.82f, stiffness = 240f)
    val x = animateFloatAsState(box.left, glide, label = "widgetX")
    val width by animateFloatAsState(box.width, spring(dampingRatio = 0.9f, stiffness = 260f), label = "widgetWidth")
    val lift = animateFloatAsState(
        if (moving) 1.06f else if (focused) 1.04f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "widgetLift",
    )
    val ring by animateFloatAsState(if (focused || moving) 1f else 0f, tween(220), label = "widgetRing")
    val ringColor = if (moving) Color(0xFF7FE0D2) else Color.White
    val ringWidth = LocalFocusRing.current.let { if (moving && it == 0f) TvLook().ringWidth else it }
    val corner = 22f
    val shape = RoundedCornerShape(units.dp(corner))
    val finish = LocalGlassColors.current.finish
    val pane = remember(finish) { widgetGlass(finish) }
    Box(
        Modifier
            .offset { IntOffset(units.px(x.value).roundToInt(), units.px(box.top).roundToInt()) }
            .size(units.dp(width), units.dp(box.height))
            .zIndex(if (focused || moving) 3f else 1f)
            .tvAction(widgetName(widget.kind) + ", " + stringResource(R.string.tv_kind_widget), focused, open, open, includeChildren = true)
            .graphicsLayer {
                scaleX = lift.value
                scaleY = lift.value
                translationY = if (moving) -units.px(4f) else 0f
            }
            // The wallpaper behind it, blurred, where there is one to show (see TvBackdrop):
            // apart from the kept glass, so that only this is drawn again when it changes.
            .backdrop(shape)
            .drawWithCache {
                // A soft shadow, and a wider one with the focus. Under the glass it darkens it a
                // little, which keeps the writing on it clear over a pale wallpaper.
                val near = if (shadow > 0f) SoftShadow(units.px(WIDGET_SHADOW_BLUR)) else null
                val far = if (shadow > 0f) SoftShadow(units.px(WIDGET_LIFT_BLUR)) else null
                onDrawBehind {
                    if (near == null || far == null) return@onDrawBehind
                    val r = units.px(corner)
                    near.draw(this, WIDGET_SHADOW * shadow, units.px(WIDGET_SHADOW_DROP), r)
                    if (ring > 0f) far.draw(this, WIDGET_LIFT_SHADOW * shadow * ring, units.px(WIDGET_LIFT_DROP), r)
                }
            }
            .graphicsLayer {
                this.shape = shape
                clip = true
                // Kept and only laid down at each frame, as a banner (see `kept`), unless lifted.
                compositingStrategy = if (focused || moving) CompositingStrategy.Auto else CompositingStrategy.Offscreen
            }
            .background(pane)
            .drawBehind {
                val r = units.px(corner)
                val line = units.px(1f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.42f),
                        0.25f to Color.White.copy(alpha = 0.22f),
                        1f to Color.White.copy(alpha = 0.16f),
                    ),
                    topLeft = Offset(line / 2f, line / 2f),
                    size = Size(size.width - line, size.height - line),
                    cornerRadius = CornerRadius(r),
                    style = Stroke(line),
                )
            }
            .padding(horizontal = units.dp(20f), vertical = units.dp(16f)),
    ) {
        when (widget.kind) {
            TvWidgetKind.CLOCK -> ClockFace(width)
            TvWidgetKind.MARKET -> MarketFace(marketRows())
        }
    }
    // The ring goes round the outside, over the glass's own edge.
    if (ring > 0f && ringWidth > 0f) {
        Box(
            Modifier
                .offset { IntOffset(units.px(x.value).roundToInt(), units.px(box.top).roundToInt()) }
                .size(units.dp(width), units.dp(box.height))
                .zIndex(if (focused || moving) 3.1f else 1.1f)
                .graphicsLayer {
                    scaleX = lift.value
                    scaleY = lift.value
                    translationY = if (moving) -units.px(4f) else 0f
                }
                .drawBehind {
                    // A little into the glass's edge, so nothing shows between the two (see RING_INTO).
                    focusRing(ringColor.copy(alpha = ringColor.alpha * ring), size, units.px(corner), units.px(ringWidth), units.px(RING_INTO), units.reading.contrast)
                },
        )
    }
    if (moving) {
        BasicText(
            text = "◀  ▶",
            style = TextStyle(
                fontFamily = TvFont,
                fontSize = units.sp(12f),
                letterSpacing = units.sp(3f),
                color = Color(0xFFB8F2E8),
                textAlign = TextAlign.Center,
            ),
            modifier = Modifier
                .offset { IntOffset(units.px(x.value).roundToInt(), units.px(box.bottom + 10f).roundToInt()) }
                .width(units.dp(width))
                .zIndex(3.2f),
        )
    }
}

/** Glass over the wallpaper, dark enough for white text on any picture. */
/** The shadow of a widget (units), as that of a banner: see `BANNER_SHADOW` in TvHome. */
private const val WIDGET_SHADOW_BLUR = 4f
private const val WIDGET_SHADOW_DROP = 4f
private const val WIDGET_SHADOW = 0.2f
private const val WIDGET_LIFT_BLUR = 8f
private const val WIDGET_LIFT_DROP = 8f
private const val WIDGET_LIFT_SHADOW = 0.12f

/**
 * The glass of the TV's widgets: smoky, a little darker at the bottom, in the colour and clarity
 * chosen for all glass. A brush made once for each, so the widgets draw no more than before.
 */
private fun widgetGlass(finish: GlassFinish): Brush = Brush.verticalGradient(
    listOf(
        GlassStyle.FUME.spec(finish.opacityOf(WIDGET_GLASS_TOP), finish.tint).fill,
        GlassStyle.FUME.spec(finish.opacityOf(WIDGET_GLASS_BOTTOM), finish.tint).fill,
    ),
)

private const val WIDGET_GLASS_TOP = 40
private const val WIDGET_GLASS_BOTTOM = 48

/** The time, large, and the day under it. The wider the widget, the larger the time. */
@Composable
private fun ClockFace(width: Float) {
    val units = LocalTvUnits.current
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val dayFormat = remember(locale) { SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale) }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            now = Date()
        }
    }
    val time = remember(now, context) { DateFormat.getTimeFormat(context).format(now) }
    val day = remember(now, dayFormat) { dayFormat.format(now) }
    val big = (50f + (width - 210f) / 120f * 12f).coerceIn(50f, 62f)
    Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize().semantics { stateDescription = "$time, $day" }) {
        BasicText(
            text = time,
            maxLines = 1,
            style = TextStyle(
                fontFamily = TvFont,
                fontWeight = FontWeight(300),
                fontSize = units.sp(big),
                lineHeight = units.sp(big),
                letterSpacing = (-0.02f).em,
                color = Color.White,
                fontFeatureSettings = "tnum",
            ),
        )
        Spacer(Modifier.height(units.dp(8f)))
        BasicText(
            text = day,
            maxLines = 2,
            style = TextStyle(
                fontFamily = TvFont,
                fontSize = units.sp(14f),
                lineHeight = units.sp(18f),
                color = Color.White.copy(alpha = 0.78f),
                // Two even lines rather than a long one and a word left alone.
                lineBreak = LineBreak.Heading,
            ),
        )
    }
}

/**
 * Stocks and currencies: the name of the widget, then as many lines as fit, each with what it
 * is, its price and how it changed today.
 */
@Composable
private fun MarketFace(rows: List<MarketRow>?) {
    val units = LocalTvUnits.current
    val title = TextStyle(
        fontFamily = TvFont,
        fontWeight = FontWeight(500),
        fontSize = units.sp(12f),
        letterSpacing = units.sp(1f),
        color = Color.White.copy(alpha = 0.6f),
    )
    val line = TextStyle(fontFamily = TvFont, fontSize = units.sp(15f), lineHeight = units.sp(19f), color = Color.White, fontFeatureSettings = "tnum")
    val shown = rows.orEmpty().take(MARKET_LINES)
    val labels = shortLabels(shown, LocalConfiguration.current.locales[0])
    // A common failure needs one legible note, not a truncated copy on every line.
    val commonNote = shown.firstOrNull()?.changeText?.takeIf { note ->
        note.isNotBlank() && shown.size > 1 && shown.all { it.trend == Trend.UNKNOWN && it.changeText == note }
    }
    val noteStyle = line.copy(fontSize = units.sp(13f), color = Color.White.copy(alpha = 0.86f))
    val spoken = shown.joinToString(". ") { row ->
        listOfNotNull(row.symbol, row.priceNumber, row.staleNote ?: row.changeText.takeIf { commonNote == null }).joinToString(" ")
    } + commonNote?.let { ". $it" }.orEmpty()
    Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize().semantics { stateDescription = spoken }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(stringResource(R.string.market_title).uppercase(), maxLines = 1, style = title)
            if (commonNote != null) {
                Spacer(Modifier.weight(1f))
                BasicText(commonNote, maxLines = 1, style = noteStyle, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(units.dp(8f)))
        if (rows == null) return@Column
        shown.forEachIndexed { index, row ->
            if (index > 0) Spacer(Modifier.height(units.dp(5f)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    if (row.staleTime == null) labels[index] else labels[index] + "*",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = line.copy(color = Color.White.copy(alpha = 0.8f)),
                    modifier = Modifier.weight(1f),
                )
                val note = row.trend == Trend.UNKNOWN && row.changeText.isNotBlank()
                if (commonNote != null) {
                    BasicText(row.priceNumber, maxLines = 1, style = line)
                    return@Row
                }
                if (note) {
                    Box(Modifier.weight(1.9f), contentAlignment = Alignment.CenterEnd) {
                        BasicText(row.changeText, maxLines = 1, style = noteStyle, overflow = TextOverflow.Ellipsis)
                    }
                    return@Row
                }
                BasicText(row.priceNumber, maxLines = 1, style = line)
                Box(Modifier.width(units.dp(62f)), contentAlignment = Alignment.CenterEnd) {
                    BasicText(
                        row.staleTime ?: row.changeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = line.copy(
                            fontSize = units.sp(13f),
                            color = when (if (row.staleTime == null) row.trend else Trend.UNKNOWN) {
                                Trend.UP -> Color(0xFF8FE3B0)
                                Trend.DOWN -> Color(0xFFFFB3A6)
                                else -> Color.White.copy(alpha = 0.7f)
                            },
                        ),
                    )
                }
            }
        }
    }
}

/** How many lines of stocks and currencies fit in a widget as high as the TV's are. */
private const val MARKET_LINES = 3

/** Languages that name a currency with the noun last ("US Dollar", "Britisches Pfund"). */
private val NAME_LAST = setOf("en", "de", "nl", "sv", "da", "nb", "no")

/**
 * What each line is called where room is short: a currency by the word of its name that says what
 * it is ("Dólar" of "Dólar americano", "Dollar" of "US Dollar"), a stock by its symbol. When two
 * currencies would read the same, both keep their code.
 */
private fun shortLabels(rows: List<MarketRow>, locale: Locale): List<String> {
    val last = locale.language in NAME_LAST
    val short = rows.map { row ->
        val word = if (last) row.name.substringAfterLast(' ') else row.name.substringBefore(' ')
        if (row.currency != null) word.ifBlank { row.symbol } else row.symbol
    }
    return short.mapIndexed { i, label ->
        if (rows[i].currency != null && short.count { it == label } > 1) rows[i].symbol else label
    }
}

/** The name of a widget, in the person's language. */
@Composable
internal fun widgetName(kind: TvWidgetKind): String = stringResource(
    when (kind) {
        TvWidgetKind.CLOCK -> R.string.tv_widget_clock
        TvWidgetKind.MARKET -> R.string.market_title
    },
)

/** The name of a widget's size: small, medium or large. */
@Composable
internal fun widgetSizeName(level: Int): String = stringResource(
    when (level) {
        0 -> R.string.tv_widget_size_small
        1 -> R.string.tv_widget_size_medium
        else -> R.string.tv_widget_size_large
    },
)

/** A small drawing of a widget, for the head of its menu. */
@Composable
internal fun WidgetBadge(kind: TvWidgetKind, width: androidx.compose.ui.unit.Dp) {
    val units = LocalTvUnits.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width, width * (9f / 16f))
            .graphicsLayer {
                shape = RoundedCornerShape(units.dp(7f))
                clip = true
            }
            .background(Brush.linearGradient(listOf(Color(0xFF2B5566), Color(0xFF1C3540)))),
    ) {
        TvLineIcon(
            when (kind) {
                TvWidgetKind.CLOCK -> TvIcons.CLOCK
                TvWidgetKind.MARKET -> TvIcons.CHART
            },
            Color.White,
            Modifier.size(units.dp(20f)),
        )
    }
}
