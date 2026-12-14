package app.icenux.wpview.data

import app.icenux.wpview.contract.Direction
import app.icenux.wpview.contract.HasMore
import org.junit.Test
import kotlin.test.assertEquals

/** Port of the web viewer's window tests (`useWindow`). */
class WindowTest {
    private val both = HasMore(prev = true, next = true)

    @Test
    fun `S-03 requests prev when index is within threshold of the start`() {
        val requests = EdgeRequests(threshold = 2)
        assertEquals(listOf(Direction.Prev), requests.check(index = 0, size = 10, hasMore = both))
    }

    @Test
    fun `S-03 requests next when index is within threshold of the end`() {
        val requests = EdgeRequests(threshold = 2)
        assertEquals(listOf(Direction.Next), requests.check(index = 9, size = 10, hasMore = both))
    }

    @Test
    fun `S-03 does not request in a direction where hasMore is false`() {
        val requests = EdgeRequests(threshold = 2)
        assertEquals(emptyList<Direction>(), requests.check(index = 0, size = 10, hasMore = HasMore(prev = false, next = true)))
    }

    @Test
    fun `S-03 does not re-request for the same index`() {
        val requests = EdgeRequests(threshold = 2)
        assertEquals(listOf(Direction.Prev), requests.check(index = 0, size = 10, hasMore = both))
        assertEquals(emptyList<Direction>(), requests.check(index = 0, size = 10, hasMore = both))
        assertEquals(listOf(Direction.Prev), requests.check(index = 1, size = 10, hasMore = both))
    }

    @Test
    fun `does nothing away from the edges`() {
        val requests = EdgeRequests(threshold = 2)
        assertEquals(emptyList<Direction>(), requests.check(index = 5, size = 10, hasMore = both))
    }

    @Test
    fun `small window asks both ways`() {
        val requests = EdgeRequests(threshold = 2)
        assertEquals(listOf(Direction.Prev, Direction.Next), requests.check(index = 1, size = 3, hasMore = both))
    }

    @Test
    fun `empty window asks nothing`() {
        val requests = EdgeRequests(threshold = 2)
        assertEquals(emptyList<Direction>(), requests.check(index = 0, size = 0, hasMore = both))
    }
}
