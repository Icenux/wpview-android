package app.icenux.wpview.edit

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * Dragging the crop frame over a photo of [imageSize] fitted into the element: a corner resizes
 * the crop, the inside moves it (`ux.md`, Crop). Every move goes to [onCrop]; [onEnd] closes the
 * drag (one edit step).
 *
 * @param ratio Width to height in fractions the crop keeps; `null` = free.
 */
@Composable
internal fun Modifier.cropGestures(
    imageSize: IntSize,
    crop: CropRect,
    ratio: () -> Float?,
    onCrop: (CropRect) -> Unit,
    onEnd: () -> Unit,
): Modifier {
    val current by rememberUpdatedState(crop)
    val size by rememberUpdatedState(imageSize)
    val move by rememberUpdatedState(onCrop)
    val end by rememberUpdatedState(onEnd)
    val keep by rememberUpdatedState(ratio)
    val reach = with(LocalDensity.current) { HandleReach.toPx() }
    return pointerInput(Unit) {
        // What the user grabbed: a corner, the inside of the crop or nothing.
        var corner: CropRect.Corner? = null
        var moving = false
        // The crop as dragged so far; events may come faster than the state is recomposed.
        var live = current
        detectDragGestures(
            onDragStart = { touch ->
                live = current
                val box = live.within(fitRect(size, this.size))
                corner = CropRect.Corner.entries
                    .map { it to (box.cornerOf(it) - touch).getDistance() }
                    .filter { it.second <= reach }
                    .minByOrNull { it.second }?.first
                moving = corner == null && box.contains(touch)
            },
            onDrag = { change, drag ->
                val frame = fitRect(size, this.size)
                if (frame.width > 0f && frame.height > 0f) {
                    val dx = drag.x / frame.width
                    val dy = drag.y / frame.height
                    val grabbed = corner
                    val next = when {
                        grabbed != null -> live.resized(grabbed, dx, dy, keep())
                        moving -> live.moved(dx, dy)
                        else -> null
                    }
                    if (next != null) {
                        live = next
                        move(next)
                    }
                }
                change.consume()
            },
            onDragEnd = { end() },
            onDragCancel = { end() },
        )
    }
}

/**
 * Draws the crop frame over the photo lying in [frame]: what falls out is dimmed, the crop has a
 * line, a grid of thirds and corner handles.
 */
internal fun DrawScope.drawCropFrame(frame: Rect, crop: CropRect, shade: Color, line: Color) {
    val box = crop.within(frame)
    val stroke = 1.dp.toPx()
    drawRect(shade, frame.topLeft, Size(frame.width, box.top - frame.top))
    drawRect(shade, Offset(frame.left, box.bottom), Size(frame.width, frame.bottom - box.bottom))
    drawRect(shade, Offset(frame.left, box.top), Size(box.left - frame.left, box.height))
    drawRect(shade, Offset(box.right, box.top), Size(frame.right - box.right, box.height))
    drawRect(line, box.topLeft, box.size, style = Stroke(stroke))
    for (third in 1..2) {
        val x = box.left + box.width * third / THIRDS
        val y = box.top + box.height * third / THIRDS
        drawLine(line.copy(alpha = GRID_ALPHA), Offset(x, box.top), Offset(x, box.bottom), stroke)
        drawLine(line.copy(alpha = GRID_ALPHA), Offset(box.left, y), Offset(box.right, y), stroke)
    }
    val thick = stroke * HANDLE_THICKNESS
    val length = HandleLength.toPx()
    for (corner in CropRect.Corner.entries) {
        val at = box.cornerOf(corner)
        drawLine(line, at, Offset(at.x + if (corner.isLeft) length else -length, at.y), thick)
        drawLine(line, at, Offset(at.x, at.y + if (corner.isTop) length else -length), thick)
    }
}

private val HandleReach = 36.dp
private val HandleLength = 20.dp
private const val HANDLE_THICKNESS = 4f
private const val THIRDS = 3
private const val GRID_ALPHA = 0.5f
internal const val SHADE_ALPHA = 0.65f
