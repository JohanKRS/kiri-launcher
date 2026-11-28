package io.github.johankrs.kiri.core.look

import kotlin.test.Test
import kotlin.test.assertEquals

class PicturePlacesTest {
    private fun on(path: String?, bucket: String? = null) = PicturePlaces.of(path, bucket, PicturePlaces.PRIMARY, null)

    @Test
    fun `the usual folders are known by their paths`() {
        assertEquals(PicturePlaceKind.DOWNLOADS, on("Download/").kind)
        assertEquals(PicturePlaceKind.DOWNLOADS, on("Download/Telegram/").kind)
        assertEquals(PicturePlaceKind.CAMERA, on("DCIM/Camera/").kind)
        assertEquals(PicturePlaceKind.SCREENSHOTS, on("Pictures/Screenshots/").kind)
        assertEquals(PicturePlaceKind.SCREENSHOTS, on("DCIM/Screenshots/").kind)
        assertEquals(PicturePlaceKind.PICTURES, on("Pictures/").kind)
        assertEquals(on("Download/"), on("Download/Telegram/"))
    }

    @Test
    fun `another folder keeps its own name, and a drive is one place by its name`() {
        val whatsapp = on("Pictures/WhatsApp Images/", "WhatsApp Images")
        assertEquals(PicturePlaceKind.FOLDER, whatsapp.kind)
        assertEquals("WhatsApp Images", whatsapp.name)
        val drive = PicturePlaces.of("Fotos/2024/", "2024", "1a2b-3c4d", "SanDisk")
        assertEquals(PicturePlace("drive:1a2b-3c4d", PicturePlaceKind.DRIVE, "SanDisk"), drive)
        assertEquals("1a2b-3c4d", PicturePlaces.of("", null, "1a2b-3c4d", " ").name)
        assertEquals(drive, PicturePlaces.of("Outra/", null, "1a2b-3c4d", "SanDisk"))
    }

    @Test
    fun `places are listed usual folders first, then folders and drives by name`() {
        val places = listOf(
            PicturePlace("drive:b", PicturePlaceKind.DRIVE, "Zeta"),
            on("Pictures/Zap/", "Zap"),
            on("Download/"),
            on("Pictures/Aa/", "Aa"),
            on("DCIM/Camera/"),
            PicturePlace("drive:a", PicturePlaceKind.DRIVE, "Alpha"),
            on("Download/"),
        )
        assertEquals(
            listOf("downloads", "camera", "folder:pictures/aa", "folder:pictures/zap", "drive:a", "drive:b"),
            PicturePlaces.sorted(places).map { it.key },
        )
    }
}
