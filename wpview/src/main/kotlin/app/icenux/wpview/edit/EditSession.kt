package app.icenux.wpview.edit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.icenux.wpview.contract.AdjustName
import app.icenux.wpview.contract.CropAspect
import app.icenux.wpview.contract.EditStep
import app.icenux.wpview.contract.FilterName
import java.io.Serializable

/** A tab of the editor, in the order of `ux.md`. */
internal enum class EditorTab { Crop, Filters, Adjust, Draw }

/** What survives a configuration change of an open editor (Review Focus 3). */
internal data class SavedEditor(
    val history: EditHistory = EditHistory(),
    val tab: EditorTab = EditorTab.Filters,
    val adjustment: AdjustName = AdjustName.Brightness,
    val aspect: CropAspect = CropAspect.Free,
    val brush: Brush = Brush(),
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}

/**
 * The editor's state and what the user can do in it; the port of the Android gallery client's
 * editor view model without loading and saving (those live in [EditorScreen]). Every change is a
 * step of [history]; a drag (slider, crop frame, stroke) is one step once it ends (F-67, S-45).
 * Each step also records a [Step] for `EditPatch.Editor.steps` (S-44).
 */
internal class EditorSession(saved: SavedEditor = SavedEditor()) {
    var history by mutableStateOf(saved.history)
        private set
    var tab by mutableStateOf(saved.tab)
        private set
    var adjustment by mutableStateOf(saved.adjustment)
        private set
    var aspect by mutableStateOf(saved.aspect)
        private set
    var brush by mutableStateOf(saved.brush)
        private set

    /** Width to height of the photo before turning; set once the preview is loaded. */
    var imageRatio: Float = 1f

    /** The state before a drag began and how its result is described; one step once it ends. */
    private var dragStart: EditState? = null
    private var dragStep: ((EditState) -> Step)? = null

    val edit: EditState get() = history.present

    /** The steps of the edit as shown, for `EditPatch.Editor`. */
    fun steps(): List<EditStep> = edit.steps.map(Step::toContract)

    /** The state to keep across a configuration change; a very long drawing history is cut short. */
    fun save(): SavedEditor {
        var kept = history
        while (kept.past.isNotEmpty() && kept.points() > MAX_SAVED_POINTS) {
            kept = kept.copy(past = kept.past.drop(1))
        }
        if (kept.points() > MAX_SAVED_POINTS) kept = EditHistory(present = kept.present)
        return SavedEditor(kept, tab, adjustment, aspect, brush)
    }

    fun selectTab(tab: EditorTab) {
        this.tab = tab
    }

    fun selectAdjustment(adjustment: AdjustName) {
        this.adjustment = adjustment
    }

    /** Picks a filter; its strength goes back to full. */
    fun setFilter(filter: FilterName) =
        step(Step.Filter(filter, EditState.FULL_STRENGTH)) { it.copy(filter = filter, filterStrength = EditState.FULL_STRENGTH) }

    /** Filter strength while dragging; [dragFinished] records the step. */
    fun dragFilterStrength(strength: Int) =
        drag({ Step.Filter(it.filter, it.filterStrength) }) { it.copy(filterStrength = strength.coerceIn(0, EditState.FULL_STRENGTH)) }

    /** The selected adjustment while dragging; [dragFinished] records the step. */
    fun dragAdjustment(value: Int) {
        val adjustment = adjustment
        drag({ Step.Adjust(adjustment, it.adjustments.valueOf(adjustment)) }) {
            it.copy(adjustments = it.adjustments.with(adjustment, value))
        }
    }

    /** Straightening while dragging; [dragFinished] records the step. */
    fun dragStraighten(degrees: Int) {
        val ratio = shownRatio()
        drag({ Step.Straighten(it.straighten) }) { it.straightened(degrees, ratio) }
    }

    /** The crop while dragging its frame; [dragFinished] records the step. */
    fun dragCrop(crop: CropRect) {
        val aspect = aspect
        drag({ Step.Crop(it.crop, aspect) }) { it.copy(crop = crop) }
    }

    /** The user let go: the whole drag is one step; ending where it began is none. */
    fun dragFinished() {
        val start = dragStart ?: return
        val describe = dragStep ?: return
        dragStart = null
        dragStep = null
        val end = history.present
        history = if (end.copy(steps = start.steps) == start) {
            history.copy(present = start)
        } else {
            history.copy(present = start).push(end.copy(steps = appendStep(start.steps, describe(end))))
        }
    }

    /**
     * Picks the crop's aspect and sets the largest such crop in the middle of the photo. Free
     * keeps the crop as it is.
     */
    fun selectAspect(aspect: CropAspect) {
        this.aspect = aspect
        val ratio = aspect.normalized(shownRatio()) ?: return
        val crop = CropRect.centered(ratio)
        step(Step.Crop(crop, aspect)) { it.copy(crop = crop) }
    }

    /** Width to height in fractions the crop keeps while dragged; `null` = free. */
    fun cropRatio(): Float? = aspect.normalized(shownRatio())

    /** Width to height of the photo as it is seen now (after turning). */
    private fun shownRatio(): Float = if (edit.quarterTurns % 2 == 1) 1f / imageRatio else imageRatio

    fun selectBrushColor(color: Int) {
        brush = brush.copy(color = color, erasing = false)
    }

    fun selectBrushWidth(width: Float) {
        brush = brush.copy(width = width, erasing = false)
    }

    /** The eraser removes whole strokes it touches. */
    fun selectEraser(erasing: Boolean) {
        brush = brush.copy(erasing = erasing)
    }

    /**
     * A finger touched or crossed [point] while drawing: the brush starts or extends a stroke, the
     * eraser removes strokes in reach. A whole touch is one step, recorded by [dragFinished].
     *
     * @param first Start of the touch.
     */
    fun draw(point: StrokePoint, first: Boolean) {
        val brush = brush
        drag({ Step.Draw(it.strokes.size) }) { edit ->
            when {
                brush.erasing -> edit.copy(strokes = edit.strokes.filterNot { it.passesNear(point, Brush.ERASER_REACH) })
                first || edit.strokes.isEmpty() -> edit.copy(strokes = edit.strokes + DrawnStroke(listOf(point), brush.color, brush.width))
                else -> edit.copy(strokes = edit.strokes.dropLast(1) + edit.strokes.last().extended(point))
            }
        }
    }

    fun rotate() = step(Step.Rotate(QUARTER)) { it.rotated() }

    fun mirror() = step(Step.Flip) { it.mirrored() }

    fun undo() {
        dragStart = null
        history = history.undo()
    }

    fun redo() {
        dragStart = null
        history = history.redo()
    }

    /** Back to the original photo; it can be undone like any other step. */
    fun reset() {
        aspect = CropAspect.Free
        dragStart = null
        history = history.push(EditState())
    }

    private fun step(record: Step, change: (EditState) -> EditState) {
        dragStart = null
        val present = history.present
        history = history.push(change(present).copy(steps = appendStep(present.steps, record)))
    }

    private fun drag(describe: (EditState) -> Step, change: (EditState) -> EditState) {
        if (dragStart == null) {
            dragStart = history.present
            dragStep = describe
        }
        history = history.preview(change(history.present))
    }

    private companion object {
        const val QUARTER = 90

        /** Most stroke points kept over all saved states: well under the 1 MB limit of saved state. */
        const val MAX_SAVED_POINTS = 20_000
    }
}

private fun EditHistory.points(): Int = (past + present + future).sumOf { state -> state.strokes.sumOf { it.points.size } }
