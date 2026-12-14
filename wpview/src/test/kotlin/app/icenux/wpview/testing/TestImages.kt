package app.icenux.wpview.testing

import android.content.Context
import android.graphics.Bitmap
import coil3.ImageLoader
import coil3.Uri
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options
import kotlinx.coroutines.Dispatchers
import java.util.Collections

/**
 * Image loader for tests: every source becomes a solid bitmap (color derived from the source),
 * loading runs synchronously, and every requested source is recorded in [requested].
 *
 * @param quadrants Full sources (`test://full/…`) become four colored quadrants instead: blue top
 *   left, red top right, green bottom left, yellow bottom right — so turns and crops show.
 */
internal class TestImages(
    context: Context,
    private val failing: Set<String> = emptySet(),
    private val quadrants: Boolean = false,
) {
    val requested: MutableList<String> = Collections.synchronizedList(mutableListOf())

    val loader: ImageLoader = ImageLoader.Builder(context)
        .coroutineContext(Dispatchers.Unconfined)
        .components {
            add(Factory<Uri>(), Uri::class)
            add(Factory<String>(), String::class)
        }
        .build()

    private inner class Factory<T : Any> : Fetcher.Factory<T> {
        override fun create(data: T, options: Options, imageLoader: ImageLoader): Fetcher = Fetcher { fetch(data.toString()) }
    }

    private fun fetch(source: String): FetchResult {
        requested += source
        check(source !in failing) { "cannot load $source" }
        val landscape = !source.contains("portrait")
        val bitmap = Bitmap.createBitmap(if (landscape) 400 else 300, if (landscape) 300 else 400, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(colorFor(source))
        if (quadrants && source.startsWith("test://full/")) paintQuadrants(bitmap)
        return ImageFetchResult(bitmap.asImage(), isSampled = false, dataSource = DataSource.MEMORY)
    }

    private fun paintQuadrants(bitmap: Bitmap) {
        val w = bitmap.width
        val h = bitmap.height
        val colors = intArrayOf(BLUE, RED, GREEN, YELLOW)
        for (y in 0 until h) for (x in 0 until w) bitmap.setPixel(x, y, colors[(if (y < h / 2) 0 else 2) + (if (x < w / 2) 0 else 1)])
    }

    private fun colorFor(source: String): Int {
        val palette = intArrayOf(0xFF1E3A8A.toInt(), 0xFF7C2D12.toInt(), 0xFF14532D.toInt(), 0xFF581C87.toInt(), 0xFF0F766E.toInt())
        return palette[Math.floorMod(source.hashCode(), palette.size)]
    }

    companion object {
        const val BLUE = 0xFF1E40AF.toInt()
        const val RED = 0xFFDC2626.toInt()
        const val GREEN = 0xFF16A34A.toInt()
        const val YELLOW = 0xFFFACC15.toInt()
    }
}
