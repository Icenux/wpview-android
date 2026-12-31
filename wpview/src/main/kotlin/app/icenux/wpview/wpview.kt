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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.media3.exoplayer.source.MediaSource
import app.icenux.wpview.actions.Action
import app.icenux.wpview.actions.Gate
import app.icenux.wpview.actions.barSlots
import app.icenux.wpview.contract.ColorLabel
import app.icenux.wpview.contract.MediaType
import app.icenux.wpview.contract.wpviewCallbacks
import app.icenux.wpview.contract.wpviewState
import app.icenux.wpview.data.RequestMoreEffect
import app.icenux.wpview.edit.DiscardOverlayOnExit
import app.icenux.wpview.edit.EditorScreen
import app.icenux.wpview.edit.QuickCropScreen
import app.icenux.wpview.edit.rememberEditOverlay
import app.icenux.wpview.edit.rememberQuickEdits
import app.icenux.wpview.gestures.ViewerGestureConfiguration
import app.icenux.wpview.gestures.ViewerKey
import app.icenux.wpview.gestures.rememberViewerFocus
import app.icenux.wpview.gestures.viewerKeys
import app.icenux.wpview.i18n.LocalTexts
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.rememberTexts
import app.icenux.wpview.present.NextSlide
import app.icenux.wpview.present.PhotoBar
import app.icenux.wpview.present.SlideStep
import app.icenux.wpview.present.SlideshowTimer
import app.icenux.wpview.present.nextSlide
import app.icenux.wpview.state.Overlay
import app.icenux.wpview.state.OverlayAction
import app.icenux.wpview.state.OverlayEntry
import app.icenux.wpview.state.Pending
import app.icenux.wpview.state.reduce
import app.icenux.wpview.state.rememberControllable
import app.icenux.wpview.state.rememberSettings
import app.icenux.wpview.ui.BarActions
import app.icenux.wpview.ui.BottomChrome
import app.icenux.wpview.ui.EmptyState
import app.icenux.wpview.ui.FacesPill
import app.icenux.wpview.ui.LocalPanelColors
import app.icenux.wpview.ui.ProgressLine
import app.icenux.wpview.ui.SettingsPanel
import app.icenux.wpview.ui.TopBar
import app.icenux.wpview.ui.panelColorsFor
import app.icenux.wpview.video.AdjustmentLabel
import app.icenux.wpview.video.PictureInPictureLink
import app.icenux.wpview.video.VideoBottomControls
import app.icenux.wpview.video.VideoCenterControls
import app.icenux.wpview.video.rememberInPictureInPicture
import app.icenux.wpview.video.rememberVideoController
import app.icenux.wpview.video.rememberVideoPlayers
import app.icenux.wpview.video.supportsPictureInPicture
import app.icenux.wpview.view.Stage
import app.icenux.wpview.view.displayFilename
import app.icenux.wpview.view.withAnimatedImages
import app.icenux.wpview.window.ImmersiveMode
import app.icenux.wpview.window.rememberHostActivity
import coil3.ImageLoader
import kotlinx.coroutines.launch

/** Test tag of the viewer's root, which takes the keyboard shortcuts. */
internal const val VIEWER_TAG = "wpview-viewer"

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
 * With a hardware keyboard the viewer takes the focus when it opens: arrows, Esc, 1–5, `f` and
 * `i` work as on the web. Settings without the pair `settings` + `onSettingsChange` are kept in
 * the viewer's own `SharedPreferences` under `wpview:` keys.
 *
 * Every control has a TalkBack label and role and a touch target of at least 48 dp; only a bottom
 * bar with more actions than fit at full size narrows its buttons, to no less than 32 dp wide.
 * Edits (quick rotate, quick crop, the editor) arrive as one `onEdit` each with a new file in the
 * app's cache directory, which then belongs to the host. With `onEditRequest` the Edit button asks
 * the host to open its own editor instead of the built-in one.
 *
 * @param state What to show; owned by the host.
 * @param callbacks Intents for the host.
 * @param imageLoader Coil loader supplied by the host, so the viewer shares its cache and authentication.
 * @param modifier Modifier for the viewer's root.
 * @param mediaSourceFactory Optional source of video data (e.g. authenticated or `content://`); `null` = default.
 */
