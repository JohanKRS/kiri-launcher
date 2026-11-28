package io.github.johankrs.kiri.core.look

import io.github.johankrs.kiri.core.GlassStyle
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GlassTintTest {
    private fun rgb(red: Int, green: Int, blue: Int): Int = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue

    @Test
    fun oklchGoesThereAndBack() {
        for (colour in listOf(rgb(14, 32, 39), rgb(240, 246, 245), rgb(200, 60, 90), rgb(30, 140, 220), rgb(128, 128, 128))) {
            val lch = Oklch.fromArgb(colour)
            val back = Oklch.toArgb(lch.lightness, lch.chroma, lch.hue)
            for (shift in listOf(16, 8, 0)) {
                assertTrue(abs((colour shr shift and 0xFF) - (back shr shift and 0xFF)) <= 1, "channel $shift of ${colour.toString(16)}")
            }
        }
    }

    @Test
    fun whiteAndBlackAreWhereTheyShouldBe() {
        assertEquals(1f, Oklch.fromArgb(rgb(255, 255, 255)).lightness, 0.001f)
        assertEquals(0f, Oklch.fromArgb(rgb(0, 0, 0)).lightness, 0.001f)
        assertTrue(Oklch.fromArgb(rgb(128, 128, 128)).chroma < 0.001f)
    }

    @Test
    fun tooMuchColourIsLoweredWithoutChangingTheHue() {
        // A dark amber cannot be very colourful on a screen: it comes out a quieter amber.
        val amber = GlassTint.HUES[4]
        val colour = Oklch.toArgb(0.2f, 0.4f, amber)
        val seen = Oklch.fromArgb(colour)
        assertEquals(0.2f, seen.lightness, 0.01f)
        assertTrue(WallpaperHue.distance(amber, seen.hue) < 4f, "hue ${seen.hue}")
    }

    @Test
    fun theMiddleLightIsTheLightOfTheGlass() {
        for (style in GlassStyle.entries) {
            val base = Oklch.fromArgb(style.fill).lightness
            for (index in GlassTint.HUES.indices) {
                val fill = GlassTint(hue = GlassTint.HUES[index], light = GlassTint.DEFAULT_LIGHT).fillOf(style)
                assertEquals(base, Oklch.fromArgb(fill).lightness, 0.01f, "$style, colour $index")
            }
        }
    }

    @Test
    fun lightStaysWhereTheTextStillReads() {
        for (style in GlassStyle.entries) {
            val darkest = Oklch.fromArgb(GlassTint(light = GlassTint.LIGHT.first).fillOf(style)).lightness
            val lightest = Oklch.fromArgb(GlassTint(light = GlassTint.LIGHT.last).fillOf(style)).lightness
            assertEquals(style.darkest, darkest, 0.01f, "$style")
            assertEquals(style.lightest, lightest, 0.01f, "$style")
        }
        // More light, lighter glass, step by step.
        val levels = GlassTint.LIGHT.map { Oklch.fromArgb(GlassTint(light = it).fillOf(GlassStyle.FUME)).lightness }
        assertTrue(levels.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun moreStrengthIsMoreColour() {
        val chromas = listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map { Oklch.fromArgb(GlassTint(light = 7, strength = it).fillOf(GlassStyle.FUME)).chroma }
        assertTrue(chromas.zipWithNext().all { (a, b) -> b > a }, "$chromas")
        assertTrue(chromas.first() < 0.005f)
    }

    @Test
    fun theWheelPutsHueRoundItAndStrengthOutwards() {
        // The top of the wheel is hue 0, the right 90, the bottom 180.
        assertEquals(0f, GlassTint().at(0f, -1f).hue, 0.01f)
        assertEquals(90f, GlassTint().at(1f, 0f).hue, 0.01f)
        assertEquals(180f, GlassTint().at(0f, 0.5f).hue, 0.01f)
        assertEquals(0.5f, GlassTint().at(0f, 0.5f).strength, 0.001f)
        // Outside the wheel, the point stays on its edge.
        assertEquals(1f, GlassTint().at(3f, 4f).strength)
        // The middle keeps the hue it had.
        assertEquals(200f, GlassTint(hue = 200f).at(0f, 0f).hue)
        val tint = GlassTint(hue = 247.5f, strength = 0.6f)
        val (x, y) = tint.point
        val back = tint.at(x, y)
        assertEquals(tint.hue, back.hue, 0.01f)
        assertEquals(tint.strength, back.strength, 0.001f)
    }

    @Test
    fun theArrowsMoveThePointAcrossTheWheel() {
        val middle = GlassTint(hue = 0f, strength = 0f)
        val right = middle.nudged(across = 1, down = 0)
        assertEquals(90f, right.hue, 0.01f)
        assertEquals(GlassTint.NUDGE, right.strength, 0.001f)
        var edge = middle
        repeat(40) { edge = edge.nudged(across = 0, down = -1) }
        assertEquals(1f, edge.strength)
        assertEquals(0f, edge.hue, 0.01f)
    }

    @Test
    fun namedColoursAreNearest() {
        assertEquals(GlassTint.HUE_COUNT, GlassTint.HUE_KEYS.size)
        assertEquals(0, GlassTint.nearestHue(355f))
        assertEquals(11, GlassTint.nearestHue(250f))
        assertEquals("blue", GlassTint.HUE_KEYS[GlassTint().hueIndex])
    }

    @Test
    fun lightStopsAtItsEnds() {
        val tint = GlassTint(light = GlassTint.LIGHT.last)
        assertNull(tint.withLightStepped(1))
        assertEquals(GlassTint.LIGHT.last - 1, tint.withLightStepped(-1)?.light)
    }

    @Test
    fun clarityGoesFromTodayToClearerOrMoreOpaque() {
        assertEquals(58, GlassFinish(clarity = 5).opacityOf(58))
        assertEquals(95, GlassFinish(clarity = 1).opacityOf(58))
        assertEquals(14, GlassFinish(clarity = 9).opacityOf(58))
        val levels = GlassFinish.CLARITY.map { GlassFinish(clarity = it).opacityOf(30) }
        assertTrue(levels.zipWithNext().all { (a, b) -> b < a }, "$levels")
        assertNull(GlassColor(clarity = 9).withClarityStepped(1))
        assertEquals(8, GlassColor(clarity = 9).withClarityStepped(-1)?.clarity)
    }

    @Test
    fun aColourIsSavedAndReadBack() {
        val colour = GlassColor(GlassColor.Source.PICKED, GlassTint(hue = 247.5f, light = 6, strength = 0.8f), clarity = 3)
        assertEquals(colour, GlassColor.decode(colour.encode(), GlassColor.Plain))
        assertEquals(GlassColor.Plain, GlassColor.decode(null, GlassColor.Plain))
        assertEquals(GlassColor.AsAll, GlassColor.decode("", GlassColor.AsAll))
        // A later version's extra parts and a value out of range do not spoil the rest.
        val read = GlassColor.decode("source=wallpaper;hue=-30;light=40;shine=2", GlassColor.Plain)
        assertEquals(GlassColor.Source.WALLPAPER, read.source)
        assertEquals(330f, read.tint.hue)
        assertEquals(GlassTint.LIGHT.last, read.tint.light)
    }

    @Test
    fun oneIconOrWidgetFollowsAllGlassUntilItHasItsOwn() {
        val blue = GlassColor(GlassColor.Source.PICKED, GlassTint(hue = 247.5f))
        val amber = GlassColor(GlassColor.Source.PICKED, GlassTint(hue = 90f))
        assertEquals(blue.tint, GlassColor.AsAll.finishOver(blue, null).tint)
        assertEquals(amber.tint, amber.finishOver(blue, null).tint)
        assertNull(GlassColor.Plain.finishOver(blue, null).tint)
        assertNull(GlassColor.AsAll.finishOver(GlassColor.Plain, null).tint)
        // Clarity follows all glass too, until the icon or widget has its own colour.
        val clear = blue.copy(clarity = 8)
        assertEquals(8, GlassColor.AsAll.finishOver(clear, null).clarity)
        assertEquals(5, amber.finishOver(clear, null).clarity)
    }

    @Test
    fun theWallpaperGivesItsHueAndNothingWithoutOne() {
        val fromWallpaper = GlassColor(GlassColor.Source.WALLPAPER, GlassTint(hue = 0f, light = 7, strength = 0.4f))
        val tint = assertNotNull(fromWallpaper.finishOver(GlassColor.Plain, 140f).tint)
        assertEquals(140f, tint.hue)
        assertEquals(7, tint.light)
        assertNull(fromWallpaper.finishOver(GlassColor.Plain, null).tint)
        assertEquals(140f, GlassColor.AsAll.finishOver(fromWallpaper, 140f).tint?.hue)
    }

    @Test
    fun theSourceStepsThroughItsChoices() {
        val all = GlassColor.Plain
        assertEquals(GlassColor.Source.WALLPAPER, all.withSourceStepped(1, GlassColor.ALL_GLASS)?.source)
        assertNull(all.withSourceStepped(-1, GlassColor.ALL_GLASS))
        val one = GlassColor.AsAll
        assertEquals(GlassColor.Source.NONE, one.withSourceStepped(1, GlassColor.ONE)?.source)
    }

    @Test
    fun theWallpaperHueIsItsMostColourfulPart() {
        val greenish = IntArray(1000) { index -> if (index % 10 == 0) rgb(200, 60, 80) else rgb(60, 150, 90) }
        val hue = assertNotNull(WallpaperHue.of(greenish))
        val green = Oklch.fromArgb(rgb(60, 150, 90)).hue
        assertTrue(WallpaperHue.distance(hue, green) < 25f, "hue $hue, green $green")
        assertNull(WallpaperHue.of(IntArray(500) { rgb(120, 121, 120) }))
        assertNull(WallpaperHue.of(IntArray(0)))
    }

    @Test
    fun appColoursAreSavedUnderTheApp() {
        val key = GlassColor.appKey("pkg/Activity")
        assertEquals("pkg/Activity", GlassColor.appKeyOf(key))
        assertNull(GlassColor.appKeyOf(IconLook.appGroundKey("pkg/Activity")))
    }
}
