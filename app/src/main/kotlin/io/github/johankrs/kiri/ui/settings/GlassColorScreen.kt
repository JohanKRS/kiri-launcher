package io.github.johankrs.kiri.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.look.GlassColor
import io.github.johankrs.kiri.core.look.GlassTint
import io.github.johankrs.kiri.core.look.Oklch
import io.github.johankrs.kiri.isTelevision
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import io.github.johankrs.kiri.ui.theme.LocalGlassColors
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The colour of glass, for all of it or for one icon or widget: [preview] shows the glass with
 * the colour being chosen, and the controls below or beside it choose it (see
 * [GlassColorControls]). What is chosen is saved with [onChange] once the finger or the remote
 * pauses, and when the screen is left, not at every step of a drag.
 *
 * [choices] are the sources it can come from: [GlassColor.ALL_GLASS] for all glass,
 * [GlassColor.ONE] for one icon or widget, which can also look like all glass. [note], when
 * there is one, says something the person should know first, such as that an icon only shows
 * the colour on glass.
 */
@Composable
fun GlassColorScreen(
    title: String,
    color: GlassColor,
    choices: List<GlassColor.Source>,
    onChange: (GlassColor) -> Unit,
    onBack: () -> Unit,
    note: String? = null,
    preview: @Composable (GlassColor) -> Unit,
) {
    var draft by remember { mutableStateOf(color) }
    SaveWhenSettled(draft, color, onChange)
    val configuration = LocalConfiguration.current
    val wide = configuration.screenWidthDp > configuration.screenHeightDp

    SettingsScaffold(title = title, onBack = onBack, focusFirst = true) {
        if (wide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(bottom = 16.dp)
                        // A picture for sighted adjustment only: nothing in it should be announced.
                        .clearAndSetSemantics { },
                ) { preview(draft) }
                GlassColorControls(
                    color = draft,
                    onChange = { draft = it },
                    choices = choices,
                    note = note,
                    // Small enough for everything to fit on a TV without scrolling.
                    wheelMost = WheelWide,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                )
            }
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { },
            ) { preview(draft) }
            Spacer(Modifier.height(12.dp))
            GlassColorControls(
                color = draft,
                onChange = { draft = it },
                choices = choices,
                note = note,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            )
        }
    }
}

/**
 * Saves [value] with [save] once it has stayed the same for a moment, and when this leaves the
 * screen with something not yet saved. [saved] is what was there to begin with, which needs no
 * saving.
 */
@Composable
internal fun <T> SaveWhenSettled(value: T, saved: T, save: (T) -> Unit) {
    val latest by rememberUpdatedState(value)
    val keep by rememberUpdatedState(save)
    val last = remember { arrayOf<Any?>(saved) }
    LaunchedEffect(value) {
        if (value == last[0]) return@LaunchedEffect
        delay(SETTLE_MS)
        last[0] = value
        keep(value)
    }
    DisposableEffect(Unit) {
        onDispose {
            if (latest != last[0]) {
                last[0] = latest
                keep(latest)
            }
        }
    }
}

private const val SETTLE_MS = 250L

/** The names of the sources of a colour, as the steppers show them. */
@Composable
internal fun glassSourceName(source: GlassColor.Source): String = stringResource(
    when (source) {
        GlassColor.Source.GENERAL -> R.string.glass_color_general
        GlassColor.Source.NONE -> R.string.glass_color_none
        GlassColor.Source.WALLPAPER -> R.string.glass_color_wallpaper
        GlassColor.Source.PICKED -> R.string.glass_color_picked
    },
)

/**
 * What a row that leads to the colour of glass says of [color]: the name of the colour picked,
 * or where the colour comes from.
 */
@Composable
fun glassColorSummary(color: GlassColor): String {
    val names = stringArrayResource(R.array.glass_hue_names)
    val source = glassSourceName(color.source)
    return if (color.source == GlassColor.Source.PICKED) names.getOrElse(color.tint.hueIndex) { source } else source
}

/**
 * Where the colour comes from, a free wheel to pick it, and the light and clarity of the glass.
 *
 * The wheel is always there, so nothing moves as the source changes. With no colour of its own
 * (none yet, or one that looks like all glass) it is quieter, and touching it picks a colour.
 * With the wallpaper's colour, the wheel keeps the wallpaper's hue and only takes how much of
 * it. Light and clarity of an icon or widget that looks like all glass show those of all glass,
 * and changing one gives it a colour of its own, starting from there.
 *
 * [showClarity] false leaves clarity out, for glass that has a finer setting of its own for it,
 * such as the opacity of the market widget. All glass and the wallpaper's colour come from
 * [LocalGlassColors].
 */
