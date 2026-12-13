package app.icenux.wpview.video

import app.icenux.wpview.io.safeFileBase
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

// Ported from the Android gallery client's player math, with the seek step limited to the spec's values.

/** Offered playback speeds (F-82). */
internal val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/** Seek steps the spec allows (`seekStepSeconds`); anything else means the default. */
private val SEEK_STEPS = setOf(5, 10, 15, 30)

private const val DEFAULT_SEEK_STEP = 10

/** `Settings.seekStepSeconds` limited to 5, 10, 15 or 30; anything else is 10. */
internal fun seekStep(seconds: Int): Int = if (seconds in SEEK_STEPS) seconds else DEFAULT_SEEK_STEP

/**
 * Where playback moves on a step forward or back.
 *
 * @param duration Length of the video; not positive while the player does not know it.
 * @param stepSeconds Step from the settings, see [seekStep].
 */
internal fun seekTarget(position: Long, duration: Long, forward: Boolean, stepSeconds: Int): Long {
    val step = seekStep(stepSeconds) * MILLIS_PER_SECOND
    val target = if (forward) position + step else position - step
    val end = if (duration > 0) duration else Long.MAX_VALUE
    return target.coerceIn(0, end)
}

/**
 * Size of the video area (before rotation) so that the picture fits the page and keeps its
 * aspect ratio.
 *
 * @param aspectRatio Width over height of the picture.
 * @param rotated The picture is turned a quarter, so it takes the page's height instead of its width.
 * @return Width and height of the area.
 */
internal fun fittedVideoSize(
    pageWidth: Float,
    pageHeight: Float,
    aspectRatio: Float,
    rotated: Boolean,
): Pair<Float, Float> {
    if (pageWidth <= 0f || pageHeight <= 0f || aspectRatio <= 0f) return 0f to 0f
    // Aspect ratio of what is seen on the page after the rotation.
    val shown = if (rotated) 1f / aspectRatio else aspectRatio
    val (shownWidth, shownHeight) = if (shown >= pageWidth / pageHeight) {
        pageWidth to pageWidth / shown
    } else {
        pageHeight * shown to pageHeight
    }
    return if (rotated) shownHeight to shownWidth else shownWidth to shownHeight
}

/**
 * New brightness or volume after a vertical drag: the page height is the whole range and
 * dragging up raises the level.
 *
 * @param start Level when the drag started, 0 to 1.
 * @param dragPixels Movement of the finger since the start; down is positive.
 */
internal fun adjustLevel(start: Float, dragPixels: Float, heightPixels: Float): Float {
    if (heightPixels <= 0f) return start.coerceIn(0f, 1f)
    return (start - dragPixels / heightPixels).coerceIn(0f, 1f)
}

/** File name of a saved frame: the video's name made safe ([safeFileBase]) and the place in it. */
internal fun frameName(videoName: String, positionMillis: Long): String {
    val base = safeFileBase(videoName, fallback = "frame")
    val seconds = positionMillis.coerceAtLeast(0) / MILLIS_PER_SECOND
    return String.format(Locale.ROOT, "%s_%02d-%02d-%02d.jpg", base, seconds / 3600, seconds / 60 % 60, seconds % 60)
}

/** Speed label without needless decimals in the language of the texts: `1×`, `1.5×` / `1,5×`. */
internal fun speedLabel(speed: Float, locale: Locale): String =
    DecimalFormat("0.##", DecimalFormatSymbols.getInstance(locale)).format(speed.toDouble()) + "×"

/** Position or length of a video: `0:42`, `2:10`, `1:02:03`. */
internal fun formatTime(millis: Long): String {
    val seconds = millis.coerceAtLeast(0) / MILLIS_PER_SECOND
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    val rest = seconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, rest)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, rest)
    }
}

private const val MILLIS_PER_SECOND = 1000L
