package app.icenux.wpview.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import app.icenux.wpview.contract.Direction
import app.icenux.wpview.contract.HasMore

/** How close to the edge of the window (in items) the viewer asks for more. */
internal const val WINDOW_EDGE_THRESHOLD = 2

/**
 * `items` is only a window around `index`. Near its edge the viewer asks the host for more,
 * at most once per index and direction, so recompositions without a move do not repeat it.
 */
internal class EdgeRequests(private val threshold: Int = WINDOW_EDGE_THRESHOLD) {
    private var prevAt: Int? = null
    private var nextAt: Int? = null

    /** Directions to request now for [index] in a window of [size] items. */
    fun check(index: Int, size: Int, hasMore: HasMore): List<Direction> {
        if (size == 0) return emptyList()
        val result = mutableListOf<Direction>()
        if (index <= threshold && hasMore.prev && prevAt != index) {
            prevAt = index
            result += Direction.Prev
        }
        if (index >= size - 1 - threshold && hasMore.next && nextAt != index) {
            nextAt = index
            result += Direction.Next
        }
        return result
    }
}

/** Calls [onRequestMore] when [index] gets near an edge of the window (S-03). */
@Composable
internal fun RequestMoreEffect(index: Int, size: Int, hasMore: HasMore, onRequestMore: ((Direction) -> Unit)?) {
    val requests = remember { EdgeRequests() }
    val callback by rememberUpdatedState(onRequestMore)
    LaunchedEffect(index, size, hasMore, onRequestMore != null) {
        val request = callback ?: return@LaunchedEffect
        requests.check(index, size, hasMore).forEach(request)
    }
}
