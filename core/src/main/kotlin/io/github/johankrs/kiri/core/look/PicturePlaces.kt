package io.github.johankrs.kiri.core.look

/** What kind of place a picture on the device is kept in, as Kiri lists them to choose from. */
enum class PicturePlaceKind {
    DOWNLOADS,
    PICTURES,
    CAMERA,
    SCREENSHOTS,

    /** Any other folder of the device, by its own name (an app's, as "WhatsApp Images"). */
    FOLDER,

    /** A drive plugged in (a USB stick, a card): all of it is one place, by the drive's name. */
    DRIVE,
}

/** One place pictures are kept: [key] tells it apart, [name] is what it is called where it has a name of its own. */
data class PicturePlace(val key: String, val kind: PicturePlaceKind, val name: String = "")

/** Where the pictures Android knows about are kept, sorted out the way a person thinks of them. */
object PicturePlaces {
    /** The name Android gives the device's own storage. Every other one is a drive plugged in. */
    const val PRIMARY = "external_primary"

    /**
     * The place of a picture kept at [relativePath] (as "DCIM/Camera/") on [volume], in the
     * folder Android calls [bucket]. [driveName] is what the drive is called, when it is one.
     */
    fun of(relativePath: String?, bucket: String?, volume: String?, driveName: String?): PicturePlace {
        if (volume != null && volume != PRIMARY && volume != "external") {
            return PicturePlace("drive:$volume", PicturePlaceKind.DRIVE, driveName?.takeIf { it.isNotBlank() } ?: volume)
        }
        val path = relativePath.orEmpty().trim('/').lowercase()
        val top = path.substringBefore('/')
        return when {
            "screenshot" in path -> PicturePlace("screenshots", PicturePlaceKind.SCREENSHOTS)
            top == "download" || top == "downloads" -> PicturePlace("downloads", PicturePlaceKind.DOWNLOADS)
            top == "dcim" -> PicturePlace("camera", PicturePlaceKind.CAMERA)
            path == "pictures" -> PicturePlace("pictures", PicturePlaceKind.PICTURES)
            else -> {
                val name = bucket?.takeIf { it.isNotBlank() } ?: relativePath.orEmpty().trim('/').substringAfterLast('/')
                if (name.isBlank() || top == "pictures" && name.equals("pictures", ignoreCase = true)) {
                    PicturePlace("pictures", PicturePlaceKind.PICTURES)
                } else {
                    PicturePlace("folder:${path.ifEmpty { name.lowercase() }}", PicturePlaceKind.FOLDER, name)
                }
            }
        }
    }

    /**
     * [places] in the order they are listed: the usual folders first in a fixed order, then the
     * other folders by name, then the drives by name.
     */
    fun sorted(places: Collection<PicturePlace>): List<PicturePlace> =
        places.distinct().sortedWith(compareBy<PicturePlace> { it.kind.ordinal }.thenBy { it.name.lowercase() })
}