@Composable
public fun wpview(
    state: wpviewState,
    callbacks: wpviewCallbacks,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    mediaSourceFactory: MediaSource.Factory? = null,
) {
    val texts = rememberTexts(state.locale, state.strings)
    val loader = remember(imageLoader) { imageLoader.withAnimatedImages() }
    val settingsState = rememberSettings(state.settings, callbacks.onSettingsChange)
    val settings = settingsState.value
    val settingsOpen = rememberControllable(state.settingsOpen, callbacks.onSettingsOpenChange) { false }
    var chromeVisible by rememberSaveable { mutableStateOf(true) }
    var photoBarOpen by rememberSaveable { mutableStateOf(false) }
    val item = state.items.getOrNull(state.index)
    val onClose = callbacks.onClose
    val gate = Gate(state.capabilities, callbacks)
    val faces = rememberControllable(state.showFaces, callbacks.onShowFacesChange) { false }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = rememberViewerFocus()

    // Editing (F-46, F-60 to F-72): quick turns and crops are shown over the host's image until
    // the host gives the item a new fullSrc (S-41); the editor and the quick crop open over all.
    val editOverlay = rememberEditOverlay(state.items)
    val quick = rememberQuickEdits(loader, editOverlay)
    val activity = rememberHostActivity()
    DiscardOverlayOnExit(editOverlay) { activity?.isChangingConfigurations == true }
    val shownItems = if (editOverlay.isEmpty) state.items else state.items.map(editOverlay::shown)
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var croppingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingItem = editingId?.let { editId -> state.items.firstOrNull { it.id == editId } }
    val croppingItem = croppingId?.let { cropId -> state.items.firstOrNull { it.id == cropId } }
    val editorOpen = editingItem != null || croppingItem != null

    // Optimistic changes (F-26): shown at once, dropped per id once the host's truth matches.
    var overlay by remember { mutableStateOf(Overlay.Empty) }
    LaunchedEffect(state.itemState, overlay) {
        val reconciled = overlay.reconcileAll(state.itemState)
        if (reconciled !== overlay) overlay = reconciled
    }

    // Slideshow (F-11): needs `present`; starts on open with `autoplaySlideshow`.
    var presenting by rememberSaveable {
        mutableStateOf(settings.autoplaySlideshow && gate.isEnabled(Action.Slideshow) && state.items.isNotEmpty())
    }
    val slideshowOn = presenting && item != null && gate.isEnabled(Action.Slideshow)
    var step by remember { mutableStateOf<SlideStep?>(null) }
    // Handlers are lambdas, not local functions: function references to local functions are
    // memoized by the Compose compiler without their captures and would see a stale state.
    val stopSlideshow: () -> Unit = {
        presenting = false
        chromeVisible = true
    }

    // Video (F-80 to F-90): one player for the viewer, a controller for the current video.
    val players = rememberVideoPlayers(mediaSourceFactory)
    // The slideshow plays videos muted and to their end (`ux.md`, Slideshow). Set here, before the
    // controller below loads and maybe starts the video, so not a single frame plays aloud.
    players.muted = slideshowOn
    val video = if (item != null && item.type == MediaType.Video) {
        key(item.id) { rememberVideoController(item, players, activity, settings.autoplayVideo || slideshowOn) }
    } else {
        null
    }
    LaunchedEffect(slideshowOn, video) { if (slideshowOn) video?.playToEnd() }
    val inPictureInPicture = rememberInPictureInPicture(activity)
    val showChrome = chromeVisible && !inPictureInPicture && !slideshowOn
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
    SlideshowTimer(
        active = slideshowOn,
        itemKey = item?.id,
        intervalMs = settings.slideshowMs,
        holdForVideo = video != null && !video.failed,
        videoEnded = video != null && video.status.loadedId == video.item.id && video.status.ended,
        onAdvance = {
            when (val next = nextSlide(state.items, state.index, settings, state.hasMore.next)) {
                NextSlide.End -> false
                NextSlide.Wait -> true
                is NextSlide.Go -> {
                    step = SlideStep(next.index, state.items[next.index], settings.slideshowTransition)
                    true
                }
            }
        },
        onExit = stopSlideshow,
    )

    LastItemGone(empty = state.items.isEmpty(), onClose = onClose)
    RequestMoreEffect(state.index, state.items.size, state.hasMore, callbacks.onRequestMore)
    // Picture-in-picture hides the chrome but not the system bars: the small window has no bars,
    // and bars shown again on the way back would start an insets animation in the middle of the
    // window's resize. That animation can be dropped before it starts; Compose then waits for its
    // end and ignores the new insets, so the chrome lay under the bars until toggled (#16).
    ImmersiveMode(hideSystemBars = !chromeVisible || slideshowOn)
    BackHandler(enabled = onClose != null) { onClose?.invoke() }
    // Back first ends the slideshow or closes the settings panel, then it closes the viewer.
    BackHandler(enabled = slideshowOn, onBack = stopSlideshow)
    BackHandler(enabled = settingsOpen.value) { settingsOpen.set(false) }

    // What the bottom bar and the keys do with the current item: optimistic first, then the gate.
    val id = item?.id
    val shown = if (id != null) overlay.display(id, state.itemState[id]) else null
    val optimistic: (OverlayEntry) -> Unit = { patch ->
        if (id != null) overlay = reduce(overlay, OverlayAction.Set(id, patch))
    }
    val rate: (Int) -> Unit = { value ->
        if (id != null) {
            optimistic(OverlayEntry(rating = Pending(value)))
            gate.rate(id, value)
        }
    }
    val favorite: (Boolean) -> Unit = { next ->
        if (id != null) {
            optimistic(OverlayEntry(favorite = Pending(next)))
            gate.favorite(id, next)
        }
    }
    val onKey: (ViewerKey) -> Unit = onKey@{ key ->
        // The settings panel is modal: Esc closes it, the other keys wait.
        if (settingsOpen.value) {
            if (key == ViewerKey.Close) settingsOpen.set(false)
            return@onKey
        }
        when (key) {
            ViewerKey.Next -> if (state.index + 1 in state.items.indices) callbacks.onIndexChange(state.index + 1)
            ViewerKey.Previous -> if (state.index - 1 in state.items.indices) callbacks.onIndexChange(state.index - 1)
            ViewerKey.Close -> onClose?.invoke()
            ViewerKey.Info -> if (id != null) gate.info(id)
            ViewerKey.Favorite -> if (shown != null && gate.isEnabled(Action.Favorite)) favorite(shown.favorite != true)
            is ViewerKey.Rate -> if (gate.isEnabled(Action.Rate)) rate(key.value)
        }
    }

    CompositionLocalProvider(LocalTexts provides texts, LocalPanelColors provides panelColorsFor(settings.theme)) {
        ViewerGestureConfiguration {
            Box(
                modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag(VIEWER_TAG)
                    // The editor has its own keys (Esc, Ctrl+Z); the viewer's are off meanwhile.
                    .viewerKeys(focus, enabled = !editorOpen, onKey = onKey),
            ) {
                if (item == null) {
                    EmptyState()
                } else {
                    Stage(
                        items = shownItems,
                        index = state.index,
                        imageLoader = loader,
                        doubleTapFactor = settings.doubleTapZoom,
                        onIndexChange = callbacks.onIndexChange,
                        onClose = onClose,
                        onTap = {
                            focus.take()
                            // A tap ends the slideshow (`ux.md`); otherwise it toggles the chrome (F-05).
                            if (slideshowOn) stopSlideshow() else chromeVisible = !chromeVisible
                        },
                        onContextMenu = callbacks.onContextMenu,
                        faces = { itemId -> if (faces.value) state.itemState[itemId]?.faces.orEmpty() else emptyList() },
                        onFaceTap = if (gate.isEnabled(Action.FaceTap)) gate::faceTap else null,
                        video = video,
                        settings = settings,
                        step = step,
                        onStepTaken = { step = null },
                        onInfo = if (gate.isEnabled(Action.Info)) gate::info else null,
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
                            onPhotoBar = { photoBarOpen = !photoBarOpen },
                            onSlideshow = if (item != null && gate.isEnabled(Action.Slideshow)) ({ presenting = true }) else null,
                            onClose = onClose,
                        )
                        if (item != null && faces.value) {
                            val noFaces = item.type != MediaType.Image || state.itemState[item.id]?.faces.isNullOrEmpty()
                            FacesPill(noFaces = noFaces, onHide = { faces.set(false) })
                        }
                    }
                }
                if (item != null && id != null && shown != null) {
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
                                        rate = rate,
                                        favorite = favorite,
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
                                        rotateLeft = {
                                            scope.launch { quick.rotate(item, LEFT)?.let { gate.edit(id, it) } }
                                        },
                                        rotateRight = {
                                            scope.launch { quick.rotate(item, RIGHT)?.let { gate.edit(id, it) } }
                                        },
                                        crop = { croppingId = id },
                                        // A host with its own editor opens it instead of the built-in one.
                                        edit = { if (callbacks.onEditRequest != null) gate.editRequest(id) else editingId = id },
                                        info = { gate.info(id) },
                                        share = { gate.share(id) },
                                        delete = { gate.delete(id) },
                                        restore = { gate.restore(id) },
                                    ),
                                    photoBar = if (photoBarOpen) {
                                        {
                                            PhotoBar(
                                                items = shownItems,
                                                index = state.index,
                                                imageLoader = loader,
                                                hasMore = state.hasMore,
                                                onSelect = { if (it != state.index) callbacks.onIndexChange(it) },
                                                onRequestMore = callbacks.onRequestMore,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                    shown.progress?.let { progress ->
                        ProgressLine(progress, Modifier.align(Alignment.BottomCenter))
                    }
                }
                if (settingsOpen.value) {
                    SettingsPanel(settings, onChange = settingsState.set, onClose = { settingsOpen.set(false) })
                }
                if (croppingItem != null) {
                    QuickCropScreen(
                        itemKey = croppingItem.id,
                        loadSource = { quick.source(croppingItem) },
                        crop = { source, rect -> quick.crop(croppingItem, source, rect) },
                        onCrop = { gate.edit(croppingItem.id, it) },
                        onClose = {
                            croppingId = null
                            focus.take()
                        },
                    )
                }
                if (editingItem != null) {
                    EditorScreen(
                        itemKey = editingItem.id,
                        loadSource = { quick.source(editingItem) },
                        render = { source, edit -> quick.render(editingItem, source, edit) },
                        onSave = { gate.edit(editingItem.id, it) },
                        onClose = {
                            editingId = null
                            focus.take()
                        },
                    )
                }
            }
        }
    }
}

/** Quick turns: left is 270° clockwise, right 90° (S-40). */
private const val LEFT = 270
private const val RIGHT = 90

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
