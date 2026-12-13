package app.icenux.wpview.view

import app.icenux.wpview.testing.testItems
import org.junit.Test
import kotlin.test.assertEquals

class PreloadTest {
    private val items = testItems(5)

    @Test
    fun `keeps one neighbour on each side`() {
        assertEquals(listOf(-1 to "b", 0 to "c", 1 to "d"), stageSlots(items, 2).map { it.offset to it.item.id })
    }

    @Test
    fun `edges have no missing neighbour`() {
        assertEquals(listOf(0 to "a", 1 to "b"), stageSlots(items, 0).map { it.offset to it.item.id })
        assertEquals(listOf(-1 to "d", 0 to "e"), stageSlots(items, 4).map { it.offset to it.item.id })
    }

    @Test
    fun `index out of range has no slots`() {
        assertEquals(emptyList<StageSlot>(), stageSlots(items, 5))
        assertEquals(emptyList<StageSlot>(), stageSlots(emptyList(), 0))
    }
}
