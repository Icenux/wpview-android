package app.icenux.wpview.video

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import app.icenux.wpview.gestures.SwipeAxis
import app.icenux.wpview.gestures.SwipeThresholds
import app.icenux.wpview.gestures.lockAxis

/** What a vertical drag on the video changes (F-87, F-88). */
internal enum class Adjustment { Brightness, Volume }

/** Callbacks of a vertical drag on the video. */
internal interface AdjustListener {
    /** What a drag starting on the left (or right) half changes; `null` = the drag stays a swipe. */
    fun adjustmentFor(leftHalf: Boolean): Adjustment?

    /** The drag took over; returns the level 0..1 at the start. */
    fun onStart(adjustment: Adjustment): Float

    fun onLevel(adjustment: Adjustment, level: Float)

    fun onEnd()
}

/**
 * Taps on the video (`ux.md`, Gesta u videa): a tap toggles the controls and the chrome, a double
 * tap seeks by the half it hit (R-08, left back, right forward), a long press opens the context
 * menu. Without [onDoubleTap] a tap reacts at once instead of waiting for a second one.
 */
internal fun Modifier.videoTaps(
    key: Any,
    onTap: () -> Unit,
    onDoubleTap: ((forward: Boolean) -> Unit)?,
    onLongPress: ((Offset) -> Unit)?,
): Modifier = pointerInput(key, onDoubleTap != null, onLongPress != null) {
    detectTapGestures(
        onTap = { onTap() },
        onDoubleTap = onDoubleTap?.let { seek -> { at -> seek(at.x > size.width / 2f) } },
        onLongPress = onLongPress,
    )
}

/**
 * Vertical drag on the video: the left half changes the brightness, the right half the volume
 * (`ux.md`, Video). The axis is decided like the stage's swipe, at the tap threshold; a vertical
 * drag on a half with its gesture on is taken here and never reaches the stage, so it does not
 * close the viewer (S-18). A horizontal drag, or a half with its gesture off, is left to the stage.
 */
internal fun Modifier.verticalAdjust(thresholds: SwipeThresholds, listener: AdjustListener): Modifier =
    pointerInput(thresholds, listener) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val adjustment = listener.adjustmentFor(leftHalf = down.position.x < size.width / 2f) ?: return@awaitEachGesture
            var start: Float? = null
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || event.changes.count { it.pressed } > 1 || !change.pressed) {
                    if (start != null) listener.onEnd()
                    return@awaitEachGesture
                }
                val delta: Offset = change.position - down.position
                if (start == null) {
                    if (change.isConsumed) return@awaitEachGesture
                    when (lockAxis(delta.x, delta.y, thresholds)) {
                        null -> continue
                        SwipeAxis.Horizontal -> return@awaitEachGesture
                        SwipeAxis.Vertical -> start = listener.onStart(adjustment)
                    }
                }
                change.consume()
                listener.onLevel(adjustment, adjustLevel(start, delta.y, size.height.toFloat()))
            }
        }
    }
