package app.icenux.wpview

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.media3.exoplayer.source.MediaSource
import app.icenux.wpview.actions.Action
import app.icenux.wpview.actions.Gate
import app.icenux.wpview.actions.barSlots
import app.icenux.wpview.contract.ColorLabel
import app.icenux.wpview.contract.MediaType
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.WpViewCallbacks
import app.icenux.wpview.contract.WpViewState
import app.icenux.wpview.data.RequestMoreEffect
import app.icenux.wpview.gestures.ViewerGestureConfiguration
import app.icenux.wpview.i18n.LocalTexts
import app.icenux.wpview.i18n.rememberTexts
import app.icenux.wpview.state.Overlay
import app.icenux.wpview.state.OverlayAction
import app.icenux.wpview.state.OverlayEntry
import app.icenux.wpview.state.Pending
import app.icenux.wpview.state.reduce
import app.icenux.wpview.ui.BarActions
import app.icenux.wpview.ui.BottomChrome
import app.icenux.wpview.ui.EmptyState
import app.icenux.wpview.ui.FacesPill
import app.icenux.wpview.ui.LocalPanelColors
import app.icenux.wpview.ui.ProgressLine
import app.icenux.wpview.ui.TopBar
import app.icenux.wpview.ui.panelColorsFor
import app.icenux.wpview.view.Stage
import app.icenux.wpview.view.displayFilename
import app.icenux.wpview.view.withAnimatedImages
import app.icenux.wpview.window.ImmersiveMode
import coil3.ImageLoader
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.video.AdjustmentLabel
import app.icenux.wpview.video.PictureInPictureLink
import app.icenux.wpview.video.VideoBottomControls
import app.icenux.wpview.video.VideoCenterControls
import app.icenux.wpview.video.VideoController
import app.icenux.wpview.video.rememberInPictureInPicture
import app.icenux.wpview.video.rememberVideoController
import app.icenux.wpview.video.rememberVideoPlayers
import app.icenux.wpview.video.supportsPictureInPicture
import app.icenux.wpview.window.rememberHostActivity
import kotlinx.coroutines.launch

/**
 * Full-screen photo and video viewer.
 *
 * The viewer shows [state] and reports what the user wants through [callbacks];
 * it never changes the state itself. While it is shown it hides the system bars together
 * with its own controls; a video may change the window's brightness and lock the orientation.
 * The window gets all of it back when the video is left or the viewer leaves the composition.
 *
 * Videos play in Media3 ExoPlayer with the viewer's own controls. For picture-in-picture the
 * host's activity declares `android:supportsPictureInPicture="true"` and enters the mode in
 * `onPictureInPictureRequest`; the viewer sets the window's shape and its play / pause button.
 *
 * @param state What to show; owned by the host.
 * @param callbacks Intents for the host.
 * @param imageLoader Coil loader supplied by the host, so the viewer shares its cache and authentication.
 * @param modifier Modifier for the viewer's root.
 * @param mediaSourceFactory Optional source of video data (e.g. authenticated or `content://`); `null` = default.
 */
