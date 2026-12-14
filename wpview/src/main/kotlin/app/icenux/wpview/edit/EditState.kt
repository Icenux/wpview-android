package app.icenux.wpview.edit

import app.icenux.wpview.contract.AdjustName
import app.icenux.wpview.contract.FilterName
import java.io.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Color adjustments, each in [RANGE]; zero means unchanged. Ported from the Android gallery
 * client's editor.
 *
 * @property warmth Positive adds warm tones, negative cold ones.
 * @property shadows Positive lifts dark tones, negative darkens them.
 * @property highlights Positive brightens light tones, negative dims them.
 * @property sharpness Positive sharpens, negative softens.
 */
internal data class Adjustments(
    val brightness: Int = 0,
    val contrast: Int = 0,
    val saturation: Int = 0,
    val warmth: Int = 0,
    val shadows: Int = 0,
    val highlights: Int = 0,
    val sharpness: Int = 0,
) : Serializable {
    init {
        require(listOf(brightness, contrast, saturation, warmth, shadows, highlights, sharpness).all { it in RANGE }) {
            "adjustment out of range"
        }
    }

    companion object {
        private const val serialVersionUID = 1L
        val RANGE = -100..100
    }
}

/** The value of one adjustment. */
internal fun Adjustments.valueOf(adjustment: AdjustName): Int = when (adjustment) {
    AdjustName.Brightness -> brightness
    AdjustName.Contrast -> contrast
    AdjustName.Saturation -> saturation
    AdjustName.Warmth -> warmth
    AdjustName.Shadows -> shadows
    AdjustName.Highlights -> highlights
    AdjustName.Sharpness -> sharpness
}

/** The adjustments with one value changed; a value out of range is clamped. */
internal fun Adjustments.with(adjustment: AdjustName, value: Int): Adjustments {
    val clamped = value.coerceIn(Adjustments.RANGE)
    return when (adjustment) {
        AdjustName.Brightness -> copy(brightness = clamped)
        AdjustName.Contrast -> copy(contrast = clamped)
        AdjustName.Saturation -> copy(saturation = clamped)
        AdjustName.Warmth -> copy(warmth = clamped)
        AdjustName.Shadows -> copy(shadows = clamped)
        AdjustName.Highlights -> copy(highlights = clamped)
        AdjustName.Sharpness -> copy(sharpness = clamped)
    }
}

/**
 * Everything the editor did to the photo.
 *
 * @property quarterTurns Clockwise turns in quarters, 0 to 3.
 * @property flipped Horizontal mirror, made before turning.
 * @property filterStrength Strength of the filter in percent, 0 to 100.
 * @property crop Crop of the photo after mirroring and turning.
 * @property strokes Strokes drawn into the photo, oldest first; drawn over the color edits.
 * @property straighten Clockwise tilt in degrees in [STRAIGHTEN_RANGE]; the photo grows just
 *   enough to leave no empty corners.
 * @property steps What the user did, in order (`EditPatch.Editor.steps`); informational.
 */
internal data class EditState(
    val quarterTurns: Int = 0,
    val flipped: Boolean = false,
    val filter: FilterName = FilterName.Original,
    val filterStrength: Int = FULL_STRENGTH,
    val adjustments: Adjustments = Adjustments(),
    val crop: CropRect = CropRect.FULL,
    val strokes: List<DrawnStroke> = emptyList(),
    val straighten: Int = 0,
    val steps: List<Step> = emptyList(),
) : Serializable {
    init {
        require(quarterTurns in 0 until TURNS) { "quarterTurns out of range" }
        require(straighten in STRAIGHTEN_RANGE) { "straighten out of range" }
        require(filterStrength in 0..FULL_STRENGTH) { "filterStrength out of range" }
    }

    /** The photo is unchanged. A filter's strength without a filter changes nothing. */
    val isOriginal: Boolean
        get() = quarterTurns == 0 && !flipped && straighten == 0 && crop.isFull && strokes.isEmpty() &&
            adjustments == Adjustments() &&
            (filter == FilterName.Original || filterStrength == 0)

    /** Turns a quarter clockwise; the crop and the drawing turn with the photo. */
    fun rotated(): EditState = copy(
        quarterTurns = (quarterTurns + 1) % TURNS,
        crop = crop.rotated(),
        strokes = strokes.map { it.rotated() },
    )

    /**
     * Mirrors horizontally the way the user sees the photo now. For a photo turned on its side
     * that is a mirror before turning plus half a turn.
     */
    fun mirrored(): EditState {
        val turns = if (quarterTurns % 2 == 0) quarterTurns else (quarterTurns + 2) % TURNS
        return copy(
            flipped = !flipped,
            quarterTurns = turns,
            crop = crop.mirrored(),
            strokes = strokes.map { it.mirrored() },
            // A mirror reverses the tilt.
            straighten = -straighten,
        )
    }

    /**
     * Sets the tilt. The drawing turns and grows with the photo so it stays in place.
     *
     * @param ratio Width to height of the photo as it is seen (after the quarter turns).
     */
    fun straightened(degrees: Int, ratio: Float): EditState {
        val target = degrees.coerceIn(STRAIGHTEN_RANGE)
        if (target == straighten) return this
        val zoom = straightenScale(target, ratio) / straightenScale(straighten, ratio)
        return copy(
            straighten = target,
            strokes = strokes.map { it.tilted(target - straighten, zoom, ratio) },
        )
    }

    companion object {
        private const val serialVersionUID = 1L
        const val FULL_STRENGTH = 100
        const val TURNS = 4
        val STRAIGHTEN_RANGE = -45..45
    }
}

/**
 * How much the photo has to grow to fill its rect without empty corners after tilting by
 * [degrees] (S-48).
 *
 * @param ratio Width to height of the photo.
 */
internal fun straightenScale(degrees: Int, ratio: Float): Float {
    val angle = Math.toRadians(abs(degrees).toDouble())
    val longer = maxOf(ratio, 1f / ratio)
    return (cos(angle) + longer * sin(angle)).toFloat()
}

/**
 * Edit steps with undo and redo (F-67): at most [MAX_STEPS] steps back.
 *
 * @property present The state that is shown.
 */
internal data class EditHistory(
    val past: List<EditState> = emptyList(),
    val present: EditState = EditState(),
    val future: List<EditState> = emptyList(),
) : Serializable {
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** Records a new step; what could be redone is gone. The same state is not a step. */
    fun push(state: EditState): EditHistory =
        if (state == present) this else EditHistory((past + present).takeLast(MAX_STEPS), state)

    /**
     * Replaces the shown state without a new step: a change while a slider is dragged. The step
     * is recorded by [push] once the slider is let go.
     */
    fun preview(state: EditState): EditHistory = copy(present = state)

    fun undo(): EditHistory =
        if (canUndo) EditHistory(past.dropLast(1), past.last(), listOf(present) + future) else this

    fun redo(): EditHistory = if (canRedo) EditHistory(past + present, future.first(), future.drop(1)) else this

    companion object {
        private const val serialVersionUID = 1L
        const val MAX_STEPS = 50
    }
}
