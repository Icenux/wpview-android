package app.icenux.wpview.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import app.icenux.wpview.contract.ViewerItem
import java.io.File

/** Generates mock photos into [dir] and returns them as viewer items. No network involved. */
internal object MockMedia {
    private data class Spec(val width: Int, val height: Int, val from: Int, val to: Int)

    private val specs = listOf(
        Spec(1600, 1200, 0xFF1E3A8A.toInt(), 0xFF38BDF8.toInt()),
        Spec(1200, 1600, 0xFF7C2D12.toInt(), 0xFFFBBF24.toInt()),
        Spec(1920, 1080, 0xFF14532D.toInt(), 0xFFA3E635.toInt()),
        Spec(1200, 1200, 0xFF581C87.toInt(), 0xFFF472B6.toInt()),
        Spec(1080, 1920, 0xFF0F172A.toInt(), 0xFF94A3B8.toInt()),
    )

    fun generate(dir: File): List<ViewerItem> {
        dir.mkdirs()
        return specs.mapIndexed { i, spec ->
            val n = i + 1
            val file = File(dir, "photo-$n.jpg")
            if (!file.exists()) file.outputStream().use { render(spec, n).compress(Bitmap.CompressFormat.JPEG, 90, it) }
            ViewerItem(
                id = "mock-$n",
                filename = "photo-$n.jpg",
                thumbSrc = file.absolutePath,
                fullSrc = file.absolutePath,
                width = spec.width,
                height = spec.height,
            )
        }
    }

    private fun render(spec: Spec, n: Int): Bitmap {
        val bitmap = createBitmap(spec.width, spec.height)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, spec.width.toFloat(), spec.height.toFloat(), spec.from, spec.to, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, spec.width.toFloat(), spec.height.toFloat(), paint)
        paint.shader = null
        paint.color = 0xCCFFFFFF.toInt()
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = minOf(spec.width, spec.height) / 3f
        canvas.drawText("$n", spec.width / 2f, spec.height / 2f + paint.textSize / 3f, paint)
        return bitmap
    }
}
