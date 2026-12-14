package app.icenux.wpview.edit

import androidx.compose.ui.geometry.Rect
import app.icenux.wpview.contract.AdjustName
import app.icenux.wpview.contract.CropAspect
import app.icenux.wpview.contract.EditStep
import app.icenux.wpview.contract.FilterName
import app.icenux.wpview.contract.FlipAxis
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditHistoryTest {
    @Test
    fun `S-45 fifty-one edits can be undone only fifty times`() {
        val session = EditorSession()
        for (value in 1..51) {
            session.dragAdjustment(value)
            session.dragFinished()
        }
        assertEquals(51, session.edit.adjustments.brightness)
        repeat(50) {
            assertTrue(session.history.canUndo, "undo ${it + 1}")
            session.undo()
        }
        assertFalse(session.history.canUndo)
        assertEquals(1, session.edit.adjustments.brightness)
        repeat(50) { session.redo() }
        assertEquals(51, session.edit.adjustments.brightness)
    }

    @Test
    fun `S-45 dragging a slider is one step however long it takes`() {
        val session = EditorSession()
        session.selectAdjustment(AdjustName.Contrast)
        for (value in 1..40) session.dragAdjustment(value)
        assertFalse(session.history.canUndo)
        session.dragFinished()
        assertEquals(40, session.edit.adjustments.contrast)
        session.undo()
        assertTrue(session.edit.isOriginal)
        assertFalse(session.history.canUndo)
        // Letting go where the drag started is no step at all.
        session.dragAdjustment(10)
        session.dragAdjustment(0)
        session.dragFinished()
        assertFalse(session.history.canUndo)
    }

    @Test
    fun `S-44 the steps follow the order of the edits and repeats of one kind merge`() {
        val session = EditorSession()
        session.imageRatio = 1.5f
        session.setFilter(FilterName.Warm)
        session.dragFilterStrength(60)
        session.dragFilterStrength(40)
        session.dragFinished()
        session.rotate()
        session.rotate()
        session.mirror()
        session.selectAdjustment(AdjustName.Brightness)
        session.dragAdjustment(20)
        session.dragFinished()
        session.selectAdjustment(AdjustName.Contrast)
        session.dragAdjustment(-10)
        session.dragFinished()
        session.dragStraighten(30)
        session.dragFinished()
        session.selectAspect(CropAspect.Square)
        session.draw(StrokePoint(0.5f, 0.5f), first = true)
        session.draw(StrokePoint(0.6f, 0.5f), first = false)
        session.dragFinished()
        assertEquals(
            listOf(
                EditStep.Filter(FilterName.Warm, 40),
                EditStep.Rotate(180),
                EditStep.Flip(FlipAxis.Horizontal),
                EditStep.Adjust(AdjustName.Brightness, 20),
                EditStep.Adjust(AdjustName.Contrast, -10),
                EditStep.Straighten(30f),
                EditStep.Crop(session.edit.crop.let { Rect(it.left, it.top, it.right, it.bottom) }, CropAspect.Square),
                EditStep.Draw(1),
            ),
            session.steps(),
        )
        // Four quarter turns are no turn.
        val turns = EditorSession()
        repeat(4) { turns.rotate() }
        assertEquals(emptyList(), turns.steps())
        assertTrue(turns.edit.isOriginal)
        // Undo takes the step back with the state.
        session.undo()
        assertEquals(EditStep.Crop(session.edit.crop.let { Rect(it.left, it.top, it.right, it.bottom) }, CropAspect.Square), session.steps().last())
        // Reset is a step back to the original.
        session.reset()
        assertTrue(session.edit.isOriginal)
        assertEquals(emptyList(), session.steps())
        session.undo()
        assertFalse(session.edit.isOriginal)
    }

    @Test
    fun `the eraser removes strokes it touches in one step`() {
        val session = EditorSession()
        session.draw(StrokePoint(0.2f, 0.5f), first = true)
        session.draw(StrokePoint(0.8f, 0.5f), first = false)
        session.dragFinished()
        session.selectEraser(true)
        session.draw(StrokePoint(0.5f, 0.51f), first = true)
        session.dragFinished()
        assertTrue(session.edit.strokes.isEmpty())
        session.undo()
        assertEquals(1, session.edit.strokes.size)
    }

    @Test
    fun `an unfinished edit survives being saved and restored`() {
        val session = EditorSession()
        session.selectTab(EditorTab.Adjust)
        session.selectAdjustment(AdjustName.Warmth)
        session.dragAdjustment(35)
        session.dragFinished()
        session.draw(StrokePoint(0.1f, 0.1f), first = true)
        session.dragFinished()
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).use { out -> out.writeObject(session.save()) } }.toByteArray()
        val restored = EditorSession(ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() } as SavedEditor)
        assertEquals(session.history, restored.history)
        assertEquals(EditorTab.Adjust, restored.tab)
        assertEquals(AdjustName.Warmth, restored.adjustment)
        assertEquals(session.steps(), restored.steps())
        restored.undo()
        assertEquals(35, restored.edit.adjustments.warmth)
    }

    @Test
    fun `a huge drawing history is trimmed before it is saved so the state stays small`() {
        val session = EditorSession()
        repeat(30) { stroke ->
            session.draw(StrokePoint(0f, stroke / 30f), first = true)
            for (x in 1..400) session.draw(StrokePoint(x / 400f, stroke / 30f), first = false)
            session.dragFinished()
        }
        val saved = session.save()
        assertEquals(session.edit, saved.history.present)
        assertTrue(saved.history.past.size < session.history.past.size)
    }
}
