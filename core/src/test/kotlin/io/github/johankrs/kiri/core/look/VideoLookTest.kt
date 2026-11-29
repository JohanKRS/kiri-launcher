package io.github.johankrs.kiri.core.look

import io.github.johankrs.kiri.core.tv.TvLook
import io.github.johankrs.kiri.core.tv.TvWallpaper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VideoLookTest {
    private val uhd = VideoInfo("a1", 3840, 2160, 0, 12_400, 18_000_000, "video/hevc")

    @Test
    fun namesHowSharpItIs() {
        assertEquals("4K", uhd.sharpness)
        assertEquals("1080p", uhd.copy(width = 1920, height = 1080).sharpness)
        assertEquals("720p", uhd.copy(width = 1280, height = 720).sharpness)
        // Held upright, a phone's 1080p video is still 1080p.
        assertEquals("1080p", uhd.copy(width = 1920, height = 1080, rotation = 90).sharpness)
        // Cinema 4K is a little wider than the TV's.
        assertEquals("4K", uhd.copy(width = 4096, height = 1716).sharpness)
        assertEquals("480p", uhd.copy(width = 854, height = 480).sharpness)
    }

    @Test
    fun countsWholeSeconds() {
        assertEquals(13, uhd.seconds)
        assertEquals(1, uhd.copy(durationMillis = 0).seconds)
        assertEquals(8, uhd.copy(durationMillis = 8_000).seconds)
    }

    @Test
    fun coversTheScreenFromTheMiddle() {
        // The TV's own shape: exactly the screen, whatever its sharpness.
        assertEquals(1920 to 1080, uhd.cover(1920, 1080))
        assertEquals(1920 to 1080, uhd.copy(width = 1280, height = 720).cover(1920, 1080))
        // Wider than the screen: as tall, and past the sides.
        assertEquals(2588 to 1080, uhd.copy(width = 4096, height = 1709).cover(1920, 1080))
        // Upright, from a phone: as wide, and past the top and the bottom.
        assertEquals(1920 to 3413, uhd.copy(width = 1920, height = 1080, rotation = 270).cover(1920, 1080))
        // A rounding off by one is not a sliver of black.
        assertEquals(1920 to 1080, uhd.copy(width = 1918, height = 1080).cover(1920, 1080))
    }

    @Test
    fun keepsAndReadsItself() {
        assertEquals(uhd, VideoInfo.decode(uhd.encode()))
        assertEquals(uhd.copy(rotation = 90), VideoInfo.decode(uhd.copy(rotation = -270).encode()))
        assertNull(VideoInfo.decode(null))
        assertNull(VideoInfo.decode(""))
        assertNull(VideoInfo.decode("a1;0;0;0;1;1;video/avc"))
        assertNull(VideoInfo.decode("../x;10;10;0;1;1;video/avc"))
        assertNull(VideoInfo.decode("a1;ten;10;0;1;1;video/avc"))
    }

    @Test
    fun isAWallpaperOfTheTv() {
        assertEquals(TvWallpaper.VIDEO, TvWallpaper.fromKey("video"))
        assertNull(TvLook(wallpaper = TvWallpaper.VIDEO).live)
    }
}

class TvRestTest {
    @Test
    fun theBannersFadeBackOnlyWhenAsked() {
        assertNull(TvLook().restMinutes)
        assertEquals(5, TvLook().withRest(4).restMinutes)
        assertEquals(TvLook.RESTS.last, TvLook().withRest(99).rest)
        assertEquals(TvLook.RESTS.first, TvLook().withRest(-1).rest)
        assertEquals(30, TvLook.fromStored({ null }, { if (it == TvLook.KEY_REST) 7 else null }).restMinutes)
        assertEquals(TvLook.RESTS.count(), TvLook.restMinutesByLevel.size)
        assertEquals(0, TvLook.restMinutesByLevel.first())
    }
}
