package app.icenux.wpview.edit

import androidx.compose.ui.geometry.Rect
import app.icenux.wpview.contract.AdjustName
import app.icenux.wpview.contract.CropAspect
import app.icenux.wpview.contract.EditStep
import app.icenux.wpview.contract.FilterName
import app.icenux.wpview.contract.FlipAxis
import java.io.Serializable

/**
 * One step of the editor as it is kept across a configuration change; [toContract] gives the
 * public [EditStep]. Repeating the same kind of step right after itself changes the last step
 * instead of adding one (dragging brightness twice is one `adjust` with the final value).
 */
internal sealed interface Step : Serializable {
    data class Rotate(val deg: Int) : Step
    data object Flip : Step {
        private fun readResolve(): Any = Flip
    }
    data class Straighten(val deg: Int) : Step
    data class Crop(val crop: CropRect, val aspect: CropAspect) : Step
    data class Filter(val name: FilterName, val strength: Int) : Step
    data class Adjust(val name: AdjustName, val value: Int) : Step
    data class Draw(val strokes: Int) : Step

    fun toContract(): EditStep = when (this) {
        is Rotate -> EditStep.Rotate(deg)
        Flip -> EditStep.Flip(FlipAxis.Horizontal)
        is Straighten -> EditStep.Straighten(deg.toFloat())
        is Crop -> EditStep.Crop(Rect(crop.left, crop.top, crop.right, crop.bottom), aspect)
        is Filter -> EditStep.Filter(name, strength)
        is Adjust -> EditStep.Adjust(name, value)
        is Draw -> EditStep.Draw(strokes)
    }
}

/** [steps] with [step] added: the same kind right after itself replaces the last step. */
internal fun appendStep(steps: List<Step>, step: Step): List<Step> {
    val last = steps.lastOrNull()
    val merged: Step? = when {
        last is Step.Rotate && step is Step.Rotate -> {
            val deg = (last.deg + step.deg) % FULL_TURN
            if (deg == 0) return steps.dropLast(1) else Step.Rotate(deg)
        }
        last == Step.Flip && step == Step.Flip -> return steps.dropLast(1)
        last is Step.Straighten && step is Step.Straighten -> step
        last is Step.Crop && step is Step.Crop -> step
        last is Step.Filter && step is Step.Filter -> step
        last is Step.Adjust && step is Step.Adjust && last.name == step.name -> step
        last is Step.Draw && step is Step.Draw -> step
        else -> null
    }
    return if (merged != null) steps.dropLast(1) + merged else steps + step
}

private const val FULL_TURN = 360
