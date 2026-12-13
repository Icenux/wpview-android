package app.icenux.wpview.edit

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.exifinterface.media.ExifInterface
import coil3.ImageLoader
import coil3.fetch.ImageFetchResult
import coil3.fetch.SourceFetchResult
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Size
import coil3.toBitmap
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt

/**
 * The photo to edit: its bytes in a file the viewer owns, or only a bitmap when the host's
 * loader gives no bytes (a fetcher that decodes by itself).
 */
internal sealed interface EditSource {
    /** Bytes in [file]; [isGif] when they are a GIF by content (S-43), not by the name. */
    class Bytes(val file: File, val isGif: Boolean) : EditSource

    /** A decoded, upright bitmap, used as it is. */
    class Decoded(val bitmap: Bitmap) : EditSource
}

/** Longest side of the editor's preview (Review Focus 4). */
internal const val PREVIEW_SIDE = 2048

/** Longest side asked from the host's loader when it gives no bytes. */
private const val DECODED_FALLBACK_SIDE = 4096

/**
 * Gets the photo [data] the way the viewer shows it: through the host's [imageLoader] (its
 * fetchers carry the authentication), as bytes copied into [dir]. A loader that only gives
 * decoded images yields a bitmap of at most 4096 px instead. `null` when nothing can be loaded.
 */
internal suspend fun fetchEditSource(context: Context, imageLoader: ImageLoader, data: String, dir: File): EditSource? {
    try {
        val options = Options(context)
        val mapped = imageLoader.components.map(data, options)
        val fetcher = imageLoader.components.newFetcher(mapped, options, imageLoader)?.first
        when (val result = fetcher?.fetch()) {
            is SourceFetchResult -> {
                val file = File.createTempFile("source", ".bin", dir.apply { mkdirs() })
                result.source.use { source -> file.outputStream().use { out -> source.source().inputStream().copyTo(out) } }
                return EditSource.Bytes(file, isGifFile(file))
            }
            is ImageFetchResult -> return EditSource.Decoded(result.image.toBitmap().softwareCopy())
            null -> Unit
        }
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (_: Exception) {
        // Fall back to the loader's own request below.
    } catch (_: OutOfMemoryError) {
        return null
    }
    val request = ImageRequest.Builder(context)
        .data(data)
        .size(Size(DECODED_FALLBACK_SIDE, DECODED_FALLBACK_SIDE))
        .precision(Precision.INEXACT)
        // A hardware bitmap cannot be drawn into a canvas or read.
        .allowHardware(false)
        .build()
    return try {
        (imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()?.let(EditSource::Decoded)
    } catch (_: OutOfMemoryError) {
        null
    }
}

/** A GIF by its magic bytes. */
internal fun isGifFile(file: File): Boolean = try {
    file.inputStream().use { input -> isGifBytes(ByteArray(6).also { input.read(it) }) }
} catch (_: IOException) {
    false
}

/**
 * How a stored photo is turned for showing (EXIF orientation): mirrored first, then turned
 * clockwise by quarters.
 */
internal data class Orientation(val quarterTurns: Int = 0, val flipped: Boolean = false) {
    companion object {
        val Upright = Orientation()

        /** The orientation of an EXIF `Orientation` value; unknown values are upright. */
        fun fromExif(value: Int): Orientation = when (value) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Orientation(0, true)
            ExifInterface.ORIENTATION_ROTATE_180 -> Orientation(2)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> Orientation(2, true)
            ExifInterface.ORIENTATION_TRANSPOSE -> Orientation(3, true)
            ExifInterface.ORIENTATION_ROTATE_90 -> Orientation(1)
            ExifInterface.ORIENTATION_TRANSVERSE -> Orientation(1, true)
            ExifInterface.ORIENTATION_ROTATE_270 -> Orientation(3)
            else -> Upright
        }
    }
}

/** The EXIF orientation of a stored photo; upright when it has none. */
internal fun orientationOf(file: File): Orientation = try {
    Orientation.fromExif(ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL))
} catch (_: IOException) {
    Orientation.Upright
}

/** Width and height of a stored photo without decoding it; `null` when it is not an image. */
internal fun storedSize(file: File): Pair<Int, Int>? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    return if (bounds.outWidth > 0 && bounds.outHeight > 0) bounds.outWidth to bounds.outHeight else null
}

/**
 * The `inSampleSize` for a preview of a [width] × [height] photo: the largest power of two that
 * still decodes at least [maxSide] on the longer side, so decoding never takes much more than
 * twice the preview (Review Focus 4). The decoded image is scaled to [previewSize] afterwards.
 */
internal fun previewSampleSize(width: Int, height: Int, maxSide: Int = PREVIEW_SIDE): Int {
    var sample = 1
    while (maxOf(width, height) / (sample * 2) >= maxSide) sample *= 2
    return sample
}

