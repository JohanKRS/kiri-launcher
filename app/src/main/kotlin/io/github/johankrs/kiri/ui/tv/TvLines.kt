package io.github.johankrs.kiri.ui.tv

import io.github.johankrs.kiri.core.tv.ConsoleDrawing
import io.github.johankrs.kiri.core.tv.ConsoleSymbol
import io.github.johankrs.kiri.core.tv.TvGlyph

// The line drawings of the TV's home screen, as SVG path data. Made from the preview of the TV's
// home screen, where they were drawn and approved.

/** How one stroke of a console's drawing is drawn. */
internal enum class StrokeKind { LINE, DETAIL, DOT, ACCENT_DOT, ACCENT, ACCENT_SECOND }

internal class ConsoleStroke(val kind: StrokeKind, val path: String)

/** A drawing of a console: its own, on a 64 by 48 box; or the kind's, on a 48 by 48 box. */
internal class ConsoleLines(val strokes: List<ConsoleStroke>, val own: Boolean)

/** Front view of the disc-free model: two unbroken covers taper around the central spine. */
private val ps5DigitalLines = listOf(
    ConsoleStroke(StrokeKind.LINE,
        "M22.2 3.8Q23.9 6.1 26.7 7.5C27.6 18.1 29.6 32 29.5 40.8H23.1" +
        "C24.9 29.5 23.6 14.9 22.2 3.8Z"),
    ConsoleStroke(StrokeKind.LINE,
        "M41.8 3.8Q40.1 6.1 37.3 7.5C36.4 18.1 34.4 32 34.5 40.8H40.9" +
        "C39.1 29.5 40.4 14.9 41.8 3.8Z"),
    ConsoleStroke(StrokeKind.ACCENT, "M26.8 9.8L27.2 7.2H36.8L37.2 9.8"),
    ConsoleStroke(StrokeKind.DETAIL, "M23.1 40.5L20.4 41.1L19.8 43.3H44.2L43.6 41.1L40.9 40.5"),
)

