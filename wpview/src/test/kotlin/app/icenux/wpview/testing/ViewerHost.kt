package app.icenux.wpview.testing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import app.icenux.wpview.WpView
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.Direction
import app.icenux.wpview.contract.HasMore
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.TagOption
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.contract.WpViewCallbacks
import app.icenux.wpview.contract.WpViewState
import coil3.ImageLoader
import java.util.Locale

/** Every capability of the bottom bar and the faces. */
internal val AllActions = Capabilities(
    rate = true, favorite = true, tag = true, rotate = true, crop = true, delete = true, info = true,
    share = true, colorLabel = true, edit = true, faces = true,
)

/**
 * A host app for tests: records every intent and, when [controlled], applies `onIndexChange`
 * like a real host would. With `controlled = false` the index stays where it was.
 *
 * Intents of the bottom bar are recorded in [events] as `name:id[:value]`. The host does not
 * apply them to [itemState] by itself; a test does that to play the host's truth arriving.
 *
 * @param withHandlers Whether the host gives the action callbacks at all.
 * @param facesControlled Whether `showFaces` goes with `onShowFacesChange` (applied like a host).
 */
internal class ViewerHost(
    items: List<ViewerItem>,
    index: Int = 0,
    private val controlled: Boolean = true,
    private val withClose: Boolean = true,
    private val withContextMenu: Boolean = true,
    var hasMore: HasMore = HasMore(prev = false, next = false),
    capabilities: Capabilities = Capabilities(),
    itemState: Map<String, ItemState> = emptyMap(),
    availableTags: List<TagOption> = emptyList(),
    locale: Locale? = null,
    strings: Map<String, String> = emptyMap(),
    settings: Settings? = null,
    showFaces: Boolean? = null,
    private val withHandlers: Boolean = true,
    private val facesControlled: Boolean = false,
) {
    var capabilities by mutableStateOf(capabilities)
    var items by mutableStateOf(items)
    var index by mutableIntStateOf(index)
    var itemState by mutableStateOf(itemState)
    var showFaces by mutableStateOf(showFaces)
    var availableTags by mutableStateOf(availableTags)
    var locale by mutableStateOf(locale)
    var strings by mutableStateOf(strings)
    var settings by mutableStateOf(settings)
    val indexChanges = mutableListOf<Int>()
    val requests = mutableListOf<Direction>()
    var closes = 0
    val contextMenus = mutableListOf<Pair<String, Offset>>()
    val events = mutableListOf<String>()
    val faceTaps = mutableListOf<Pair<String, Offset>>()

    @Composable
    fun Content(imageLoader: ImageLoader) {
        val handlers = withHandlers
        WpView(
            state = WpViewState(
                items = items,
                index = index,
                itemState = itemState,
                capabilities = capabilities,
                hasMore = hasMore,
                availableTags = availableTags,
                settings = settings,
                locale = locale,
                strings = strings,
                showFaces = showFaces,
            ),
            callbacks = WpViewCallbacks(
                onIndexChange = {
                    indexChanges += it
                    if (controlled) index = it
                },
                onRequestMore = { requests += it },
                onClose = if (withClose) ({ closes++ }) else null,
                onContextMenu = if (withContextMenu) ({ id, at -> contextMenus += id to at }) else null,
                onRate = if (handlers) ({ id, v -> events += "rate:$id:$v" }) else null,
                onFavorite = if (handlers) ({ id, v -> events += "favorite:$id:$v" }) else null,
                onTagToggle = if (handlers) ({ id, t -> events += "tag:$id:$t" }) else null,
                onColorLabel = if (handlers) ({ id, l -> events += "label:$id:$l" }) else null,
                onEdit = if (handlers) ({ id, p -> events += "edit:$id:${p::class.simpleName}" }) else null,
                onDelete = if (handlers) ({ events += "delete:$it" }) else null,
                onRestore = if (handlers) ({ events += "restore:$it" }) else null,
                onInfoOpen = if (handlers) ({ events += "info:$it" }) else null,
                onShare = if (handlers) ({ events += "share:$it" }) else null,
                onFaceTap = if (handlers) ({ id, face, at -> faceTaps += "$id:$face" to at }) else null,
                onShowFacesChange = if (facesControlled) ({ events += "faces:$it"; showFaces = it }) else null,
            ),
            imageLoader = imageLoader,
        )
    }
}
