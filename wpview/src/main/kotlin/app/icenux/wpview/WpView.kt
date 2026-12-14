package app.icenux.wpview

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.media3.exoplayer.source.MediaSource
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.WpViewCallbacks
import app.icenux.wpview.contract.WpViewState
import app.icenux.wpview.data.RequestMoreEffect
import app.icenux.wpview.gestures.ViewerGestureConfiguration
import app.icenux.wpview.i18n.LocalTexts
import app.icenux.wpview.i18n.rememberTexts
import app.icenux.wpview.ui.EmptyState
import app.icenux.wpview.ui.TopBar
import app.icenux.wpview.view.Stage
import app.icenux.wpview.view.displayFilename
import app.icenux.wpview.view.withAnimatedImages
import app.icenux.wpview.window.ImmersiveMode
import coil3.ImageLoader

/**
 * Full-screen photo and video viewer.
 *
 * The viewer shows [state] and reports what the user wants through [callbacks];
 * it never changes the state itself. While it is shown it hides the system bars together
 * with its own controls and restores the window when it leaves the composition.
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

    LastItemGone(empty = state.items.isEmpty(), onClose = onClose)
    RequestMoreEffect(state.index, state.items.size, state.hasMore, callbacks.onRequestMore)
    ImmersiveMode(hideSystemBars = !chromeVisible)
    BackHandler(enabled = onClose != null) { onClose?.invoke() }

    CompositionLocalProvider(LocalTexts provides texts) {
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
                    )
                }
                AnimatedVisibility(
                    visible = chromeVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    TopBar(
                        filename = item?.let(::displayFilename).orEmpty(),
                        showPhotoBar = item != null,
                        photoBarOpen = photoBarOpen,
                        // The photobar itself and the slideshow come with the presentation milestone.
                        onPhotoBar = { photoBarOpen = !photoBarOpen },
                        onSlideshow = if (item != null && state.capabilities.present) ({}) else null,
                        onClose = onClose,
                    )
                }
            }
        }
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
