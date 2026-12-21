package app.icenux.wpview.gestures

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max

/** Gesture thresholds from the spec (`ux.md`, Gesta), in px. */
internal data class SwipeThresholds(val tap: Float, val horizontal: Float, val down: Float) {
    companion object {
        /** Tap 8 dp, swipe 60 dp, swipe down 100 dp. */
        fun of(density: Density): SwipeThresholds = with(density) {
            SwipeThresholds(tap = TAP_SLOP.toPx(), horizontal = 60.dp.toPx(), down = 100.dp.toPx())
        }
    }
}

/** Movement under which a press is a tap or a long press. */
internal val TAP_SLOP = 8.dp

internal enum class SwipeAxis { Horizontal, Vertical }

internal enum class SwipeOutcome { Next, Prev, Close, Info, Cancel }

/**
 * The axis locks the first time the finger leaves the tap threshold, so a 1 px tremor at the
 * start does not decide the direction. `null` = still a tap.
 */
internal fun lockAxis(dx: Float, dy: Float, thresholds: SwipeThresholds): SwipeAxis? = when {
    abs(dx) < thresholds.tap && abs(dy) < thresholds.tap -> null
    abs(dx) >= abs(dy) -> SwipeAxis.Horizontal
    else -> SwipeAxis.Vertical
}

/**
 * What a finished one-finger drag means. Down closes, up opens the details when [canInfo]; up never
 * closes. An edge without a neighbour springs back.
 */
internal fun swipeOutcome(
    axis: SwipeAxis,
    dx: Float,
    dy: Float,
    canNext: Boolean,
    canPrev: Boolean,
    thresholds: SwipeThresholds,
    canInfo: Boolean = false,
): SwipeOutcome = when (axis) {
    SwipeAxis.Horizontal -> when {
        dx <= -thresholds.horizontal && canNext -> SwipeOutcome.Next
        dx >= thresholds.horizontal && canPrev -> SwipeOutcome.Prev
        else -> SwipeOutcome.Cancel
    }
    SwipeAxis.Vertical -> when {
        dy >= thresholds.down -> SwipeOutcome.Close
        dy <= -thresholds.down && canInfo -> SwipeOutcome.Info
        else -> SwipeOutcome.Cancel
    }
}

/** Opacity of a photo dragged down: full in place, fading, never under 40 % (R-09). */
internal fun dismissAlpha(offset: Float, downThreshold: Float): Float =
    if (downThreshold <= 0f) 1f else (1f - max(offset, 0f) / (downThreshold * 4f)).coerceIn(MIN_DISMISS_ALPHA, 1f)

private const val MIN_DISMISS_ALPHA = 0.4f

/** Callbacks of a one-finger drag on the stage. */
internal interface SwipeListener {
    /** Whether a drag may start now (not zoomed in, no animation running). */
    fun canStart(): Boolean

    fun onDrag(axis: SwipeAxis, dx: Float, dy: Float)

    fun onEnd(axis: SwipeAxis, dx: Float, dy: Float)

    fun onCancel()
}

/**
 * One-finger swipe on the stage: horizontal navigates, down closes. Taps, double taps and long
 * presses stay with the content below (they end before the axis locks). The gesture is given up
 * as soon as a second finger arrives (pinch belongs to zoom) or the content consumed the move
 * (pan of a zoomed photo).
 */
internal fun Modifier.swipeGestures(thresholds: SwipeThresholds, listener: SwipeListener): Modifier =
    pointerInput(thresholds, listener) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!listener.canStart()) return@awaitEachGesture
            var axis: SwipeAxis? = null
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } > 1) {
                    if (axis != null) listener.onCancel()
                    return@awaitEachGesture
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: run {
                    if (axis != null) listener.onCancel()
                    return@awaitEachGesture
                }
                val delta: Offset = change.position - down.position
                if (!change.pressed) {
                    axis?.let { listener.onEnd(it, delta.x, delta.y) }
                    return@awaitEachGesture
                }
                if (axis == null) {
                    if (change.isConsumed) return@awaitEachGesture
                    axis = lockAxis(delta.x, delta.y, thresholds)
                }
                if (axis != null) {
                    change.consume()
                    listener.onDrag(axis, delta.x, delta.y)
                }
            }
        }
    }
