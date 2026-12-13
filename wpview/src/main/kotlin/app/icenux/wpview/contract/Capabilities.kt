package app.icenux.wpview.contract

/**
 * What the viewer may show. An action without its capability or without its
 * callback is neither shown nor emitted. Everything defaults to `false`.
 *
 * @property rate Rating.
 * @property favorite Favorite toggle.
 * @property tag Tag picker.
 * @property rotate Quick rotate left/right.
 * @property crop Quick crop.
 * @property delete Delete.
 * @property info Info.
 * @property share Share.
 * @property present Slideshow.
 * @property colorLabel Color label.
 * @property edit Photo editor (Edit button).
 * @property restore Restore (trash mode).
 * @property faces Tapping a face box; boxes are drawn even without it.
 * @property videoFrame Saving a frame from a video.
 */
public data class Capabilities(
    val rate: Boolean = false,
    val favorite: Boolean = false,
    val tag: Boolean = false,
    val rotate: Boolean = false,
    val crop: Boolean = false,
    val delete: Boolean = false,
    val info: Boolean = false,
    val share: Boolean = false,
    val present: Boolean = false,
    val colorLabel: Boolean = false,
    val edit: Boolean = false,
    val restore: Boolean = false,
    val faces: Boolean = false,
    val videoFrame: Boolean = false,
)

/**
 * A tag the host offers for assignment.
 *
 * @property label Text shown in the picker; falls back to [id].
 */
public data class TagOption(val id: String, val label: String? = null)

/** Whether more items exist before ([prev]) or after ([next]) the current window. */
public data class HasMore(val prev: Boolean, val next: Boolean)

/** Direction of a request for more items. */
public enum class Direction { Prev, Next }
