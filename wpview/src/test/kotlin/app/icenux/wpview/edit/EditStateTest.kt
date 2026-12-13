package app.icenux.wpview.edit

import app.icenux.wpview.contract.AdjustName
import app.icenux.wpview.contract.FilterName
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditStateTest {
    private fun assertColor(
        expected: Triple<Float, Float, Float>,
        actual: Triple<Float, Float, Float>,
        tolerance: Float = 0.6f,
    ) {
        val close =
            abs(expected.first - actual.first) <= tolerance && abs(expected.second - actual.second) <= tolerance &&
                abs(expected.third - actual.third) <= tolerance
        assertTrue(close, "expected $expected, got $actual")
    }

    private fun color(state: EditState, red: Float, green: Float, blue: Float) =
        ColorMath.apply(ColorMath.matrixOf(state), red, green, blue)

    @Test
    fun `an untouched photo keeps its colors`() {
        assertTrue(EditState().isOriginal)
        assertColor(Triple(200f, 100f, 50f), color(EditState(), 200f, 100f, 50f))
        val silent = EditState(filter = FilterName.Bw, filterStrength = 0)
        assertTrue(silent.isOriginal)
        assertColor(Triple(200f, 100f, 50f), color(silent, 200f, 100f, 50f))
        assertFalse(EditState(adjustments = Adjustments(brightness = 1)).isOriginal)
        assertFalse(EditState(quarterTurns = 1).isOriginal)
    }

    @Test
    fun `the black and white filter removes color and its strength blends it in`() {
        val (r, g, b) = color(EditState(filter = FilterName.Bw), 200f, 100f, 50f)
        assertEquals(r, g, 0.01f)
        assertEquals(g, b, 0.01f)
        // Jas podle vah barev: 0,2126 · 200 + 0,7152 · 100 + 0,0722 · 50.
        assertEquals(117.65f, r, 0.1f)
        val half = color(EditState(filter = FilterName.Bw, filterStrength = 50), 200f, 100f, 50f)
        assertColor(Triple((200f + 117.65f) / 2, (100f + 117.65f) / 2, (50f + 117.65f) / 2), half)
    }

    @Test
    fun `brightness, contrast, saturation and warmth move colors the expected way`() {
        fun adjusted(adjustments: Adjustments) = color(EditState(adjustments = adjustments), 120f, 120f, 120f)
        assertTrue(adjusted(Adjustments(brightness = 50)).first > 120f)
        assertTrue(adjusted(Adjustments(brightness = -50)).first < 120f)
        assertTrue(color(EditState(adjustments = Adjustments(contrast = 60)), 60f, 60f, 60f).first < 60f)
        assertTrue(color(EditState(adjustments = Adjustments(contrast = 60)), 200f, 200f, 200f).first > 200f)
        val vivid = color(EditState(adjustments = Adjustments(saturation = 80)), 200f, 100f, 50f)
        assertTrue(vivid.first > 200f && vivid.third < 50f)
        val warm = adjusted(Adjustments(warmth = 100))
        assertTrue(warm.first > 120f && warm.third < 120f)
        assertEquals(120f, warm.second, 0.01f)
        val cool = adjusted(Adjustments(warmth = -100))
        assertTrue(cool.first < 120f && cool.third > 120f)
        assertColor(
            Triple(255f, 255f, 255f),
            color(EditState(adjustments = Adjustments(brightness = 100)), 250f, 250f, 250f),
        )
    }

    @Test
    fun `the filter comes first and the adjustments work on its result`() {
        val toned = color(EditState(filter = FilterName.Bw, adjustments = Adjustments(warmth = 100)), 200f, 100f, 50f)
        assertTrue(toned.first > toned.second && toned.second > toned.third)
        val first = ColorMath.saturation(0.5f)
        val second = ColorMath.brightness(20f)
        val (r, g, b) = ColorMath.apply(first, 200f, 100f, 50f)
        assertColor(
            ColorMath.apply(second, r, g, b),
            ColorMath.apply(ColorMath.concat(first, second), 200f, 100f, 50f),
            0.01f,
        )
    }

    @Test
    fun `turning goes round and mirroring follows what is on screen`() {
        var state = EditState()
        repeat(4) { state = state.rotated() }
        assertEquals(EditState(), state)
        assertEquals(EditState(flipped = true), EditState().mirrored())
        assertEquals(EditState(), EditState().mirrored().mirrored())
        val sideways = EditState(quarterTurns = 1)
        assertEquals(EditState(quarterTurns = 3, flipped = true), sideways.mirrored())
        assertEquals(sideways, sideways.mirrored().mirrored())
    }

    @Test
    fun `values out of range are refused or clamped`() {
        assertFailsWith<IllegalArgumentException> { Adjustments(brightness = 101) }
        assertFailsWith<IllegalArgumentException> { EditState(quarterTurns = 4) }
        assertFailsWith<IllegalArgumentException> { EditState(filterStrength = 101) }
        assertEquals(Adjustments(contrast = 100), Adjustments().with(AdjustName.Contrast, 250))
        assertEquals(-100, Adjustments().with(AdjustName.Warmth, -500).valueOf(AdjustName.Warmth))
        assertEquals(30, Adjustments(saturation = 30).valueOf(AdjustName.Saturation))
    }

    @Test
    fun `every step can be undone and redone and a new step drops what could be redone`() {
        val bright = EditState(adjustments = Adjustments(brightness = 20))
        val turned = bright.rotated()
        var history = EditHistory().push(bright).push(turned)
        assertTrue(history.canUndo && !history.canRedo)
        history = history.undo()
        assertEquals(bright, history.present)
        assertTrue(history.canRedo)
        assertEquals(turned, history.redo().present)
        history = history.undo()
        assertEquals(EditState(), history.present)
        assertFalse(history.canUndo)
        assertEquals(history, history.undo())

        val other = EditState(filter = FilterName.Warm)
        history = history.push(other)
        assertFalse(history.canRedo)
        assertEquals(history, history.redo())
        assertEquals(history, history.push(other))
    }

    @Test
    fun `dragging a slider previews without adding steps`() {
        var history = EditHistory()
        val start = history.present
        (1..30).forEach { history = history.preview(start.copy(adjustments = Adjustments(contrast = it))) }
        assertFalse(history.canUndo)
        assertEquals(30, history.present.adjustments.contrast)
        history = history.copy(present = start).push(EditState(adjustments = Adjustments(contrast = 30)))
        assertEquals(start, history.undo().present)
    }

    @Test
    fun `straightening zooms just enough to leave no empty corners`() {
        assertEquals(1f, straightenScale(0, 1.5f))
        assertEquals(1.4142f, straightenScale(45, 1f), 0.001f)
        assertEquals(straightenScale(10, 1.5f), straightenScale(-10, 1.5f))
        assertEquals(straightenScale(10, 1.5f), straightenScale(10, 1f / 1.5f))
        assertTrue(straightenScale(10, 1.5f) > straightenScale(5, 1.5f))
    }

    @Test
    fun `straightening is an edit that mirrors with the photo and carries the drawing along`() {
        val tilted = EditState().straightened(12, ratio = 1.5f)
        assertEquals(12, tilted.straighten)
        assertFalse(tilted.isOriginal)
        assertEquals(-12, tilted.mirrored().straighten)
        assertEquals(12, tilted.rotated().straighten)
        assertEquals(45, EditState().straightened(80, 1.5f).straighten)

        val stroke = DrawnStroke(listOf(StrokePoint(0.5f, 0.5f), StrokePoint(0.75f, 0.5f)), color = 0, width = 0.01f)
        val drawn = EditState(strokes = listOf(stroke))
        val moved = drawn.straightened(20, 1.5f).strokes.single()
        assertEquals(0.5f, moved.points[0].x, 0.0001f)
        assertEquals(0.5f, moved.points[0].y, 0.0001f)
        assertTrue(moved.points[1].y > 0.5f)
        assertTrue(moved.width > stroke.width)
        val back = drawn.straightened(20, 1.5f).straightened(0, 1.5f).strokes.single()
        assertEquals(0.75f, back.points[1].x, 0.0005f)
        assertEquals(0.5f, back.points[1].y, 0.0005f)
        assertEquals(stroke.width, back.width, 0.00001f)
    }
}
