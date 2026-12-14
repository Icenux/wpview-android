package app.icenux.wpview.contract

import java.util.Locale

/**
 * Everything the viewer shows. The host owns this state; the viewer only proposes
 * changes through [wpviewCallbacks].
 *
 * @property items Window of items, not necessarily the whole gallery.
 * @property index Current position in [items]; controlled by the host.
 * @property itemState Current truth per item id.
 * @property capabilities What the viewer may show.
 * @property hasMore Whether `onRequestMore` makes sense at either edge.
 * @property availableTags Tags offered in the tag picker.
 * @property settings Controlled settings (with `onSettingsChange`); `null` = kept by the viewer.
 * @property settingsOpen Controlled visibility of the settings panel (with `onSettingsOpenChange`).
 * @property locale Language of texts; `null` = the app's configuration.
 * @property strings Overrides of any text by its spec key, e.g. `viewer.action.close`.
 * @property showFaces Controlled visibility of face boxes (with `onShowFacesChange`).
 */
public data class wpviewState(
    val items: List<ViewerItem>,
    val index: Int,
    val itemState: Map<String, ItemState>,
    val capabilities: Capabilities = Capabilities(),
    val hasMore: HasMore = HasMore(prev = false, next = false),
    val availableTags: List<TagOption> = emptyList(),
    val settings: Settings? = null,
    val settingsOpen: Boolean? = null,
    val locale: Locale? = null,
    val strings: Map<String, String> = emptyMap(),
    val showFaces: Boolean? = null,
)
