package app.icenux.wpview.testing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.icenux.wpview.wpview
import app.icenux.wpview.contract.Capabilities
import app.icenux.wpview.contract.Direction
import app.icenux.wpview.contract.EditPatch
import app.icenux.wpview.contract.HasMore
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.TagOption
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.contract.wpviewCallbacks
import app.icenux.wpview.contract.wpviewState
import app.icenux.wpview.video.LocalVideoPlayerFactory
import androidx.media3.exoplayer.source.MediaSource
import coil3.ImageLoader
import java.io.File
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
 * @param settingsControlled Whether `settings` goes with `onSettingsChange` (applied like a host);
 *   changes are recorded in [settingsChanges].
 * @param settingsOpenControlled Whether `settingsOpen` goes with `onSettingsOpenChange` (applied like
 *   a host); without it `settingsOpen` is only the starting value.
 * @param withEditRequest Whether the host has its own editor (`onEditRequest`), also without [withHandlers].
 * @param fontScale The user's font size, 1 = normal.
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
    private val settingsControlled: Boolean = false,
    private val settingsOpenControlled: Boolean = false,
    settingsOpen: Boolean? = null,
    private val withPictureInPicture: Boolean = false,
    private val withEditRequest: Boolean = false,
    private val fontScale: Float = 1f,
    private val mediaSourceFactory: MediaSource.Factory? = null,
    /** Players the viewer gets instead of Media3. */
    val players: FakePlayers = FakePlayers(),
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
    var settingsOpen by mutableStateOf(settingsOpen)
    val settingsChanges = mutableListOf<Settings>()
    val indexChanges = mutableListOf<Int>()
    val requests = mutableListOf<Direction>()
    var closes = 0
    val contextMenus = mutableListOf<Pair<String, Offset>>()
    val events = mutableListOf<String>()
    val faceTaps = mutableListOf<Pair<String, Offset>>()
    val frames = mutableListOf<File>()

    /** Every `onEdit` with its patch, in order. */
    val edits = mutableListOf<Pair<String, EditPatch>>()

    @Composable
    fun Content(imageLoader: ImageLoader) {
        CompositionLocalProvider(
            LocalVideoPlayerFactory provides players,
            LocalDensity provides Density(LocalDensity.current.density, fontScale),
        ) { Viewer(imageLoader) }
    }

    @Composable
    private fun Viewer(imageLoader: ImageLoader) {
        val handlers = withHandlers
        wpview(
            state = wpviewState(
                items = items,
                index = index,
                itemState = itemState,
                capabilities = capabilities,
                hasMore = hasMore,
                availableTags = availableTags,
                settings = settings,
                settingsOpen = settingsOpen,
                locale = locale,
                strings = strings,
                showFaces = showFaces,
            ),
            callbacks = wpviewCallbacks(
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
                onEdit = if (handlers) ({ id, p -> events += "edit:$id:${p::class.simpleName}"; edits += id to p }) else null,
                onDelete = if (handlers) ({ events += "delete:$it" }) else null,
                onRestore = if (handlers) ({ events += "restore:$it" }) else null,
                onInfoOpen = if (handlers) ({ events += "info:$it" }) else null,
                onShare = if (handlers) ({ events += "share:$it" }) else null,
                onFaceTap = if (handlers) ({ id, face, at -> faceTaps += "$id:$face" to at }) else null,
                onShowFacesChange = if (facesControlled) ({ events += "faces:$it"; showFaces = it }) else null,
                onVideoFrame = if (handlers) ({ id, image, at -> events += "frame:$id:$at:${image.mimeType}"; frames += image.file }) else null,
                onPictureInPictureRequest = if (withPictureInPicture) ({ events += "pip:$it" }) else null,
                onEditRequest = if (withEditRequest) ({ events += "editRequest:$it" }) else null,
                onSettingsChange = if (settingsControlled) ({ settingsChanges += it; settings = it }) else null,
                onSettingsOpenChange = if (settingsOpenControlled) ({ events += "settingsOpen:$it"; settingsOpen = it }) else null,
            ),
            imageLoader = imageLoader,
            mediaSourceFactory = mediaSourceFactory,
        )
    }
}