@Composable
fun GlassColorControls(
    color: GlassColor,
    onChange: (GlassColor) -> Unit,
    choices: List<GlassColor.Source>,
    modifier: Modifier = Modifier,
    showClarity: Boolean = true,
    note: String? = null,
    wheelMost: Dp = WheelMost,
) {
    val glassColors = LocalGlassColors.current
    val wallpaperHue = glassColors.wallpaperHue
    // What the controls start from: this colour, or all glass for one that looks like it.
    val base = if (color.source == GlassColor.Source.GENERAL) glassColors.all else color
    val fromWallpaper = base.source == GlassColor.Source.WALLPAPER
    val hasHue = base.source == GlassColor.Source.PICKED || (fromWallpaper && wallpaperHue != null)
    val shownTint = if (fromWallpaper && wallpaperHue != null) base.tint.copy(hue = wallpaperHue) else base.tint
    val own = color.source != GlassColor.Source.GENERAL
    val context = LocalContext.current
    val tv = remember(context) { context.isTelevision() }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        if (note != null) {
            BasicText(
                text = note,
                style = KiriType.caption.copy(color = KiriTheme.colors.onSurfaceMuted),
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        val sources = choices.map { glassSourceName(it) }
        val at = choices.indexOf(color.source).coerceAtLeast(0)
        // Leaving "like all glass", the colour of its own starts from that of all glass.
        val step: (Int) -> Unit = { by -> color.withSourceStepped(by, choices)?.let { onChange(base.copy(source = it.source)) } }
        StepperCard(
            label = stringResource(R.string.glass_color_source),
            valueText = sources[at],
            canDecrease = at > 0,
            canIncrease = at < choices.lastIndex,
            onDecrease = { step(-1) },
            onIncrease = { step(1) },
            values = sources,
            named = true,
            modifier = Modifier.fillMaxWidth(),
        )

        var held by remember { mutableStateOf(false) }
        ColorWheel(
            tint = shownTint,
            pointShown = hasHue,
            quiet = !own || !hasHue,
            hueLocked = own && fromWallpaper && wallpaperHue != null,
            onHeld = { held = it },
            onTint = { next ->
                onChange(
                    if (own && fromWallpaper && wallpaperHue != null) {
                        // The hue stays the wallpaper's: only how much of it is taken.
                        base.copy(tint = base.tint.copy(strength = next.strength))
                    } else {
                        base.copy(source = GlassColor.Source.PICKED, tint = next.copy(light = base.tint.light))
                    },
                )
            },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = 4.dp)
                .widthIn(max = wheelMost)
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        BasicText(
            text = stringResource(
                when {
                    held -> R.string.glass_color_wheel_held
                    own && fromWallpaper && wallpaperHue == null -> R.string.glass_color_wallpaper_grey
                    own && fromWallpaper -> R.string.glass_color_wallpaper_hint
                    tv -> R.string.glass_color_wheel_hint_tv
                    else -> R.string.glass_color_wheel_hint
                },
            ),
            style = KiriType.caption.copy(color = KiriTheme.colors.onSurfaceMuted),
            minLines = 2,
            modifier = Modifier.padding(horizontal = 6.dp),
        )

        SettingsGroup(Modifier.fillMaxWidth()) {
            val lighter = base.tint.withLightStepped(1)
            val darker = base.tint.withLightStepped(-1)
            StepperCard(
                label = stringResource(R.string.glass_color_light),
                valueText = "${base.tint.light}",
                canDecrease = hasHue && darker != null,
                canIncrease = hasHue && lighter != null,
                onDecrease = { darker?.let { onChange(base.copy(tint = it)) } },
                onIncrease = { lighter?.let { onChange(base.copy(tint = it)) } },
            )
            if (showClarity) {
                // More is clearer: the pane lets more of what is behind it through.
                val clearer = base.withClarityStepped(1)
                val denser = base.withClarityStepped(-1)
                StepperCard(
                    label = stringResource(R.string.glass_color_clarity),
                    valueText = "${base.clarity}",
                    canDecrease = denser != null,
                    canIncrease = clearer != null,
                    onDecrease = { denser?.let(onChange) },
                    onIncrease = { clearer?.let(onChange) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** The wheel is no wider than this, however much room there is. */
private val WheelMost = 260.dp

/** Nor this, beside the preview on a wide screen, where the height is short. */
private val WheelWide = 210.dp

/**
 * A free wheel of colours: around it the hue, out from the middle how much of it, as
 * [GlassTint.at] reads a point. A finger puts the point anywhere on it and drags it about. On a
 * remote, left and right turn the colour round the wheel, as they change the value of any row
 * of settings, and up and down go on to the next row. OK takes hold of the point, and then the
 * four arrows move it anywhere, until OK or Back lets it go; [onHeld] says when it is held.
 *
 * Without [pointShown] there is no point on it; [quiet] draws it fainter, for a colour not
 * chosen here. [hueLocked] keeps the hue of [tint] and only lets the point move in and out.
 */
@Composable
fun ColorWheel(
    tint: GlassTint,
    pointShown: Boolean,
    onTint: (GlassTint) -> Unit,
    modifier: Modifier = Modifier,
    quiet: Boolean = false,
    hueLocked: Boolean = false,
    onHeld: (Boolean) -> Unit = {},
) {
    val colors = KiriTheme.colors
    var side by remember { mutableIntStateOf(0) }
    // Until the picture for this size is made, the one before is stretched to it.
    val disc by produceState(WheelDisc.cached(side), side) {
        if (side > 0) value = WheelDisc.cached(side) ?: withContext(Dispatchers.Default) { WheelDisc.of(side) }
    }
    var focused by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    val hold: (Boolean) -> Unit = { next ->
        if (held != next) {
            held = next
            onHeld(next)
        }
    }
    BackHandler(enabled = held) { hold(false) }

    val latestTint by rememberUpdatedState(tint)
    val pick by rememberUpdatedState(onTint)
    val locked by rememberUpdatedState(hueLocked)
    // The point at [x], [y] of the wheel, with the hue kept where it is locked.
    val moveTo: (Float, Float) -> Unit = { x, y ->
        val now = latestTint
        val next = if (locked) now.copy(strength = hypot(x, y).coerceAtMost(1f)) else now.at(x, y)
        if (next != now) pick(next)
    }
    val nudge: (Int, Int) -> Unit = { across, down ->
        val now = latestTint
        val next = if (locked) {
            // Right and up give more of the colour, left and down less.
            now.copy(strength = (now.strength + (across - down) * GlassTint.NUDGE).coerceIn(0f, 1f))
        } else {
            now.nudged(across, down)
        }
        if (next != now) pick(next)
    }

    // One step of left or right: round the wheel, or in and out where the hue is locked.
    val turn: (Int) -> Unit = { by ->
        val now = latestTint
        val next = if (locked) {
            now.copy(strength = (now.strength + by * GlassTint.NUDGE).coerceIn(0f, 1f))
        } else {
            now.copy(hue = ((now.hue + by * HUE_TURN) % 360f + 360f) % 360f)
        }
        if (next != now) pick(next)
    }

    val hueNames = stringArrayResource(R.array.glass_hue_names)
    val description = stringResource(R.string.glass_color_wheel)
    val state = if (pointShown) {
        stringResource(
            R.string.glass_color_wheel_state,
            hueNames.getOrElse(tint.hueIndex) { "" },
            (tint.strength * 100).roundToInt(),
        )
    } else {
        stringResource(R.string.glass_color_none)
    }

    Canvas(
        modifier
            .onSizeChanged { side = minOf(it.width, it.height) }
            .semantics {
                contentDescription = description
                stateDescription = state
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val radius = discRadius(size.width.toFloat(), size.height.toFloat(), KnobRadius.toPx())
                    val center = Offset(size.width / 2f, size.height / 2f)
                    fun unit(at: Offset) = (at - center) / radius
                    val start = unit(down.position)
                    // Only on the wheel, or just off its edge: the corners scroll the screen.
                    if (hypot(start.x, start.y) > TOUCH_REACH) return@awaitEachGesture
                    down.consume()
                    moveTo(start.x, start.y)
                    drag(down.id) { change ->
                        change.consume()
                        val at = unit(change.position)
                        moveTo(at.x, at.y)
                    }
                }
            }
            .onKeyEvent { event ->
                when (event.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (event.type == KeyEventType.KeyUp) hold(!held)
                        true
                    }

                    // As on every row of settings, left and right change the value: here they
                    // turn the colour round the wheel. Up and down go to the next row.
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (event.type == KeyEventType.KeyDown) {
                            val by = if (event.key == Key.DirectionRight) 1 else -1
                            if (held) nudge(by, 0) else turn(by)
                        }
                        true
                    }

                    Key.DirectionUp, Key.DirectionDown -> {
                        if (!held) {
                            false
                        } else {
                            if (event.type == KeyEventType.KeyDown) nudge(0, if (event.key == Key.DirectionDown) 1 else -1)
                            true
                        }
                    }

                    else -> false
                }
            }
            .onFocusChanged { state ->
                focused = state.isFocused
                if (!state.isFocused) hold(false)
            }
            .focusable(),
    ) {
        val knob = KnobRadius.toPx()
        val radius = discRadius(size.width, size.height, knob)
        val center = Offset(size.width / 2f, size.height / 2f)
        disc?.let { image ->
            val diameter = (radius * 2).roundToInt()
            drawImage(
                image = image,
                dstOffset = IntOffset((center.x - radius).roundToInt(), (center.y - radius).roundToInt()),
                dstSize = IntSize(diameter, diameter),
                alpha = if (quiet) QUIET_ALPHA else 1f,
            )
        }
        if (focused) {
            drawCircle(colors.accent, radius + knob * 0.55f, center, style = Stroke(width = 2.dp.toPx()))
        }
        if (pointShown) {
            val (x, y) = tint.point
            val at = center + Offset(x, y) * radius
            drawCircle(Color.Black.copy(alpha = 0.28f), knob + 1.5.dp.toPx(), at)
            drawCircle(Color.White, knob, at)
            drawCircle(Color(WheelDisc.colorAt(tint.hue, tint.strength)), knob - 3.dp.toPx(), at)
            if (held) drawCircle(colors.accent, knob + 4.dp.toPx(), at, style = Stroke(width = 2.5.dp.toPx()))
        }
    }
}

/** How far one press of left or right turns the colour round the wheel, in degrees. */
private const val HUE_TURN = 360f / 32

/** The radius of the knob that marks the point on the wheel. */
private val KnobRadius = 13.dp

/** How far off the edge of the wheel a touch still takes hold of the point, as a share of its radius. */
private const val TOUCH_REACH = 1.18f

/** How faint the wheel is with no colour of its own chosen. */
private const val QUIET_ALPHA = 0.6f

/** The wheel leaves room around itself for the knob at its edge and the ring of the focus. */
private fun discRadius(width: Float, height: Float, knob: Float): Float =
    (minOf(width, height) / 2f - knob * 1.6f).coerceAtLeast(1f)

/**
 * The picture of the wheel: every hue round it at one light, from grey in the middle to the
 * most colour the screen shows at its edge, as glass takes it (see [GlassTint]). Made once for
 * a size, away from the main thread.
 */
private object WheelDisc {
    /** The light of the wheel: bright enough for every hue to show what it is. */
    private const val LIGHTNESS = 0.74f
    private const val HUE_STEPS = 720

    @Volatile
    private var last: Pair<Int, ImageBitmap>? = null

    /** The most chroma of every half degree, worked out once. */
    private val most: FloatArray by lazy {
        FloatArray(HUE_STEPS) { step -> Oklch.maxChroma(LIGHTNESS, step * 360f / HUE_STEPS) }
    }

    fun cached(side: Int): ImageBitmap? = last?.takeIf { it.first == side }?.second

    /** The colour of the wheel at [hue] and [strength], as ARGB. */
    fun colorAt(hue: Float, strength: Float): Int {
        val step = Math.floorMod((hue * HUE_STEPS / 360f).roundToInt(), HUE_STEPS)
        return Oklch.toArgb(LIGHTNESS, most[step] * strength.coerceIn(0f, 1f), hue)
    }

    fun of(side: Int): ImageBitmap {
        cached(side)?.let { return it }
        // Drawn at most this large and stretched beyond: a smooth wheel loses nothing by it.
        val size = side.coerceIn(1, MOST_SIDE)
        val pixels = IntArray(size * size)
        val half = size / 2f
        for (row in 0 until size) {
            val y = (row + 0.5f - half) / half
            for (column in 0 until size) {
                val x = (column + 0.5f - half) / half
                val reach = hypot(x, y)
                // A soft edge one pixel wide, so the wheel is round at any size.
                val edge = ((1f - reach) * half + 0.5f).coerceIn(0f, 1f)
                if (edge <= 0f) continue
                val hue = ((Math.toDegrees(atan2(x.toDouble(), -y.toDouble())) + 360.0) % 360.0).toFloat()
                val colour = colorAt(hue, reach.coerceAtMost(1f))
                val alpha = (edge * 255).roundToInt()
                pixels[row * size + column] = (alpha shl 24) or (colour and 0xFFFFFF)
            }
        }
        val bitmap = android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888)
        return bitmap.asImageBitmap().also { last = side to it }
    }

    private const val MOST_SIDE = 640
}
