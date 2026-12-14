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
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.contract.WpViewCallbacks
import app.icenux.wpview.contract.WpViewState
import coil3.ImageLoader

/**
 * A host app for tests: records every intent and, when [controlled], applies `onIndexChange`
 * like a real host would. With `controlled = false` the index stays where it was.
 */
internal class ViewerHost(
    items: List<ViewerItem>,
    index: Int = 0,
    private val controlled: Boolean = true,
    private val withClose: Boolean = true,
    private val withContextMenu: Boolean = true,
    var hasMore: HasMore = HasMore(prev = false, next = false),
    capabilities: Capabilities = Capabilities(),
) {
    var capabilities by mutableStateOf(capabilities)
    var items by mutableStateOf(items)
    var index by mutableIntStateOf(index)
    val indexChanges = mutableListOf<Int>()
    val requests = mutableListOf<Direction>()
    var closes = 0
    val contextMenus = mutableListOf<Pair<String, Offset>>()

    @Composable
    fun Content(imageLoader: ImageLoader) {
        WpView(
            state = WpViewState(
                items = items,
                index = index,
                itemState = emptyMap(),
                capabilities = capabilities,
                hasMore = hasMore,
            ),
            callbacks = WpViewCallbacks(
                onIndexChange = {
                    indexChanges += it
                    if (controlled) index = it
                },
                onRequestMore = { requests += it },
                onClose = if (withClose) ({ closes++ }) else null,
                onContextMenu = if (withContextMenu) ({ id, at -> contextMenus += id to at }) else null,
            ),
            imageLoader = imageLoader,
        )
    }
}
