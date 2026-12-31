package app.icenux.wpview.contract

import androidx.compose.ui.geometry.Offset

/**
 * Intents the viewer emits. The viewer never performs them; the host owns the policy.
 * A `null` callback hides the matching action.
 *
 * @property onIndexChange Proposed new index (swipe, arrow, photobar, slideshow).
 * @property onRate Rating 0–5 for an item.
 * @property onFavorite Favorite toggled to the given value.
 * @property onTagToggle Tag added or removed.
 * @property onEdit Result of a quick rotate, quick crop or the editor.
 * @property onDelete Delete requested; the host confirms.
 * @property onInfoOpen Info tapped, the I key, or the photo swiped up.
 * @property onShare Share tapped.
 * @property onContextMenu Long press or right click, with the position in screen px.
 * @property onRequestMore The edge of the window was reached.
 * @property onClose Close button, swipe down, back, or the last item disappeared.
 * @property onSettingsChange New settings from the settings panel.
 * @property onSettingsOpenChange Settings panel opened or closed.
 * @property onColorLabel Color label set; `null` = none.
 * @property onRestore Restore requested in trash mode.
 * @property onFaceTap Face box tapped, with the position in screen px.
 * @property onShowFacesChange Face boxes shown or hidden.
 * @property onVideoFrame A video frame saved as JPEG at the given position (needs capability `videoFrame`).
 * @property onPictureInPictureRequest The viewer asks the activity to enter picture-in-picture: `auto = false`
 *   after a tap on the button, `true` when the user leaves the app while a video plays with
 *   `Settings.autoPictureInPicture`. Without it the button is hidden.
 * @property onEditRequest Edit tapped (needs capability `edit`), for a host with its own editor: when set,
 *   it is called instead of opening the built-in editor and `onEdit` is not needed for the button.
 *   `null` = the built-in editor. Quick rotate and quick crop still arrive in [onEdit].
 */
public class wpviewCallbacks(
    public val onIndexChange: (Int) -> Unit,
    public val onRate: ((id: String, value: Int) -> Unit)? = null,
    public val onFavorite: ((id: String, next: Boolean) -> Unit)? = null,
    public val onTagToggle: ((id: String, tagId: String) -> Unit)? = null,
    public val onEdit: ((id: String, patch: EditPatch) -> Unit)? = null,
    public val onDelete: ((id: String) -> Unit)? = null,
    public val onInfoOpen: ((id: String) -> Unit)? = null,
    public val onShare: ((id: String) -> Unit)? = null,
    public val onContextMenu: ((id: String, at: Offset) -> Unit)? = null,
    public val onRequestMore: ((dir: Direction) -> Unit)? = null,
    public val onClose: (() -> Unit)? = null,
    public val onSettingsChange: ((Settings) -> Unit)? = null,
    public val onSettingsOpenChange: ((Boolean) -> Unit)? = null,
    public val onColorLabel: ((id: String, label: ColorLabel?) -> Unit)? = null,
    public val onRestore: ((id: String) -> Unit)? = null,
    public val onFaceTap: ((id: String, faceId: String, at: Offset) -> Unit)? = null,
    public val onShowFacesChange: ((Boolean) -> Unit)? = null,
    public val onVideoFrame: ((id: String, image: EditedImage, positionMs: Long) -> Unit)? = null,
    public val onPictureInPictureRequest: ((auto: Boolean) -> Unit)? = null,
    public val onEditRequest: ((id: String) -> Unit)? = null,
)
