package app.icenux.wpview.actions

import androidx.compose.ui.geometry.Offset
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.ColorLabel
import app.icenux.wpview.contract.EditPatch
import app.icenux.wpview.contract.EditedImage
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.wpviewCallbacks

/** Actions the viewer offers; each is gated by a capability and (except the slideshow) a callback. */
internal enum class Action {
    Rate,
    Favorite,
    ColorLabel,
    Tags,
    RotateLeft,
    RotateRight,
    Crop,
    Edit,
    Info,
    Share,
    Delete,
    Restore,
    Slideshow,
    FaceTap,
    VideoFrame,
    PictureInPicture,
}

/**
 * The capability gate, the single choke point (port of the web registry): an action is enabled
 * only with its capability **and** its callback (S-30). The slideshow is internal UI and needs
 * only its capability; picture-in-picture has no capability and needs only its callback (`api.md`).
 */
internal fun isEnabled(action: Action, capabilities: Capabilities, callbacks: wpviewCallbacks): Boolean = when (action) {
    Action.Rate -> capabilities.rate && callbacks.onRate != null
    Action.Favorite -> capabilities.favorite && callbacks.onFavorite != null
    Action.ColorLabel -> capabilities.colorLabel && callbacks.onColorLabel != null
    Action.Tags -> capabilities.tag && callbacks.onTagToggle != null
    Action.RotateLeft, Action.RotateRight -> capabilities.rotate && callbacks.onEdit != null
    Action.Crop -> capabilities.crop && callbacks.onEdit != null
    // The built-in editor needs `onEdit` for its result; a host's own editor only `onEditRequest`.
    Action.Edit -> capabilities.edit && (callbacks.onEdit != null || callbacks.onEditRequest != null)
    Action.Info -> capabilities.info && callbacks.onInfoOpen != null
    Action.Share -> capabilities.share && callbacks.onShare != null
    Action.Delete -> capabilities.delete && callbacks.onDelete != null
    Action.Restore -> capabilities.restore && callbacks.onRestore != null
    Action.Slideshow -> capabilities.present
    Action.FaceTap -> capabilities.faces && callbacks.onFaceTap != null
    Action.VideoFrame -> capabilities.videoFrame && callbacks.onVideoFrame != null
    Action.PictureInPicture -> callbacks.onPictureInPictureRequest != null
}

/**
 * Emits intents only through the gate: a disabled action is a silent no-op, a missing callback
 * never throws. Components get only callbacks that went through here.
 */
internal class Gate(private val capabilities: Capabilities, private val callbacks: wpviewCallbacks) {
    fun isEnabled(action: Action): Boolean = isEnabled(action, capabilities, callbacks)

    fun rate(id: String, value: Int) {
        if (isEnabled(Action.Rate)) callbacks.onRate?.invoke(id, value)
    }

    fun favorite(id: String, next: Boolean) {
        if (isEnabled(Action.Favorite)) callbacks.onFavorite?.invoke(id, next)
    }

    fun colorLabel(id: String, label: ColorLabel?) {
        if (isEnabled(Action.ColorLabel)) callbacks.onColorLabel?.invoke(id, label)
    }

    fun tagToggle(id: String, tagId: String) {
        if (isEnabled(Action.Tags)) callbacks.onTagToggle?.invoke(id, tagId)
    }

    /** Rotate patches need `rotate`, crop patches `crop`, the editor's result `edit`. */
    fun edit(id: String, patch: EditPatch) {
        val action = when (patch) {
            is EditPatch.Rotate -> Action.RotateRight
            is EditPatch.Crop -> Action.Crop
            is EditPatch.Editor -> Action.Edit
        }
        if (isEnabled(action)) callbacks.onEdit?.invoke(id, patch)
    }

    /** Asks the host to open its own editor instead of the built-in one. */
    fun editRequest(id: String) {
        if (isEnabled(Action.Edit)) callbacks.onEditRequest?.invoke(id)
    }

    fun info(id: String) {
        if (isEnabled(Action.Info)) callbacks.onInfoOpen?.invoke(id)
    }

    fun share(id: String) {
        if (isEnabled(Action.Share)) callbacks.onShare?.invoke(id)
    }

    fun delete(id: String) {
        if (isEnabled(Action.Delete)) callbacks.onDelete?.invoke(id)
    }

    fun restore(id: String) {
        if (isEnabled(Action.Restore)) callbacks.onRestore?.invoke(id)
    }

    fun faceTap(id: String, faceId: String, at: Offset) {
        if (isEnabled(Action.FaceTap)) callbacks.onFaceTap?.invoke(id, faceId, at)
    }

    fun videoFrame(id: String, image: EditedImage, positionMs: Long) {
        if (isEnabled(Action.VideoFrame)) callbacks.onVideoFrame?.invoke(id, image, positionMs)
    }

    /** `auto` = leaving the app with `autoPictureInPicture`, otherwise the button. */
    fun pictureInPicture(auto: Boolean) {
        if (isEnabled(Action.PictureInPicture)) callbacks.onPictureInPictureRequest?.invoke(auto)
    }
}

/**
 * One button of the bottom bar.
 *
 * @property interactive `false` = the value is only shown (R-12): the capability is missing but
 *   the item has a value worth showing.
 */
internal data class BarSlot(val action: Action, val interactive: Boolean = true)

/**
 * The bottom bar in the fixed order of `ux.md` (R-02). Actions without their capability or
 * callback are left out without a gap; rating, favorite and color label stay as read-only values
 * when the item has one (F-25, R-12). Rotate, crop and edit are for photos only; in trash mode
 * Restore takes Delete's place (R-07).
 */
internal fun barSlots(isVideo: Boolean, shown: ItemState, gate: (Action) -> Boolean): List<BarSlot> = buildList {
    fun valueSlot(action: Action, hasValue: Boolean) {
        when {
            gate(action) -> add(BarSlot(action))
            hasValue -> add(BarSlot(action, interactive = false))
        }
    }
    valueSlot(Action.Rate, (shown.rating ?: 0) > 0)
    valueSlot(Action.Favorite, shown.favorite == true)
    valueSlot(Action.ColorLabel, shown.colorLabel != null)
    if (gate(Action.Tags)) add(BarSlot(Action.Tags))
    if (!isVideo) {
        for (action in listOf(Action.RotateLeft, Action.RotateRight, Action.Crop, Action.Edit)) {
            if (gate(action)) add(BarSlot(action))
        }
    }
    if (gate(Action.Info)) add(BarSlot(Action.Info))
    if (gate(Action.Share)) add(BarSlot(Action.Share))
    when {
        gate(Action.Restore) -> add(BarSlot(Action.Restore))
        gate(Action.Delete) -> add(BarSlot(Action.Delete))
    }
}
