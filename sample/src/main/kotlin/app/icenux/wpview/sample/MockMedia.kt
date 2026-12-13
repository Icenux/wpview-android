package app.icenux.wpview.sample

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import app.icenux.wpview.contract.MediaType
import app.icenux.wpview.contract.ViewerItem
import java.io.File

/**
 * Mock media for the sample, generated or copied into [dir] on first use. No network involved.
 * Photos come in landscape and portrait with a thumbnail, a preview and the original; there is an
 * animated GIF and a short video among them.
 */
internal object MockMedia {
    const val COUNT = 30

    private val gradients = listOf(
        0xFF1E3A8A.toInt() to 0xFF38BDF8.toInt(),
        0xFF7C2D12.toInt() to 0xFFFBBF24.toInt(),
        0xFF14532D.toInt() to 0xFFA3E635.toInt(),
        0xFF581C87.toInt() to 0xFFF472B6.toInt(),
        0xFF0F172A.toInt() to 0xFF94A3B8.toInt(),
    )

    fun generate(context: Context, dir: File): List<ViewerItem> {
        dir.mkdirs()
        val gif = copyAsset(context, "mock/bounce.gif", File(dir, "bounce.gif"))
        val video = copyAsset(context, "mock/clip.mp4", File(dir, "clip.mp4"))
        val poster = copyAsset(context, "mock/clip-poster.jpg", File(dir, "clip-poster.jpg"))
        return List(COUNT) { i ->
            val n = i + 1
            when {
                n % 9 == 0 -> ViewerItem(
                    id = "mock-$n",
                    type = MediaType.Video,
                    filename = "video-$n.mp4",
                    thumbSrc = poster.absolutePath,
                    fullSrc = video.absolutePath,
                    width = 480,
                    height = 270,
                )
                n % 7 == 0 -> ViewerItem(
                    id = "mock-$n",
                    filename = "animation-$n.gif",
                    thumbSrc = gif.absolutePath,
                    fullSrc = gif.absolutePath,
                    width = 320,
                    height = 240,
                )
                else -> photo(dir, n)
            }
        }
    }

    private fun photo(dir: File, n: Int): ViewerItem {
        val portrait = n % 3 == 0
        val width = if (portrait) 1500 else 2000
        val height = if (portrait) 2000 else 1500
        val full = File(dir, "photo-$n.jpg")
        val preview = File(dir, "photo-$n-preview.jpg")
        val thumb = File(dir, "photo-$n-thumb.jpg")
        if (!full.exists() || !preview.exists() || !thumb.exists()) {
            val bitmap = render(width, height, n)
            write(bitmap, full)
            write(bitmap.scale(width / 2, height / 2), preview)
            write(bitmap.scale(width / 8, height / 8), thumb)
        }
        return ViewerItem(
            id = "mock-$n",
            filename = "photo-$n.jpg",
            thumbSrc = thumb.absolutePath,
            previewSrc = preview.absolutePath,
            fullSrc = full.absolutePath,
            width = width,
            height = height,
        )
    }

    private fun copyAsset(context: Context, asset: String, target: File): File {
        if (!target.exists()) context.assets.open(asset).use { input -> target.outputStream().use { input.copyTo(it) } }
        return target
    }

    private fun write(bitmap: Bitmap, file: File) {
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    private fun render(width: Int, height: Int, n: Int): Bitmap {
        val (from, to) = gradients[n % gradients.size]
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), from, to, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        paint.color = 0xCCFFFFFF.toInt()
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = minOf(width, height) / 3f
        canvas.drawText("$n", width / 2f, height / 2f + paint.textSize / 3f, paint)
        return bitmap
    }
}
