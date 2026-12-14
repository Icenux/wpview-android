package app.icenux.wpview.edit

import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException

/** EXIF data of the original that an edit does not invalidate (`api.md`, EditPatch). */
internal val COPIED_EXIF_TAGS = listOf(
    ExifInterface.TAG_DATETIME,
    ExifInterface.TAG_DATETIME_ORIGINAL,
    ExifInterface.TAG_DATETIME_DIGITIZED,
    ExifInterface.TAG_OFFSET_TIME,
    ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
    ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
    ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
    ExifInterface.TAG_MAKE,
    ExifInterface.TAG_MODEL,
    ExifInterface.TAG_LENS_MAKE,
    ExifInterface.TAG_LENS_MODEL,
    ExifInterface.TAG_F_NUMBER,
    ExifInterface.TAG_EXPOSURE_TIME,
    ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
    ExifInterface.TAG_FOCAL_LENGTH,
    ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
    ExifInterface.TAG_FLASH,
    ExifInterface.TAG_WHITE_BALANCE,
    ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
    ExifInterface.TAG_GPS_LATITUDE,
    ExifInterface.TAG_GPS_LATITUDE_REF,
    ExifInterface.TAG_GPS_LONGITUDE,
    ExifInterface.TAG_GPS_LONGITUDE_REF,
    ExifInterface.TAG_GPS_ALTITUDE,
    ExifInterface.TAG_GPS_ALTITUDE_REF,
    ExifInterface.TAG_GPS_DATESTAMP,
    ExifInterface.TAG_GPS_TIMESTAMP,
    ExifInterface.TAG_ARTIST,
    ExifInterface.TAG_COPYRIGHT,
    ExifInterface.TAG_IMAGE_DESCRIPTION,
)

/**
 * Writes the EXIF data of [original] into the JPEG [copy]: date, place, camera, lens, exposure,
 * author, copyright and description. The orientation becomes normal, since the pixels of the copy
 * are already upright. Ported from the Android gallery client's editor.
 *
 * @return `true` when something was copied; an original without data leaves the copy alone.
 */
internal fun copyExif(original: File, copy: File): Boolean = try {
    val source = ExifInterface(original)
    val values = COPIED_EXIF_TAGS.mapNotNull { tag -> source.getAttribute(tag)?.let { tag to it } }
    if (values.isEmpty()) {
        false
    } else {
        val target = ExifInterface(copy)
        values.forEach { (tag, value) -> target.setAttribute(tag, value) }
        target.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        target.saveAttributes()
        true
    }
} catch (_: IOException) {
    false
} catch (_: IllegalArgumentException) {
    false
}
