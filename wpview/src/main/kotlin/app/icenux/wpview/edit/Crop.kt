package app.icenux.wpview.edit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import app.icenux.wpview.contract.CropAspect
import java.io.Serializable
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A crop in fractions 0..1 of the photo as it is seen (after mirroring, turning and
 * straightening). The top left corner of the photo is (0, 0). Ported from the Android gallery
 * client's editor.
 */
internal data class CropRect(val left: Float, val top: Float, val right: Float, val bottom: Float) : Serializable {
    init {
        require(left >= 0f && top >= 0f && right <= 1f && bottom <= 1f) { "crop outside the photo" }
        require(right > left && bottom > top) { "empty crop" }
    }

    val width: Float get() = right - left
    val height: Float get() = bottom - top

    /** The crop is the whole photo. */
    val isFull: Boolean get() = this == FULL

    /** The crop after turning the photo a quarter clockwise. */
    fun rotated(): CropRect = CropRect(1f - bottom, left, 1f - top, right)

    /** The crop after mirroring the photo horizontally. */
    fun mirrored(): CropRect = CropRect(1f - right, top, 1f - left, bottom)

    /** Moves the crop; it stops at the edge of the photo and keeps its size. */
    fun moved(dx: Float, dy: Float): CropRect {
        val x = dx.coerceIn(-left, 1f - right)
        val y = dy.coerceIn(-top, 1f - bottom)
        return CropRect(left + x, top + y, right + x, bottom + y)
    }

    /**
     * Moves [corner] by [dx], [dy]; the opposite corner stays in place.
     *
     * @param ratio Width to height in fractions the crop keeps; `null` = free.
     * @param minSize Smallest width and height of the crop.
     */
    fun resized(corner: Corner, dx: Float, dy: Float, ratio: Float? = null, minSize: Float = MIN_SIZE): CropRect {
        // The anchor is the opposite corner; the direction says on which side of it the crop lies.
        val anchorX = if (corner.isLeft) right else left
        val anchorY = if (corner.isTop) bottom else top
        val maxWidth = if (corner.isLeft) anchorX else 1f - anchorX
        val maxHeight = if (corner.isTop) anchorY else 1f - anchorY
        var newWidth = (width + if (corner.isLeft) -dx else dx).coerceIn(min(minSize, maxWidth), maxWidth)
        var newHeight = (height + if (corner.isTop) -dy else dy).coerceIn(min(minSize, maxHeight), maxHeight)
        if (ratio != null) {
            // The direction dragged more decides; the other side follows and all fits the photo.
            if (abs(dx) * height >= abs(dy) * width) newHeight = newWidth / ratio else newWidth = newHeight * ratio
            val fit = min(1f, min(maxWidth / newWidth, maxHeight / newHeight))
            newWidth *= fit
            newHeight *= fit
        }
        val newLeft = if (corner.isLeft) anchorX - newWidth else anchorX
        val newTop = if (corner.isTop) anchorY - newHeight else anchorY
        return of(newLeft, newTop, newLeft + newWidth, newTop + newHeight)
    }

    /** The crop in pixels of an image of [width] × [height], at least one pixel. */
    fun toPixels(width: Int, height: Int): androidx.compose.ui.unit.IntRect {
        val x = (left * width).roundToInt().coerceIn(0, width - 1)
        val y = (top * height).roundToInt().coerceIn(0, height - 1)
        val w = (this.width * width).roundToInt().coerceIn(1, width - x)
        val h = (this.height * height).roundToInt().coerceIn(1, height - y)
        return androidx.compose.ui.unit.IntRect(x, y, x + w, y + h)
    }

    /** A corner of the crop. */
    enum class Corner(val isLeft: Boolean, val isTop: Boolean) {
        TOP_LEFT(true, true),
        TOP_RIGHT(false, true),
        BOTTOM_LEFT(true, false),
        BOTTOM_RIGHT(false, false),
    }

    companion object {
        private const val serialVersionUID = 1L

        val FULL = CropRect(0f, 0f, 1f, 1f)

        /** Smallest side of the crop: a tenth of the photo. */
        const val MIN_SIZE = 0.1f

        /** A crop from values that rounding may have pushed slightly out of the photo. */
        fun of(left: Float, top: Float, right: Float, bottom: Float): CropRect =
            CropRect(left.coerceIn(0f, 1f), top.coerceIn(0f, 1f), right.coerceIn(0f, 1f), bottom.coerceIn(0f, 1f))

        /** The largest crop in the middle of the photo with [ratio] width to height in fractions. */
        fun centered(ratio: Float): CropRect {
            val width = min(1f, ratio)
            val height = width / ratio
            return of((1f - width) / 2f, (1f - height) / 2f, (1f + width) / 2f, (1f + height) / 2f)
        }
    }
}

/**
 * Width to height in fractions for a photo of [imageRatio] (width to height in pixels), or `null`
 * when the crop is free. On a portrait photo 4:3 and 16:9 turn upright as well (`ux.md`).
 */
internal fun CropAspect.normalized(imageRatio: Float): Float? = when (this) {
    CropAspect.Free -> null
    CropAspect.Original -> 1f
    CropAspect.Square -> 1f / imageRatio
    CropAspect.FourThree -> pixelRatio(4f / 3f, imageRatio)
    CropAspect.SixteenNine -> pixelRatio(16f / 9f, imageRatio)
}

private fun pixelRatio(pixels: Float, imageRatio: Float): Float = (if (imageRatio < 1f) 1f / pixels else pixels) / imageRatio

/**
 * Where the whole photo of [image] lies in [canvas] when only its [crop] is shown, scaled to the
 * canvas. Most of the rect lies outside the canvas; it converts touch points.
 */
internal fun cropViewRect(image: IntSize, crop: CropRect, canvas: IntSize): Rect {
    val part = IntSize(
        (crop.width * image.width).roundToInt().coerceAtLeast(1),
        (crop.height * image.height).roundToInt().coerceAtLeast(1),
    )
    val frame = fitRect(part, canvas)
    if (frame == Rect.Zero) return Rect.Zero
    val width = frame.width / crop.width
    val height = frame.height / crop.height
    val left = frame.left - crop.left * width
    val top = frame.top - crop.top * height
    return Rect(left, top, left + width, top + height)
}

/** Where an image of [image] fits into [canvas] keeping its ratio, centred. */
internal fun fitRect(image: IntSize, canvas: IntSize): Rect {
    if (image.width <= 0 || image.height <= 0 || canvas.width <= 0 || canvas.height <= 0) return Rect.Zero
    val scale = minOf(canvas.width.toFloat() / image.width, canvas.height.toFloat() / image.height)
    val width = image.width * scale
    val height = image.height * scale
    val left = (canvas.width - width) / 2f
    val top = (canvas.height - height) / 2f
    return Rect(left, top, left + width, top + height)
}

/** The crop in canvas points when the photo takes [frame]. */
internal fun CropRect.within(frame: Rect): Rect = Rect(
    frame.left + left * frame.width,
    frame.top + top * frame.height,
    frame.left + right * frame.width,
    frame.top + bottom * frame.height,
)

internal fun Rect.cornerOf(corner: CropRect.Corner): Offset =
    Offset(if (corner.isLeft) left else right, if (corner.isTop) top else bottom)