/** The drawings made after each real console. The rest use [kindLines]. */
private val OwnConsoleLines: Map<String, List<ConsoleStroke>> = mapOf(
    "sw2" to listOf(
        ConsoleStroke(StrokeKind.LINE,
            "M8.2 11.4H55.8Q61.5 11.4 61.5 17.2V30.8Q61.5 36.6 55.8 36.6H8.2" +
            "Q2.5 36.6 2.5 30.8V17.2Q2.5 11.4 8.2 11.4Z"),
        ConsoleStroke(StrokeKind.DETAIL,
            "M15.1 14.4H48.9Q50.1 14.4 50.1 15.6V32.4Q50.1 33.6 48.9 33.6H15.1" +
            "Q13.9 33.6 13.9 32.4V15.6Q13.9 14.4 15.1 14.4Z"),
        ConsoleStroke(StrokeKind.ACCENT_SECOND, "M5.6 19.8a2.1 2.1 0 1 0 4.2 0a2.1 2.1 0 1 0 -4.2 0Z"),
        ConsoleStroke(StrokeKind.ACCENT, "M54.2 28.8a2.1 2.1 0 1 0 4.2 0a2.1 2.1 0 1 0 -4.2 0Z"),
        ConsoleStroke(StrokeKind.DOT,
            "M7.7 26h.01M5.8 27.9h.01M9.6 27.9h.01M7.7 29.8h.01" +
            "M56.3 17.3h.01M54.4 19.2h.01M58.2 19.2h.01M56.3 21.1h.01"),
    ),
    "ps5" to ps5DigitalLines,
    "ps5d" to ps5DigitalLines,
    "xsx" to listOf(
        ConsoleStroke(StrokeKind.LINE,
            "M18.2 8.3L27.6 3L46 6.4V36.7L36.6 42.2L18.2 38.6Z" +
            "M18.2 8.3L36.6 11.8L46 6.4M36.6 11.8V42.2"),
        ConsoleStroke(StrokeKind.DETAIL, "M22.2 24.1V32.9"),
        ConsoleStroke(StrokeKind.DOT, "M22.3 13.5h.01"),
        ConsoleStroke(StrokeKind.ACCENT_DOT,
            "M25.1 6.8h.01M28.7 7.5h.01M32.3 8.2h.01M35.9 8.9h.01" +
            "M28.6 5.4h.01M32.2 6.1h.01M35.8 6.8h.01M39.4 7.5h.01"),
    ),
    "xss" to listOf(
        ConsoleStroke(StrokeKind.LINE, "M10.16 29.44L62 22.01L53.84 7.78L2 15.21L10.16 29.44M10.16 29.44L10.16 40.22L62 32.79L62 22.01M10.16 40.22L2 25.99L2 15.21M55.56 15.23L55.91 16.02L56 16.42L56.03 17.23L55.84 18.03L55.45 18.82L55.18 19.2L54.86 19.57L54.08 20.27L53.12 20.92L51.99 21.5L50.05 22.23L47.86 22.75L45.51 23.04L43.09 23.1L40.7 22.93L38.42 22.52L37 22.13L35.7 21.65L34.54 21.09L33.54 20.45L33.1 20.11L32.36 19.4L31.81 18.64L31.61 18.24L31.47 17.85L31.33 17.04L31.41 16.23L31.53 15.83L31.7 15.44L32.19 14.67L32.88 13.94L34.26 12.94L35.38 12.36L37.32 11.64L39.51 11.12L41.86 10.82L44.28 10.76L45.89 10.85L48.21 11.19L50.37 11.74L52.27 12.49L53.84 13.41L54.67 14.1L55.31 14.85L55.56 15.23"),
        ConsoleStroke(StrokeKind.DETAIL, "M15.16 33.44L15.06 33.03L14.8 32.71L14.4 32.53L13.93 32.51L13.46 32.66L13.07 32.96L12.8 33.35L12.73 33.57L12.73 34L12.8 34.2L13.07 34.52L13.46 34.7L13.93 34.72L14.4 34.56L14.8 34.27L15.06 33.87L15.16 33.44M16.95 34.54L19.59 34.16"),
        ConsoleStroke(StrokeKind.DOT, "M33.34 15.97h.01M33.99 17.1h.01M34.64 18.23h.01M35.29 19.36h.01M35.94 20.49h.01M34.96 14.51h.01M35.6 15.64h.01M36.25 16.77h.01M36.9 17.91h.01M37.55 19.04h.01M38.2 20.17h.01M38.85 21.3h.01M36.57 13.06h.01M37.22 14.19h.01M37.87 15.32h.01M38.51 16.45h.01M39.16 17.58h.01M39.81 18.71h.01M40.46 19.84h.01M41.11 20.97h.01M41.76 22.11h.01M38.83 12.73h.01M39.48 13.86h.01M40.13 14.99h.01M40.78 16.13h.01M41.43 17.26h.01M42.07 18.39h.01M42.72 19.52h.01M43.37 20.65h.01M44.02 21.78h.01M41.09 12.41h.01M41.74 13.54h.01M42.39 14.67h.01M43.04 15.8h.01M43.69 16.93h.01M44.34 18.06h.01M44.98 19.19h.01M45.63 20.33h.01M46.28 21.46h.01M43.35 12.08h.01M44 13.22h.01M44.65 14.35h.01M45.3 15.48h.01M45.95 16.61h.01M46.6 17.74h.01M47.25 18.87h.01M47.9 20h.01M48.54 21.13h.01M45.62 11.76h.01M46.27 12.89h.01M46.91 14.02h.01M47.56 15.15h.01M48.21 16.28h.01M48.86 17.41h.01M49.51 18.55h.01M50.16 19.68h.01M50.81 20.81h.01M48.53 12.57h.01M49.18 13.7h.01M49.82 14.83h.01M50.47 15.96h.01M51.12 17.09h.01M51.77 18.22h.01M52.42 19.35h.01M51.44 13.37h.01M52.09 14.5h.01M52.74 15.64h.01M53.38 16.77h.01M54.03 17.9h.01M58.23 27.94h.01"),
    ),
)

internal fun consoleLines(consoleId: String, drawing: ConsoleDrawing): ConsoleLines =
    OwnConsoleLines[consoleId]?.let { ConsoleLines(it, own = true) }
        ?: ConsoleLines(listOf(ConsoleStroke(StrokeKind.LINE, kindLines(drawing))), own = false)

