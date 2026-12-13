package app.icenux.wpview.edit

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DrawingTest {
    private val red = Brush.COLORS[2]
    private fun stroke(vararg points: Pair<Float, Float>, width: Float = 0.01f) =
        DrawnStroke(points.map { StrokePoint(it.first, it.second) }, red, width)

    @Test
    fun `a stroke grows by points that are far enough apart`() {
        var line = stroke(0.1f to 0.1f)
        line = line.extended(StrokePoint(0.1005f, 0.1f))
        assertEquals(1, line.points.size)
        line = line.extended(StrokePoint(0.2f, 0.1f))
        assertEquals(listOf(StrokePoint(0.1f, 0.1f), StrokePoint(0.2f, 0.1f)), line.points)
    }

    @Test
    fun `the drawing turns and mirrors with the photo`() {
        val line = stroke(0f to 0f, 0.5f to 0.25f)
        assertEquals(listOf(StrokePoint(1f, 0f), StrokePoint(0.75f, 0.5f)), line.rotated().points)
        assertEquals(listOf(StrokePoint(1f, 0f), StrokePoint(0.5f, 0.25f)), line.mirrored().points)
        val state = EditState(strokes = listOf(line))
        assertFalse(state.isOriginal)
        assertEquals(line.rotated(), state.rotated().strokes.single())
        assertEquals(line.mirrored(), state.mirrored().strokes.single())
        val back = state.rotated().rotated().rotated().rotated().strokes.single().points
        back.zip(line.points).forEach { (a, b) ->
            assertEquals(b.x, a.x, 0.0001f)
            assertEquals(b.y, a.y, 0.0001f)
        }
    }

    @Test
    fun `the eraser reaches a stroke along its whole length but not past its ends`() {
        val line = stroke(0.2f to 0.5f, 0.8f to 0.5f)
        assertTrue(line.passesNear(StrokePoint(0.5f, 0.51f), reach = 0.02f))
        assertTrue(line.passesNear(StrokePoint(0.2f, 0.5f), reach = 0.02f))
        assertFalse(line.passesNear(StrokePoint(0.5f, 0.6f), reach = 0.02f))
        assertFalse(line.passesNear(StrokePoint(0.9f, 0.5f), reach = 0.02f))
        assertTrue(stroke(0.2f to 0.5f, 0.8f to 0.5f, width = 0.2f).passesNear(StrokePoint(0.5f, 0.6f), reach = 0.02f))
        assertTrue(stroke(0.3f to 0.3f).passesNear(StrokePoint(0.31f, 0.3f), reach = 0.02f))
        assertFalse(stroke(0.3f to 0.3f).passesNear(StrokePoint(0.4f, 0.3f), reach = 0.02f))
    }

    @Test
    fun `touches are placed on the whole photo even when only the crop is shown`() {
        val full = cropViewRect(IntSize(200, 100), CropRect(0.5f, 0f, 1f, 1f), IntSize(400, 400))
        assertEquals(Rect(-400f, 0f, 400f, 400f), full)
        assertEquals(Rect(0f, 0f, 400f, 400f), CropRect(0.5f, 0f, 1f, 1f).within(full))
        assertEquals(
            fitRect(IntSize(200, 100), IntSize(400, 400)),
            cropViewRect(IntSize(200, 100), CropRect.FULL, IntSize(400, 400)),
        )
        assertEquals(Rect.Zero, cropViewRect(IntSize(200, 100), CropRect.FULL, IntSize(0, 0)))
    }
}
