package app.icenux.wpview.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import app.icenux.wpview.contract.FaceBox
import app.icenux.wpview.contract.MediaType
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.gestures.doubleTapZoom
import app.icenux.wpview.gestures.isZoomedIn
import app.icenux.wpview.gestures.tapAndLongPress
import app.icenux.wpview.gestures.TAP_SLOP
import app.icenux.wpview.gestures.toScreen
import app.icenux.wpview.ui.FaceBoxes
import app.icenux.wpview.ui.PhotoError
import app.icenux.wpview.ui.faceAt
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import kotlinx.coroutines.flow.first
import me.saket.telephoto.zoomable.ZoomableImageState
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage

/**
 * What to load for an item (F-08).
 *
 * @property placeholder Shown until [data] is displayed; `null` = nothing in between.
 * @property data The image to display.
 */
internal data class ImageSources(val placeholder: String?, val data: String)

/**
 * Progressive loading: the thumbnail first, then the preview; the original only after the user
 * zoomed in, when the host gives a separate preview. Without a preview the original loads right
 * away over the thumbnail. A video shows its poster.
 */
internal fun imageSources(item: ViewerItem, zoomed: Boolean): ImageSources {
    val preview = item.previewSrc
    return when {
        item.type == MediaType.Video -> ImageSources(placeholder = null, data = item.thumbSrc)
        preview == null -> ImageSources(placeholder = item.thumbSrc.takeIf { it != item.fullSrc }, data = item.fullSrc)
        zoomed -> ImageSources(placeholder = preview, data = item.fullSrc)
        else -> ImageSources(placeholder = item.thumbSrc.takeIf { it != preview }, data = preview)
    }
}

/** Holds the layout coordinates of the content for converting gesture points to the screen. */
private class CoordinatesRef {
    var value: LayoutCoordinates? = null
}

/**
 * One item on the stage. A photo zooms and pans (telephoto); a video shows its poster until the
 * player arrives (M4). A failed load shows `viewer.photoError`, gestures keep working.
 *
 * Over a photo it draws [faces] (F-50); a tap on a box goes to [onFaceTap] instead of
 * toggling the chrome (F-51).
 *
 * @param onLongPress Long press with the point in screen px; `null` = no context menu.
 * @param onFaceTap Tap on a face box with the face id and the point in screen px; `null` = taps
 *   on boxes toggle the chrome like anywhere else.
 */
@Composable
internal fun ItemView(
    item: ViewerItem,
    imageLoader: ImageLoader,
    zoom: ZoomableImageState,
    doubleTapFactor: Float,
    onTap: () -> Unit,
    onLongPress: ((Offset) -> Unit)?,
    modifier: Modifier = Modifier,
    faces: List<FaceBox> = emptyList(),
    onFaceTap: ((faceId: String, at: Offset) -> Unit)? = null,
) {
    val slop = with(LocalDensity.current) { TAP_SLOP.toPx() }
    val coordinates = remember { CoordinatesRef() }
    val context = LocalPlatformContext.current
    var zoomedOnce by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(zoom) {
        snapshotFlow { zoom.isZoomedIn }.first { it }
        zoomedOnce = true
    }
    val sources = imageSources(item, zoomedOnce)
    var failed by remember(sources.data) { mutableStateOf(false) }
    val description = displayFilename(item)
    val track = Modifier.fillMaxSize().onGloballyPositioned { coordinates.value = it }

    Box(modifier.fillMaxSize()) {
        when {
            failed -> PhotoError(track.tapAndLongPress({ coordinates.value }, onTap, onLongPress))

            item.type == MediaType.Video -> AsyncImage(
                model = cached(context, sources.data),
                contentDescription = description,
                imageLoader = imageLoader,
                contentScale = ContentScale.Fit,
                onError = { failed = true },
                modifier = track.tapAndLongPress({ coordinates.value }, onTap, onLongPress),
            )

            else -> {
                val placeholder = sources.placeholder
                if (placeholder != null && !zoom.isImageDisplayed && !zoom.isPlaceholderDisplayed) {
                    AsyncImage(
                        model = cached(context, placeholder),
                        contentDescription = null,
                        imageLoader = imageLoader,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                val request = remember(context, sources) {
                    ImageRequest.Builder(context)
                        .data(sources.data)
                        .memoryCacheKey(sources.data)
                        .placeholderMemoryCacheKey(sources.placeholder?.let { MemoryCache.Key(it) })
                        .listener(onError = { _, _ -> failed = true })
                        .build()
                }
                ZoomableAsyncImage(
                    model = request,
                    contentDescription = description,
                    imageLoader = imageLoader,
                    state = zoom,
                    contentScale = ContentScale.Fit,
                    onClick = { point ->
                        // A tap on a face box belongs to the face, anywhere else it toggles the chrome.
                        val face = onFaceTap?.let { faces.faceAt(point, zoom.contentBounds, slop) }
                        if (face != null) onFaceTap(face.id, coordinates.value.toScreen(point)) else onTap()
                    },
                    onLongClick = onLongPress?.let { report -> { point -> report(coordinates.value.toScreen(point)) } },
                    onDoubleClick = doubleTapZoom(doubleTapFactor),
                    modifier = track,
                )
                if (faces.isNotEmpty() && !failed) {
                    FaceBoxes(faces, bounds = { zoom.contentBounds })
                }
            }
        }
    }
}

/** A request whose memory cache key is its source, so the next stage can use it as placeholder. */
private fun cached(context: coil3.PlatformContext, data: String): ImageRequest =
    ImageRequest.Builder(context).data(data).memoryCacheKey(data).build()

/**
 * Where the photo lies in the zoomable's coordinates after zoom and pan. The replacement API
 * (`coordinateSystem.contentBounds`) returns spatial rects tied to a coordinate system; the plain
 * rect is all the face boxes need.
 */
@Suppress("DEPRECATION")
private val ZoomableImageState.contentBounds: androidx.compose.ui.geometry.Rect
    get() = zoomableState.transformedContentBounds