/** Single-weight platform marks, optically centred on a 48 by 48 grid. */
internal fun symbolLines(symbol: ConsoleSymbol): String = when (symbol) {
    ConsoleSymbol.JOY_CON ->
        "M21.1 8.7H16A7.7 7.7 0 0 0 8.3 16.4V31.6A7.7 7.7 0 0 0 16 39.3H21.1Z" +
        "M27.1 8.7H32A7.7 7.7 0 0 1 39.7 16.4V31.6A7.7 7.7 0 0 1 32 39.3H27.1Z" +
        "M12.4 17.4a2.3 2.3 0 1 0 4.6 0a2.3 2.3 0 1 0 -4.6 0Z" +
        "M31.2 29.1a2.3 2.3 0 1 0 4.6 0a2.3 2.3 0 1 0 -4.6 0Z"
    ConsoleSymbol.FACE_BUTTONS ->
        "M24 6.8L29.5 16.3H18.5Z M7.7 19.7H16.4V28.4H7.7Z" +
        "M31.2 24a4.8 4.8 0 1 0 9.6 0a4.8 4.8 0 1 0 -9.6 0Z" +
        "M19.9 32.3L28.1 40.5M28.1 32.3L19.9 40.5"
    ConsoleSymbol.XBOX ->
        "M24 7.4a16.6 16.6 0 1 0 0 33.2a16.6 16.6 0 1 0 0 -33.2Z" +
        "M13.9 12Q21.3 11.4 29.2 22.5Q34.8 30.1 36.1 35.3" +
        "M34.1 12Q26.7 11.4 18.8 22.5Q13.2 30.1 11.9 35.3"
}

/** A drawing for each kind of console, on a 48 by 48 box. */
private fun kindLines(drawing: ConsoleDrawing): String = when (drawing) {
    ConsoleDrawing.HYBRID -> "M15.5 13h17a1.5 1.5 0 0 1 1.5 1.5v19a1.5 1.5 0 0 1 -1.5 1.5h-17a1.5 1.5 0 0 1 -1.5 -1.5v-19a1.5 1.5 0 0 1 1.5 -1.5z M14 13h-3.5a5 5 0 0 0-5 5v12a5 5 0 0 0 5 5H14M34 13h3.5a5 5 0 0 1 5 5v12a5 5 0 0 1-5 5H34 M8.4 20a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0z M36.4 28a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0z"
    ConsoleDrawing.TOWER -> "M18 5h12a2 2 0 0 1 2 2v32H16V7a2 2 0 0 1 2-2z M13 43h22l-3-4H16z M24 10v6"
    ConsoleDrawing.FLAT -> "M7.5 18h33a2.5 2.5 0 0 1 2.5 2.5v7a2.5 2.5 0 0 1 -2.5 2.5h-33a2.5 2.5 0 0 1 -2.5 -2.5v-7a2.5 2.5 0 0 1 2.5 -2.5z M10 24h16M35 24h.01M38 24h.01 M8 35h32"
    ConsoleDrawing.CUBE -> "M14.5 10h19a3.5 3.5 0 0 1 3.5 3.5v19a3.5 3.5 0 0 1 -3.5 3.5h-19a3.5 3.5 0 0 1 -3.5 -3.5v-19a3.5 3.5 0 0 1 3.5 -3.5z M17.5 23a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0z M15 40h5M28 40h5"
    ConsoleDrawing.CARTRIDGE -> "M7.5 23h33a2.5 2.5 0 0 1 2.5 2.5v10a2.5 2.5 0 0 1 -2.5 2.5h-33a2.5 2.5 0 0 1 -2.5 -2.5v-10a2.5 2.5 0 0 1 2.5 -2.5z M15 23V12h18v11 M19 16.5h10M10 31h9M33 30.5h.01M37 30.5h.01"
    ConsoleDrawing.DISCBOX -> "M9 14h30a3 3 0 0 1 3 3v16a3 3 0 0 1 -3 3h-30a3 3 0 0 1 -3 -3v-16a3 3 0 0 1 3 -3z M17 25a7 7 0 1 0 14 0a7 7 0 1 0 -14 0z M22.4 25a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0z M10 31h.01M38 31h.01"
    ConsoleDrawing.HANDHELD -> "M10 15h28a7 7 0 0 1 7 7v5a7 7 0 0 1 -7 7h-28a7 7 0 0 1 -7 -7v-5a7 7 0 0 1 7 -7z M15.5 18h17a1.5 1.5 0 0 1 1.5 1.5v10a1.5 1.5 0 0 1 -1.5 1.5h-17a1.5 1.5 0 0 1 -1.5 -1.5v-10a1.5 1.5 0 0 1 1.5 -1.5z M6.5 21.5a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z M37.5 27.5a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z M38 21h3M8.5 27v3"
    ConsoleDrawing.PC -> "M6.5 9h24a2.5 2.5 0 0 1 2.5 2.5v15a2.5 2.5 0 0 1 -2.5 2.5h-24a2.5 2.5 0 0 1 -2.5 -2.5v-15a2.5 2.5 0 0 1 2.5 -2.5z M14 37h9M18.5 29v8 M38.5 9h5a1.5 1.5 0 0 1 1.5 1.5v25a1.5 1.5 0 0 1 -1.5 1.5h-5a1.5 1.5 0 0 1 -1.5 -1.5v-25a1.5 1.5 0 0 1 1.5 -1.5z M41 14h.01M41 18h.01"
    ConsoleDrawing.NOTEBOOK -> "M11 11h26a2 2 0 0 1 2 2v16a2 2 0 0 1 -2 2h-26a2 2 0 0 1 -2 -2v-16a2 2 0 0 1 2 -2z M4 36.5h40l-3-5.5H7z"
    ConsoleDrawing.MINI -> "M13 17h22a4 4 0 0 1 4 4v6a4 4 0 0 1 -4 4h-22a4 4 0 0 1 -4 -4v-6a4 4 0 0 1 4 -4z M14 24h.01M29 24h5 M12 35h24"
}

