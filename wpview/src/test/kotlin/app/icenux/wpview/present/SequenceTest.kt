package app.icenux.wpview.present

import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.SlideshowContent
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.testing.testItems
import app.icenux.wpview.testing.testVideo
import org.junit.Test
import kotlin.test.assertEquals

/** Port of the web `sequence.test.ts`. */
class SequenceTest {
    private val photos = testItems(5)

    /** p0, v1, p2, v3, p4. */
    private val items: List<ViewerItem> = listOf(photos[0], testVideo("v1"), photos[2], testVideo("v3"), photos[4])
    private val base = Settings()

    private fun next(
        index: Int,
        settings: Settings = base,
        hasMoreNext: Boolean = false,
        list: List<ViewerItem> = items,
        random: () -> Double = { 0.0 },
    ) = nextSlide(list, index, settings, hasMoreNext, random)

    @Test
    fun `S-50 goes sequentially and stops at the end`() {
        assertEquals(NextSlide.Go(1), next(0))
        assertEquals(NextSlide.End, next(4))
    }

    @Test
    fun `S-50 waits at the end of the window when more items can be loaded`() {
        assertEquals(NextSlide.Wait, next(4, hasMoreNext = true))
    }

    @Test
    fun `S-50 wraps to the first eligible item when looping`() {
        assertEquals(NextSlide.Go(0), next(4, base.copy(slideshowLoop = true)))
    }

    @Test
    fun `S-50 skips videos or photos according to slideshowContent`() {
        assertEquals(NextSlide.Go(2), next(0, base.copy(slideshowContent = SlideshowContent.Photos)))
        assertEquals(NextSlide.Go(1), next(0, base.copy(slideshowContent = SlideshowContent.Videos)))
        assertEquals(NextSlide.End, next(3, base.copy(slideshowContent = SlideshowContent.Videos)))
    }

    @Test
    fun `S-50 shuffle picks a different eligible item`() {
        val shuffle = base.copy(slideshowShuffle = true, slideshowContent = SlideshowContent.Photos)
        assertEquals(NextSlide.Go(2), next(0, shuffle, random = { 0.0 }))
        assertEquals(NextSlide.Go(4), next(0, shuffle, random = { 0.99 }))
        assertEquals(NextSlide.End, next(0, shuffle, list = testItems(1)))
    }

    @Test
    fun `an index outside the window stops the slideshow without a crash`() {
        assertEquals(NextSlide.End, next(0, list = emptyList()))
        assertEquals(NextSlide.Go(0), next(9, base.copy(slideshowLoop = true), list = testItems(2)))
    }
}