/** Size of the preview of a [width] × [height] image: the longer side at most [maxSide]. */
internal fun previewSize(width: Int, height: Int, maxSide: Int = PREVIEW_SIDE): Pair<Int, Int> {
    val longer = maxOf(width, height)
    if (longer <= maxSide) return width to height
    val scale = maxSide.toFloat() / longer
    return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
}

/**
 * The `inSampleSize` for the full render of a [width] × [height] photo: 1 (full resolution)
 * unless the decoded photo and the result (at most as large) do not fit [budgetBytes] together;
 * then the smallest power of two that fits (Review Focus 4). A 12000 × 9000 photo needs
 * 864 MB at full size, so on a phone with less memory to spare it is saved at half the size
 * rather than failing.
 */
internal fun fullSampleSize(width: Int, height: Int, budgetBytes: Long): Int {
    var sample = 1
    while (sample < MAX_SAMPLE && renderBytes(width, height, sample) > budgetBytes) sample *= 2
    return sample
}

/** Bytes the full render of a [width] × [height] photo takes at [sample]: source plus result, ARGB. */
internal fun renderBytes(width: Int, height: Int, sample: Int): Long =
    2L * BYTES_PER_PIXEL * ((width + sample - 1) / sample) * ((height + sample - 1) / sample)

private const val BYTES_PER_PIXEL = 4
private const val MAX_SAMPLE = 64

/**
 * Memory the full render may take: a quarter of what the system has free (bitmaps live outside
 * the Java heap), at most 1 GB.
 */
