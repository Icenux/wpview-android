package app.icenux.wpview.gestures

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SwipeTest {
    // px at density 1: tap 8, swipe 60, down 100.
    private val t = SwipeThresholds(tap = 8f, horizontal = 60f, down = 100f)

    @Test
    fun `axis locks only past the tap threshold`() {
        assertNull(lockAxis(7f, -7f, t))
        assertEquals(SwipeAxis.Horizontal, lockAxis(9f, 3f, t))
        assertEquals(SwipeAxis.Vertical, lockAxis(3f, -9f, t))
        assertEquals(SwipeAxis.Horizontal, lockAxis(9f, 9f, t))
    }

    @Test
    fun `S-01 horizontal swipe past the threshold navigates`() {
        assertEquals(SwipeOutcome.Next, swipeOutcome(SwipeAxis.Horizontal, -60f, 0f, canNext = true, canPrev = true, t))
        assertEquals(SwipeOutcome.Prev, swipeOutcome(SwipeAxis.Horizontal, 61f, 0f, canNext = true, canPrev = true, t))
        assertEquals(SwipeOutcome.Cancel, swipeOutcome(SwipeAxis.Horizontal, -59f, 0f, canNext = true, canPrev = true, t))
    }

    @Test
    fun `S-02 swipe without a neighbour springs back`() {
        assertEquals(SwipeOutcome.Cancel, swipeOutcome(SwipeAxis.Horizontal, 200f, 0f, canNext = true, canPrev = false, t))
        assertEquals(SwipeOutcome.Cancel, swipeOutcome(SwipeAxis.Horizontal, -200f, 0f, canNext = false, canPrev = true, t))
    }

    @Test
    fun `S-12 swipe down past the threshold closes, up opens the details only when they exist`() {
        assertEquals(SwipeOutcome.Close, swipeOutcome(SwipeAxis.Vertical, 0f, 100f, canNext = true, canPrev = true, t))
        assertEquals(SwipeOutcome.Cancel, swipeOutcome(SwipeAxis.Vertical, 0f, 99f, canNext = true, canPrev = true, t))
        assertEquals(SwipeOutcome.Cancel, swipeOutcome(SwipeAxis.Vertical, 0f, -300f, canNext = true, canPrev = true, t))
        assertEquals(
            SwipeOutcome.Info,
            swipeOutcome(SwipeAxis.Vertical, 0f, -100f, canNext = true, canPrev = true, t, canInfo = true),
        )
        assertEquals(
            SwipeOutcome.Cancel,
            swipeOutcome(SwipeAxis.Vertical, 0f, -99f, canNext = true, canPrev = true, t, canInfo = true),
        )
    }

    @Test
    fun `dismiss fades but never below 40 percent`() {
        assertEquals(1f, dismissAlpha(0f, 100f))
        assertEquals(0.75f, dismissAlpha(100f, 100f))
        assertEquals(0.4f, dismissAlpha(1000f, 100f))
    }
}
