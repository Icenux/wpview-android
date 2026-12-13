package app.icenux.wpview.contract

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import java.io.File

/**
 * An image produced by an edit: a temporary file in the app's cache directory.
 * Once passed to the host, the file belongs to the host.
 *
 * @property mimeType For example `image/jpeg` or `image/gif`.
 */
public data class EditedImage(val file: File, val mimeType: String)

/** Result of an edit, emitted through `onEdit`. [image] is authoritative. */
public sealed interface EditPatch {
    /** The edited image. */
    public val image: EditedImage

    /** Quick rotate by [deg] (90, 180 or 270) clockwise. The host may ignore [image] and rotate itself. */
    public data class Rotate(val deg: Int, override val image: EditedImage) : EditPatch

    /** Quick crop; [rect] is in pixels of the original. */
    public data class Crop(val rect: IntRect, override val image: EditedImage) : EditPatch

    /** Result of the editor, one per editing session, with [steps] in the order the user made them. */
    public data class Editor(val steps: List<EditStep>, override val image: EditedImage) : EditPatch
}

/** One step the user made in the editor; informational, [EditPatch.image] is authoritative. */
public sealed interface EditStep {
    /** Rotate by [deg] (90, 180 or 270) clockwise. */
    public data class Rotate(val deg: Int) : EditStep

    /** Mirror along [axis]. */
    public data class Flip(val axis: FlipAxis = FlipAxis.Horizontal) : EditStep

    /** Straighten by [deg] in -45..45. */
    public data class Straighten(val deg: Float) : EditStep

    /** Crop to [rect] (fractions 0..1 of the result of the previous steps) with [aspect]. */
    public data class Crop(val rect: Rect, val aspect: CropAspect) : EditStep

    /** Apply filter [name] at [strength] 0..100. */
    public data class Filter(val name: FilterName, val strength: Int) : EditStep

    /** Set adjustment [name] to [value] in -100..100. */
    public data class Adjust(val name: AdjustName, val value: Int) : EditStep

    /** Freehand drawing with [strokes] strokes; the strokes themselves are only in the image. */
    public data class Draw(val strokes: Int) : EditStep
}

/** Mirror axis. */
public enum class FlipAxis { Horizontal }

/** Crop aspect ratio. */
public enum class CropAspect {
    /** Any ratio. */
    Free,

    /** 1:1. */
    Square,

    /** 4:3. */
    FourThree,

    /** 16:9. */
    SixteenNine,

    /** Ratio of the original. */
    Original,
}

/** Editor filter. */
public enum class FilterName { Original, Warm, Cool, Cinema, Bw }

/** Editor adjustment. */
public enum class AdjustName { Brightness, Contrast, Saturation, Warmth, Shadows, Highlights, Sharpness }