internal fun renderBudget(context: Context): Long {
    val info = ActivityManager.MemoryInfo()
    (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.getMemoryInfo(info)
    val free = if (info.availMem > 0) info.availMem else Runtime.getRuntime().maxMemory()
    return minOf(free / 4, MAX_BUDGET)
}

private const val MAX_BUDGET = 1L shl 30

/** Decodes [file] at [sample] as a mutable-drawable ARGB bitmap; `null` when it cannot. */
/** A bitmap whose pixels can be read: a hardware bitmap from the loader's cache is copied. */
internal fun Bitmap.softwareCopy(): Bitmap =
    if (config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this

internal fun decodeSampled(file: File, sample: Int): Bitmap? = try {
    BitmapFactory.decodeFile(
        file.path,
        BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        },
    )
} catch (_: OutOfMemoryError) {
    null
}

/** The editor's preview of [source]: upright, the longer side at most 2048 px. */
internal fun loadPreview(source: EditSource): Bitmap? = when (source) {
    is EditSource.Decoded -> scaleToPreview(source.bitmap)
    is EditSource.Bytes -> {
        val (width, height) = storedSize(source.file) ?: return null
        val decoded = decodeSampled(source.file, previewSampleSize(width, height)) ?: return null
        val upright = orient(decoded, orientationOf(source.file))
        scaleToPreview(upright)
    }
}

private fun scaleToPreview(bitmap: Bitmap): Bitmap {
    val (width, height) = previewSize(bitmap.width, bitmap.height)
    val scaled = if (width == bitmap.width && height == bitmap.height) bitmap else Bitmap.createScaledBitmap(bitmap, width, height, true)
    return if (scaled.config == Bitmap.Config.ARGB_8888) scaled else scaled.copy(Bitmap.Config.ARGB_8888, false)
}

/** [bitmap] turned upright by [orientation]; the bitmap itself when it already is. */
private fun orient(bitmap: Bitmap, orientation: Orientation): Bitmap {
    if (orientation == Orientation.Upright) return bitmap
    val matrix = Matrix().apply {
        if (orientation.flipped) postScale(-1f, 1f)
        postRotate(orientation.quarterTurns * QUARTER_DEGREES)
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
        if (it !== bitmap) bitmap.recycle()
    }
}

/**
 * Draws the photo with every edit of [state]: colors, mirror, turn, straightening, crop and the
 * drawing. [source] is the stored bitmap; [orientation] makes it upright first (EXIF), so the
 * result is upright and the source is never copied for that. The source is not changed.
 *
 * @param background Color under the photo; `null` keeps transparency.
 * @return A new bitmap of the crop's size.
 */
internal fun renderEdited(
    source: Bitmap,
    state: EditState,
    orientation: Orientation = Orientation.Upright,
    background: Int? = null,
): Bitmap {
    val turns = (orientation.quarterTurns + state.quarterTurns) % EditState.TURNS
    val sideways = turns % 2 == 1
    val width = if (sideways) source.height else source.width
    val height = if (sideways) source.width else source.height
    // The crop in pixels of the turned photo; only the crop is drawn, the whole turned photo never exists.
    val crop = state.crop.toPixels(width, height)
    val result = Bitmap.createBitmap(crop.width, crop.height, Bitmap.Config.ARGB_8888)
    val transform = Matrix().apply {
        // Source centre to the origin, upright, mirror, turn and its centre to the result's.
        postTranslate(-source.width / 2f, -source.height / 2f)
        if (orientation.flipped) postScale(-1f, 1f)
        postRotate(orientation.quarterTurns * QUARTER_DEGREES)
        if (state.flipped) postScale(-1f, 1f)
        postRotate(state.quarterTurns * QUARTER_DEGREES)
        if (state.straighten != 0) {
            // Straightening: tilt around the centre and grow to cover the empty corners (S-48).
            val zoom = straightenScale(state.straighten, width.toFloat() / height)
            postRotate(state.straighten.toFloat())
            postScale(zoom, zoom)
        }
        postTranslate(width / 2f, height / 2f)
        postTranslate(-crop.left.toFloat(), -crop.top.toFloat())
    }
    val matrix = ColorMath.matrixOf(state)
    // Shadows, highlights and sharpness work per pixel; the color matrix comes after them, as in the preview.
    val byPixels = ToneMath.isActive(state.adjustments)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        if (!byPixels) colorFilter = ColorMatrixColorFilter(ColorMatrix(matrix))
    }
    val canvas = Canvas(result)
    // JPEG has no transparency; transparent places get [background] instead of black.
    background?.let(canvas::drawColor)
    canvas.drawBitmap(source, transform, paint)
    if (byPixels) {
        val radius = (maxOf(source.width, source.height) / PREVIEW_SIDE.toFloat()).roundToInt().coerceAtLeast(1)
        applyPixelEdits(result, state.adjustments, radius, matrix)
    }
    // The drawing lies over the photo: color edits do not touch it, turning is already in it.
    val shorter = minOf(width, height).toFloat()
    for (stroke in state.strokes) {
        val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.color
            style = Paint.Style.STROKE
            strokeWidth = stroke.width * shorter
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path()
        stroke.points.forEachIndexed { index, point ->
            val x = point.x * width - crop.left
            val y = point.y * height - crop.top
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        // A single point is a dot.
        stroke.points.singleOrNull()?.let { path.lineTo(it.x * width - crop.left, it.y * height - crop.top) }
        canvas.drawPath(path, brush)
    }
    return result
}

internal const val QUARTER_DEGREES = 90f

/** Pixels handled at once; the photo is walked in strips so it is never copied into one array. */
private const val STRIP_PIXELS = 1 shl 20

/**
 * Applies shadows, highlights and sharpness and then the color matrix to [bitmap], in strips,
 * in place.
 *
 * @param bitmap A mutable ARGB_8888 bitmap.
 * @param radius Distance of the neighbours for sharpness, see [ToneMath.sharpen].
 * @param matrix Color matrix applied to the result; `null` skips it (the preview applies it when drawing).
 * @param keepGoing Whether to go on; after `false` the work stops between strips.
 * @return `false` when the work was stopped and the bitmap is only partly edited.
 */
internal fun applyPixelEdits(
    bitmap: Bitmap,
    adjustments: Adjustments,
    radius: Int,
    matrix: FloatArray?,
    keepGoing: () -> Boolean = { true },
    stripPixels: Int = STRIP_PIXELS,
): Boolean {
    val width = bitmap.width
    val height = bitmap.height
    val curve = ToneMath.curve(adjustments.shadows, adjustments.highlights)
    val amount = ToneMath.sharpness(adjustments.sharpness)
    // A strip must not be lower than the reach of sharpness, or it would lack the rows around.
    val strip = (stripPixels / width).coerceAtLeast(radius).coerceAtLeast(1)
    val buffer = IntArray((strip + 2 * radius) * width)
    val output = IntArray(strip * width)
    // The last rows of the previous strip after the curve, before sharpening: neighbours above.
    val carry = IntArray(radius * width)
    var carried = 0
    var top = 0
    while (top < height) {
        if (!keepGoing()) return false
        val rows = minOf(strip, height - top)
        val below = minOf(radius, height - top - rows)
        carry.copyInto(buffer, 0, 0, carried * width)
        bitmap.getPixels(buffer, carried * width, width, 0, top, width, rows + below)
        val total = carried + rows + below
        if (curve != null) ToneMath.applyCurve(buffer, carried * width, total * width, curve)
        if (amount != 0f) {
            ToneMath.sharpen(buffer, width, total, carried, carried + rows, radius, amount, output)
        } else {
            buffer.copyInto(output, 0, carried * width, (carried + rows) * width)
        }
        val keep = minOf(radius, rows)
        buffer.copyInto(carry, 0, (carried + rows - keep) * width, (carried + rows) * width)
        if (matrix != null) ToneMath.applyMatrix(output, rows * width, matrix)
        bitmap.setPixels(output, 0, width, 0, top, width, rows)
        top += rows
        carried = keep
    }
    return true
}

/** A copy of the preview with shadows, highlights and sharpness; `null` when stopped. */
internal fun tonedPreview(preview: Bitmap, adjustments: Adjustments, keepGoing: () -> Boolean): Bitmap? {
    val copy = preview.copy(Bitmap.Config.ARGB_8888, true)
    return if (applyPixelEdits(copy, adjustments, radius = 1, matrix = null, keepGoing = keepGoing)) copy else null
}
