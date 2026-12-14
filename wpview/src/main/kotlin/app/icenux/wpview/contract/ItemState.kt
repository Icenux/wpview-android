package app.icenux.wpview.contract

/**
 * The host's current truth about one item. Optimistic changes made in the viewer
 * are dropped once a new value for the same id arrives.
 *
 * @property rating Rating 0–5.
 * @property tags Assigned tag ids.
 * @property favorite Whether the item is a favorite.
 * @property colorLabel Color label, `null` for none.
 * @property faces Face boxes drawn over the photo.
 * @property progress Preparation or download progress of the file.
 */
public data class ItemState(
    val rating: Int? = null,
    val tags: List<String>? = null,
    val favorite: Boolean? = null,
    val colorLabel: ColorLabel? = null,
    val faces: List<FaceBox>? = null,
    val progress: Progress? = null,
)

/** Color label of an item. */
public enum class ColorLabel { Red, Yellow, Green, Blue, Purple }

/**
 * A face box; coordinates are fractions 0..1 of the photo.
 *
 * @property id Face identifier passed back in `onFaceTap`.
 * @property name Person's name, if known.
 */
public data class FaceBox(
    val id: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val name: String? = null,
)

/** Progress of preparing or downloading an item's file. */
public sealed interface Progress {
    /** Known progress; [fraction] is 0..1. */
    public data class Determinate(val fraction: Float) : Progress

    /** Progress of unknown length. */
    public data object Indeterminate : Progress
}
