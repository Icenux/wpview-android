package app.icenux.wpview.contract

import org.junit.Test
import kotlin.test.assertEquals

class ContractDefaultsTest {
    @Test
    fun `Settings defaults match the shared API spec`() {
        val s = Settings()
        assertEquals(4000, s.slideshowMs)
        assertEquals(SlideshowTransition.Fade, s.slideshowTransition)
        assertEquals(false, s.slideshowLoop)
        assertEquals(false, s.slideshowShuffle)
        assertEquals(SlideshowContent.All, s.slideshowContent)
        assertEquals(false, s.autoplaySlideshow)
        assertEquals(false, s.autoplayVideo)
        assertEquals(2f, s.doubleTapZoom)
        assertEquals(Theme.System, s.theme)
        assertEquals(true, s.doubleTapSeek)
        assertEquals(10, s.seekStepSeconds)
        assertEquals(true, s.brightnessGesture)
        assertEquals(true, s.volumeGesture)
        assertEquals(true, s.autoPictureInPicture)
    }

    @Test
    fun `Capabilities default to nothing allowed`() {
        val c = Capabilities()
        val all = listOf(
            c.rate, c.favorite, c.tag, c.rotate, c.crop, c.delete, c.info,
            c.share, c.present, c.colorLabel, c.edit, c.restore, c.faces, c.videoFrame,
        )
        assertEquals(14, all.size)
        assertEquals(listOf(false), all.distinct())
    }

    @Test
    fun `WpViewState defaults`() {
        val state = WpViewState(items = emptyList(), index = 0, itemState = emptyMap())
        assertEquals(Capabilities(), state.capabilities)
        assertEquals(HasMore(prev = false, next = false), state.hasMore)
        assertEquals(emptyList(), state.availableTags)
        assertEquals(null, state.settings)
        assertEquals(null, state.settingsOpen)
        assertEquals(null, state.locale)
        assertEquals(emptyMap(), state.strings)
        assertEquals(null, state.showFaces)
    }

    @Test
    fun `ViewerItem defaults to an image without preview`() {
        val item = ViewerItem(id = "1", thumbSrc = "t", fullSrc = "f")
        assertEquals(MediaType.Image, item.type)
        assertEquals(null, item.previewSrc)
        assertEquals(emptyMap(), item.meta)
    }

    @Test
    fun `callbacks other than onIndexChange are optional`() {
        val cb = WpViewCallbacks(onIndexChange = {})
        assertEquals(null, cb.onRate)
        assertEquals(null, cb.onClose)
        assertEquals(null, cb.onPictureInPictureRequest)
    }
}