/** The drawing of an input's banner, on a 24 by 24 box. */
internal fun glyphLines(glyph: TvGlyph): String = when (glyph) {
    TvGlyph.TV -> "M5.5 7h13a2.5 2.5 0 0 1 2.5 2.5v7a2.5 2.5 0 0 1 -2.5 2.5h-13a2.5 2.5 0 0 1 -2.5 -2.5v-7a2.5 2.5 0 0 1 2.5 -2.5z M8 3l4 4 4-4"
    TvGlyph.ANTENNA -> "M10.5 8.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0 -3 0z M8.6 5.1a4.8 4.8 0 0 0 0 6.8 M15.4 5.1a4.8 4.8 0 0 1 0 6.8 M5.8 2.3a8.77 8.77 0 0 0 0 12.4 M18.2 2.3a8.77 8.77 0 0 1 0 12.4 M12 10l-3.5 11 M12 10l3.5 11 M10 16.5h4"
    // The face of the socket, wider above, with its tongue: without the legs it once had, as of a desk.
    TvGlyph.HDMI -> "M2.5 7.5h19v4.5l-3.5 4.5h-12l-3.5-4.5z M6.5 10.5h11"
    TvGlyph.CONTROLLER -> "M7 8h10a4.5 4.5 0 0 1 4.3 5.8l-1 3.2a2.2 2.2 0 0 1-3.8.7L15 16H9l-1.5 1.7a2.2 2.2 0 0 1-3.8-.7l-1-3.2A4.5 4.5 0 0 1 7 8z M8 11v3M6.5 12.5h3M15.5 11.5h.01M17.5 13.5h.01"
    TvGlyph.HANDHELD -> "M5.5 7h13a3 3 0 0 1 3 3v4a3 3 0 0 1 -3 3h-13a3 3 0 0 1 -3 -3v-4a3 3 0 0 1 3 -3z M8.5 8.5h7a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-7a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z M5 11v2M4 12h2M19 11.5h.01M19 13.5h.01"
    TvGlyph.CONSOLE -> "M10 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-4a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z M12 6.5v1.5M10.5 17h3"
    TvGlyph.COMPUTER -> "M5 4.5h14a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z M9 20h6M12 16.5V20"
    TvGlyph.NOTEBOOK -> "M6.5 5.5h11a1.5 1.5 0 0 1 1.5 1.5v6.5a1.5 1.5 0 0 1 -1.5 1.5h-11a1.5 1.5 0 0 1 -1.5 -1.5v-6.5a1.5 1.5 0 0 1 1.5 -1.5z M3 18.5h18"
    TvGlyph.DISC -> "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z M9.8 12a2.2 2.2 0 1 0 4.4 0a2.2 2.2 0 1 0 -4.4 0z M12 5.5a6.5 6.5 0 0 1 6.5 6.5"
    TvGlyph.BOX -> "M5 9h14a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z M7 12.5h.01M17 12.5h-4"
    TvGlyph.SOUND -> "M5 10h14a2.5 2.5 0 0 1 2.5 2.5v0a2.5 2.5 0 0 1 -2.5 2.5h-14a2.5 2.5 0 0 1 -2.5 -2.5v0a2.5 2.5 0 0 1 2.5 -2.5z M6 12.5h.01M9 12.5h.01M15 12.5h.01M18 12.5h.01"
    TvGlyph.CAMERA -> "M6 7h12a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3z M8.5 7l1.5-2.5h4L15.5 7 M8.5 13.5a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0z"
}

