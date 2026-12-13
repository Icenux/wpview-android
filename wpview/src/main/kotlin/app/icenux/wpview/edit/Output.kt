package app.icenux.wpview.edit

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.unit.IntRect
import app.icenux.wpview.contract.EditedImage
import app.icenux.wpview.io.newSafeFile
import java.io.File
import java.io.IOException

/** JPEG quality of every still result (`ux.md`, Editor). */
internal const val JPEG_QUALITY = 95

internal const val JPEG = "image/jpeg"
internal const val GIF = "image/gif"

/** Results handed to the host, under the app's cache. */
internal const val EDITS_DIR = "wpview-edits"

/** The viewer's own work files: fetched originals and the copies it shows until the host catches up. */
internal const val EDIT_WORK_DIR = "wpview-edit-work"

/**
 * Where a render goes.
 *
 * @property dir Directory of the result (the app's cache).
 * @property name Name of the item; the result is `<safe name>_edit.jpg` / `.gif`, never overwriting.
 * @property budget Memory the full render may take, see [fullSampleSize].
 */
internal class RenderTarget(val dir: File, val name: String, val budget: Long)

/**
 * Renders the edit [state] of [source] in full resolution (or as large as fits the budget) to a
 * new file: JPEG quality 95 with the original's EXIF and a normal orientation, an animated GIF for
 * a GIF (F-71, S-43). [gifOp] is the exact frame-wise form of a quick turn or crop; without it a
 * GIF is drawn frame by frame through [renderEdited]. `null` when it cannot be done.
 */
internal fun renderToFile(source: EditSource, state: EditState, target: RenderTarget, gifOp: GifOp? = null): EditedImage? {
    if (source is EditSource.Bytes && source.isGif) return renderGif(source.file, state, target, gifOp)
    val out = newSafeFile(target.dir, target.name, SUFFIX, "jpg", FALLBACK) ?: return null
    try {
        val rendered = when (source) {
            is EditSource.Decoded -> renderEdited(source.bitmap, state, background = Color.WHITE)
            is EditSource.Bytes -> {
                val (width, height) = storedSize(source.file) ?: return null.also { out.delete() }
                val decoded = decodeSampled(source.file, fullSampleSize(width, height, target.budget))
                    ?: return null.also { out.delete() }
                try {
                    renderEdited(decoded, state, orientationOf(source.file), background = Color.WHITE)
                } finally {
                    decoded.recycle()
                }
            }
        }
        try {
            out.outputStream().use { rendered.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        } finally {
            rendered.recycle()
        }
        if (source is EditSource.Bytes) copyExif(source.file, out)
        return EditedImage(out, JPEG)
    } catch (_: IOException) {
        out.delete()
    } catch (_: OutOfMemoryError) {
        out.delete()
    }
    return null
}

private fun renderGif(file: File, state: EditState, target: RenderTarget, gifOp: GifOp?): EditedImage? {
    val out = newSafeFile(target.dir, target.name, SUFFIX, "gif", FALLBACK) ?: return null
    try {
        val bytes = file.readBytes()
        val result = if (gifOp != null) {
            transformGif(bytes, gifOp)
        } else {
            transformGif(
                bytes,
                size = { w, h ->
                    val sideways = state.quarterTurns % 2 == 1
                    val crop = state.crop.toPixels(if (sideways) h else w, if (sideways) w else h)
                    crop.width to crop.height
                },
            ) { argb, w, h ->
                val frame = Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888)
                val edited = renderEdited(frame, state)
                frame.recycle()
                IntArray(edited.width * edited.height).also {
                    edited.getPixels(it, 0, edited.width, 0, 0, edited.width, edited.height)
                    edited.recycle()
                }
            }
        }
        out.writeBytes(result)
        return EditedImage(out, GIF)
    } catch (_: IOException) {
        out.delete()
    } catch (_: GifException) {
        out.delete()
    } catch (_: OutOfMemoryError) {
        out.delete()
    }
    return null
}

/** Width and height of [source] as it is shown (upright), in pixels of the original. */
internal fun shownSize(source: EditSource): Pair<Int, Int>? = when (source) {
    is EditSource.Decoded -> source.bitmap.width to source.bitmap.height
    is EditSource.Bytes -> if (source.isGif) {
        gifSize(source.file)
    } else {
        storedSize(source.file)?.let { (w, h) -> if (orientationOf(source.file).quarterTurns % 2 == 1) h to w else w to h }
    }
}

private fun gifSize(file: File): Pair<Int, Int>? = try {
    val head = file.inputStream().use { input -> ByteArray(10).also { input.read(it) } }
    fun u16(at: Int) = (head[at].toInt() and 0xff) or ((head[at + 1].toInt() and 0xff) shl 8)
    if (isGifBytes(head)) u16(6) to u16(8) else null
} catch (_: IOException) {
    null
}

/** A quick crop in pixels of the original as it is shown (`api.md`: `rect` in px of the original). */
internal fun cropPixels(crop: CropRect, source: EditSource): IntRect? =
    shownSize(source)?.let { (width, height) -> crop.toPixels(width, height) }

private const val SUFFIX = "_edit"
private const val FALLBACK = "photo"
