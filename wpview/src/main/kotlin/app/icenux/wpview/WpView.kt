package app.icenux.wpview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.media3.exoplayer.source.MediaSource
import app.icenux.wpview.contract.MediaType
import app.icenux.wpview.contract.WpViewCallbacks
import app.icenux.wpview.contract.WpViewState
import coil3.ImageLoader
import coil3.compose.AsyncImage

/**
 * Full-screen photo and video viewer.
 *
 * The viewer shows [state] and reports what the user wants through [callbacks];
 * it never changes the state itself.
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
    val item = state.items.getOrNull(state.index)
    Box(modifier.fillMaxSize().background(Color.Black)) {
        if (item != null) {
            val src = when (item.type) {
                MediaType.Image -> item.previewSrc ?: item.fullSrc
                MediaType.Video -> item.thumbSrc
            }
            AsyncImage(
                model = src,
                contentDescription = item.filename,
                imageLoader = imageLoader,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