/** The small drawings of the TV's menus and screens, on a 24 by 24 box. */
internal object TvIcons {
    const val MOVE = "M12 3v18M3 12h18M12 3l-3 3M12 3l3 3M12 21l-3-3M12 21l3-3M3 12l3-3M3 12l3 3M21 12l-3-3M21 12l-3 3"
    const val EDIT = "M4 20l1-4.5L15.5 5a2.1 2.1 0 0 1 3 3L8 18.5z M13.5 7l3 3"
    const val REMOVE = "M6 6l12 12M18 6L6 18"
    const val HIDE = "M3 12s3.5-6.5 9-6.5S21 12 21 12s-3.5 6.5-9 6.5S3 12 3 12z M9.2 12a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0z M4 20L20 4"
    const val INFO = "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z M12 11v5.5M12 7.8h.01"
    const val TRASH = "M4.5 7h15M9.5 7V5.2c0-.7.5-1.2 1.2-1.2h2.6c.7 0 1.2.5 1.2 1.2V7M6.5 7l.9 12a1.6 1.6 0 0 0 1.6 1.5h6a1.6 1.6 0 0 0 1.6-1.5l.9-12"
    const val STORE = "M5 8h14l-1 12H6z M9 8V6.5a3 3 0 0 1 6 0V8"
    const val GRID = "M6 4h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z M15 4h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z M6 13h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z M15 13h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z"
    const val CHECK = "M5 12.5l4.5 4.5L19 7.5"
    const val LEFT = "M15 6l-6 6 6 6"
    const val RIGHT = "M9 6l6 6-6 6"
    const val MINUS = "M6 12h12"
    const val PLUS = "M6 12h12M12 6v12"
    const val GEAR = "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z M19.4 13.5a7.6 7.6 0 0 0 0-3l2-1.6-2-3.4-2.4 1a7.6 7.6 0 0 0-2.6-1.5L14 2.5h-4l-.4 2.5A7.6 7.6 0 0 0 7 6.5l-2.4-1-2 3.4 2 1.6a7.6 7.6 0 0 0 0 3l-2 1.6 2 3.4 2.4-1A7.6 7.6 0 0 0 9.6 19l.4 2.5h4l.4-2.5a7.6 7.6 0 0 0 2.6-1.5l2.4 1 2-3.4z"
    const val IMAGE = "M6.5 4.5h11a3 3 0 0 1 3 3v9a3 3 0 0 1 -3 3h-11a3 3 0 0 1 -3 -3v-9a3 3 0 0 1 3 -3z M7.2 10a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0 -3.6 0z M4 18l5-5 4 4 3-3 4 4"
    const val ADD_HOME = "M12 5v14M5 12h14"
    const val CLOCK = "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z M12 7v5l3.2 2"
    const val CHART = "M4 19h16 M5 15l4-4.5 3.5 3 6.5-7.5 M15 6h4v4"
    const val SIZE = "M6 6h12a2.5 2.5 0 0 1 2.5 2.5v7a2.5 2.5 0 0 1 -2.5 2.5h-12a2.5 2.5 0 0 1 -2.5 -2.5v-7a2.5 2.5 0 0 1 2.5 -2.5z M8 12h8M14 10l2 2-2 2M10 10l-2 2 2 2"
    const val SLIDERS = "M4 7h9M17 7h3M15 4.5v5M4 17h3M11 17h9M9 14.5v5"
}
