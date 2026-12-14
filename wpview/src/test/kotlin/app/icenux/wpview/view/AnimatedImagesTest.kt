package app.icenux.wpview.view

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import coil3.ImageLoader
import coil3.Uri
import coil3.fetch.Fetcher
import coil3.gif.AnimatedImageDecoder
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AnimatedImagesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val hostFetcher = Fetcher.Factory<Uri> { _, _, _ -> null }

    @Test
    fun `adds the animated decoder and keeps the host's components`() {
        val host = ImageLoader.Builder(context).components { add(hostFetcher, Uri::class) }.build()
        val loader = host.withAnimatedImages()
        assertTrue(loader.components.decoderFactories.first() is AnimatedImageDecoder.Factory)
        assertTrue(loader.components.fetcherFactories.any { it.first === hostFetcher })
        assertSame(host.memoryCache, loader.memoryCache)
    }

    @Test
    fun `a loader that decodes animations already is used as it is`() {
        val host = ImageLoader.Builder(context).components { add(AnimatedImageDecoder.Factory()) }.build()
        assertSame(host, host.withAnimatedImages())
    }
}
