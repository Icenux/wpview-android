package app.icenux.wpview.state

import app.icenux.wpview.contract.ColorLabel
import app.icenux.wpview.contract.ItemState
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** Port of the web reducer tests (overlay slice). */
class OverlayReducerTest {
    private fun set(state: Overlay, id: String, patch: OverlayEntry) = reduce(state, OverlayAction.Set(id, patch))

    private fun reconcile(state: Overlay, id: String, truth: ItemState?) = reduce(state, OverlayAction.Reconcile(id, truth))

    @Test
    fun `set merges into the existing overlay for the id`() {
        var state = set(Overlay.Empty, "a", OverlayEntry(rating = Pending(3)))
        state = set(state, "a", OverlayEntry(favorite = Pending(true)))
        assertEquals(OverlayEntry(rating = Pending(3), favorite = Pending(true)), state.entries["a"])
    }

    @Test
    fun `S-21 reconcile clears only the fields that now match the truth`() {
        var state = set(Overlay.Empty, "a", OverlayEntry(rating = Pending(3), favorite = Pending(true)))
        state = reconcile(state, "a", ItemState(rating = 3))
        assertEquals(OverlayEntry(favorite = Pending(true)), state.entries["a"])
    }

    @Test
    fun `S-21 reconcile removes the id once every field matches`() {
        var state = set(Overlay.Empty, "a", OverlayEntry(rating = Pending(3)))
        state = reconcile(state, "a", ItemState(rating = 3))
        assertNull(state.entries["a"])
    }

    @Test
    fun `reconcile compares tags by content, not by order`() {
        var state = set(Overlay.Empty, "a", OverlayEntry(tags = Pending(listOf("b", "a"))))
        state = reconcile(state, "a", ItemState(tags = listOf("a", "b")))
        assertNull(state.entries["a"])
    }

    @Test
    fun `a pending color label of none matches a truth without a label`() {
        var state = set(Overlay.Empty, "a", OverlayEntry(colorLabel = Pending(null)))
        state = reconcile(state, "a", ItemState(colorLabel = ColorLabel.Red))
        assertEquals(OverlayEntry(colorLabel = Pending(null)), state.entries["a"])
        state = reconcile(state, "a", ItemState(colorLabel = null))
        assertNull(state.entries["a"])
    }

    @Test
    fun `S-23 reconcile returns the same state when nothing matches yet`() {
        val state = set(Overlay.Empty, "a", OverlayEntry(rating = Pending(3)))
        assertSame(state, reconcile(state, "a", null))
        assertSame(state, reconcile(state, "a", ItemState(rating = 1)))
    }

    @Test
    fun `S-23 reconcile is a no-op for an id without a pending overlay`() {
        assertSame(Overlay.Empty, reconcile(Overlay.Empty, "missing", ItemState(rating = 1)))
    }

    @Test
    fun `S-23 reconciling everything without a change returns the same state`() {
        val state = set(Overlay.Empty, "a", OverlayEntry(rating = Pending(3)))
        assertSame(state, state.reconcileAll(mapOf("a" to ItemState(rating = 2), "b" to ItemState(rating = 3))))
    }

    @Test
    fun `clear removes an id regardless of the truth and is a no-op for an unknown id`() {
        val state = set(Overlay.Empty, "a", OverlayEntry(rating = Pending(3)))
        assertNull(reduce(state, OverlayAction.Clear("a")).entries["a"])
        assertSame(state, reduce(state, OverlayAction.Clear("b")))
    }

    @Test
    fun `S-22 the overlay never leaks to another id`() {
        val state = set(Overlay.Empty, "a", OverlayEntry(rating = Pending(5)))
        assertEquals(ItemState(rating = 2), state.display("b", ItemState(rating = 2)))
        assertEquals(ItemState(rating = 5, favorite = true), state.display("a", ItemState(rating = 2, favorite = true)))
    }

    @Test
    fun `S-22b new truth for another id during a swipe neither clears nor moves the overlay`() {
        val state = set(Overlay.Empty, "a", OverlayEntry(rating = Pending(4)))
        val after = state.reconcileAll(mapOf("b" to ItemState(rating = 4)))
        assertSame(state, after)
        assertEquals(ItemState(rating = 4), after.display("b", ItemState(rating = 4)))
        assertEquals(4, after.display("a", null).rating)
        assertNull(after.entries["b"])
    }

    @Test
    fun `display keeps the truth's other fields and overlays a pending none`() {
        val state = set(Overlay.Empty, "a", OverlayEntry(colorLabel = Pending(null), tags = Pending(listOf("x"))))
        val truth = ItemState(rating = 2, colorLabel = ColorLabel.Blue, tags = emptyList(), progress = null)
        assertEquals(ItemState(rating = 2, colorLabel = null, tags = listOf("x")), state.display("a", truth))
    }
}