@Composable
public fun WpView(
    state: WpViewState,
    callbacks: WpViewCallbacks,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    mediaSourceFactory: MediaSource.Factory? = null,
) {
    val texts = rememberTexts(state.locale, state.strings)
    val loader = remember(imageLoader) { imageLoader.withAnimatedImages() }
    val settings = state.settings ?: Settings()
    var chromeVisible by rememberSaveable { mutableStateOf(true) }
    var photoBarOpen by rememberSaveable { mutableStateOf(false) }
    val item = state.items.getOrNull(state.index)
    val onClose = callbacks.onClose
    val gate = Gate(state.capabilities, callbacks)
    val faces = rememberShowFaces(state.showFaces, callbacks.onShowFacesChange)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Optimistic changes (F-26): shown at once, dropped per id once the host's truth matches.
    var overlay by remember { mutableStateOf(Overlay.Empty) }
    LaunchedEffect(state.itemState, overlay) {
        val reconciled = overlay.reconcileAll(state.itemState)
        if (reconciled !== overlay) overlay = reconciled
    }

    // Video (F-80 to F-90): one player for the viewer, a controller for the current video.
    val activity = rememberHostActivity()
    val players = rememberVideoPlayers(mediaSourceFactory)
    val video = if (item != null && item.type == MediaType.Video) {
        key(item.id) { rememberVideoController(item, players, activity, settings.autoplayVideo) }
    } else {
        null
    }
    val inPictureInPicture = rememberInPictureInPicture(activity)
    val showChrome = chromeVisible && !inPictureInPicture
    if (video != null) {
        PictureInPictureLink(
            activity = activity,
            playing = video.status.playing,
            aspectRatio = video.windowAspectRatio,
            auto = settings.autoPictureInPicture,
            label = texts[if (video.status.playing) Text.VideoPause else Text.VideoPlay],
            request = if (gate.isEnabled(Action.PictureInPicture)) gate::pictureInPicture else null,
            onToggle = video::togglePlay,
        )
    }

    LastItemGone(empty = state.items.isEmpty(), onClose = onClose)
    RequestMoreEffect(state.index, state.items.size, state.hasMore, callbacks.onRequestMore)
    ImmersiveMode(hideSystemBars = !showChrome)
    BackHandler(enabled = onClose != null) { onClose?.invoke() }

    CompositionLocalProvider(LocalTexts provides texts, LocalPanelColors provides panelColorsFor(settings.theme)) {
        ViewerGestureConfiguration {
            Box(modifier.fillMaxSize().background(Color.Black)) {
                if (item == null) {
                    EmptyState()
                } else {
                    Stage(
                        items = state.items,
                        index = state.index,
                        imageLoader = loader,
                        doubleTapFactor = settings.doubleTapZoom,
                        onIndexChange = callbacks.onIndexChange,
                        onClose = onClose,
                        onTap = { chromeVisible = !chromeVisible },
                        onContextMenu = callbacks.onContextMenu,
                        faces = { id -> if (faces.shown) state.itemState[id]?.faces.orEmpty() else emptyList() },
                        onFaceTap = if (gate.isEnabled(Action.FaceTap)) gate::faceTap else null,
                        video = video,
                        settings = settings,
                    )
                }
                if (video != null && !video.failed) {
                    AnimatedVisibility(visible = showChrome, enter = fadeIn(), exit = fadeOut()) {
                        VideoCenterControls(video, settings.seekStepSeconds)
                    }
                }
                video?.adjusting?.let { (adjustment, level) ->
                    AdjustmentLabel(adjustment, level, Modifier.align(Alignment.TopCenter))
                }
                AnimatedVisibility(
                    visible = showChrome,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        TopBar(
                            filename = item?.let(::displayFilename).orEmpty(),
                            showPhotoBar = item != null,
                            photoBarOpen = photoBarOpen,
                            // The photobar itself and the slideshow come with the presentation milestone.
                            onPhotoBar = { photoBarOpen = !photoBarOpen },
                            onSlideshow = if (item != null && gate.isEnabled(Action.Slideshow)) ({}) else null,
                            onClose = onClose,
                        )
                        if (item != null && faces.shown) {
                            val noFaces = item.type != MediaType.Image || state.itemState[item.id]?.faces.isNullOrEmpty()
                            FacesPill(noFaces = noFaces, onHide = { faces.set(false) })
                        }
                    }
                }
                if (item != null) {
                    val id = item.id
                    val shown = overlay.display(id, state.itemState[id])
                    fun saveFrame(video: VideoController): (() -> Unit)? = if (gate.isEnabled(Action.VideoFrame)) {
                        {
                            scope.launch {
                                video.saveFrame(context)?.let { (image, position) -> gate.videoFrame(id, image, position) }
                            }
                        }
                    } else {
                        null
                    }
                    val pictureInPicture = if (gate.isEnabled(Action.PictureInPicture) && context.supportsPictureInPicture()) {
                        { gate.pictureInPicture(auto = false) }
                    } else {
                        null
                    }
                    fun optimistic(patch: OverlayEntry) {
                        overlay = reduce(overlay, OverlayAction.Set(id, patch))
                    }
                    AnimatedVisibility(
                        visible = showChrome,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        // Keyed by the item, so a picker left open does not move to the next item.
                        key(id) {
                            Column(Modifier.fillMaxWidth()) {
                                if (video != null && !video.failed) {
                                    VideoBottomControls(
                                        controller = video,
                                        onSaveFrame = if (gate.isEnabled(Action.VideoFrame)) {
                                            {
                                                scope.launch {
                                                    video.saveFrame(context)?.let { (image, position) ->
                                                        gate.videoFrame(id, image, position)
                                                    }
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                        onPictureInPicture = if (gate.isEnabled(Action.PictureInPicture) && context.supportsPictureInPicture()) {
                                            { gate.pictureInPicture(auto = false) }
                                        } else {
                                            null
                                        },
                                    )
                                }
                                BottomChrome(
                                    slots = barSlots(item.type == MediaType.Video, shown, gate::isEnabled),
                                    shown = shown,
                                    availableTags = state.availableTags,
                                    tagsEditable = gate.isEnabled(Action.Tags),
                                    actions = BarActions(
                                        rate = { value ->
                                            optimistic(OverlayEntry(rating = Pending(value)))
                                            gate.rate(id, value)
                                        },
                                        favorite = { next ->
                                            optimistic(OverlayEntry(favorite = Pending(next)))
                                            gate.favorite(id, next)
                                        },
                                        colorLabel = { label: ColorLabel? ->
                                            optimistic(OverlayEntry(colorLabel = Pending(label)))
                                            gate.colorLabel(id, label)
                                        },
                                        tagToggle = { tagId ->
                                            val tags = shown.tags.orEmpty()
                                            val next = if (tagId in tags) tags - tagId else tags + tagId
                                            optimistic(OverlayEntry(tags = Pending(next)))
                                            gate.tagToggle(id, tagId)
                                        },
                                        // TODO(M6): quick rotate and quick crop emit onEdit through gate.edit, Edit opens the editor.
                                        info = { gate.info(id) },
                                        share = { gate.share(id) },
                                        delete = { gate.delete(id) },
                                        restore = { gate.restore(id) },
                                    ),
                                )
                            }
                        }
                    }
                    shown.progress?.let { progress ->
                        ProgressLine(progress, Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
    }
}

/** Whether face boxes are shown, and how to change it. */
private class ShowFaces(val shown: Boolean, val set: (Boolean) -> Unit)

/**
 * Face boxes are controlled by the host when it gives both `showFaces` and `onShowFacesChange`;
 * otherwise the viewer keeps the state itself, starting from `showFaces` (hidden by default) and
 * following it when the host changes it.
 */
@Composable
private fun rememberShowFaces(prop: Boolean?, onChange: ((Boolean) -> Unit)?): ShowFaces {
    if (prop != null && onChange != null) return ShowFaces(prop, onChange)
    var local by remember(prop) { mutableStateOf(prop ?: false) }
    return ShowFaces(local) { next ->
        local = next
        onChange?.invoke(next)
    }
}

/** When the last item disappears (deleted elsewhere), the viewer asks to close (S-35). */
@Composable
private fun LastItemGone(empty: Boolean, onClose: (() -> Unit)?) {
    var hadItems by remember { mutableStateOf(!empty) }
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(empty) {
        if (empty && hadItems) close?.invoke()
        hadItems = !empty
    }
}
