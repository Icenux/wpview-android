package app.icenux.wpview.view

import app.icenux.wpview.testing.testVideo
import app.icenux.wpview.contract.ViewerItem
import org.junit.Test
import kotlin.test.assertEquals

class ImageSourcesTest {
    private val withPreview = ViewerItem(id = "a", thumbSrc = "t", previewSrc = "p", fullSrc = "f")
    private val withoutPreview = ViewerItem(id = "b", thumbSrc = "t", fullSrc = "f")

    @Test
    fun `S-55 with a preview the thumbnail shows first, then the preview, the original only when zoomed`() {
        assertEquals(ImageSources(placeholder = "t", data = "p"), imageSources(withPreview, zoomed = false))
        assertEquals(ImageSources(placeholder = "p", data = "f"), imageSources(withPreview, zoomed = true))
    }

    @Test
    fun `S-55 without a preview the thumbnail shows until the original loads`() {
        assertEquals(ImageSources(placeholder = "t", data = "f"), imageSources(withoutPreview, zoomed = false))
        assertEquals(ImageSources(placeholder = "t", data = "f"), imageSources(withoutPreview, zoomed = true))
    }

    @Test
    fun `same thumbnail and original load once`() {
        val same = ViewerItem(id = "c", thumbSrc = "f", fullSrc = "f")
        assertEquals(ImageSources(placeholder = null, data = "f"), imageSources(same, zoomed = false))
    }

    @Test
    fun `video shows its poster`() {
        val video = testVideo("v")
        assertEquals(ImageSources(placeholder = null, data = video.thumbSrc), imageSources(video, zoomed = false))
    }
}
