package app.icenux.wpview.present

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.icenux.wpview.contract.SlideshowTransition
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.view.imageSources
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay

/** Length of the fade, zoom, flip and blur transitions; the index is proposed when it ends. */
internal const val TRANSITION_MS = 400

/** Shortest time per slide; a smaller `slideshowMs` from the host counts as this. */
internal const val MIN_SLIDE_MS = 1_000

/** Test tag of the incoming layer of a running transition. */
internal const val TRANSITION_TAG = "wpview-transition"

/** How far the incoming layer is turned at the start of a flip, in degrees. */
private const val FLIP_DEGREES = 90f

/** Blur radius at the far end of a blur transition, in dp. */
private const val BLUR_DP = 24f

/**
 * One step of the slideshow: move to [target] (index in the window), showing [item] on the way.
 * The stage animates it and proposes the index after the animation (S-51).
 */
internal data class SlideStep(val target: Int, val item: ViewerItem, val transition: SlideshowTransition)

/**
 * How a layer looks at a point of a transition.
 *
 * @property rotationY Turn around the vertical axis in degrees.
 * @property blur Blur radius in dp; `0` = sharp.
 */
internal data class LayerLook(val alpha: Float, val scale: Float = 1f, val rotationY: Float = 0f, val blur: Float = 0f)

/**
 * Looks of the outgoing (first) and the incoming (second) layer at [progress] 0..1 (port of the
 * web `overlayStyles`). `Slide` reaching here is a target that is not the neighbour: it fades.
 */
internal fun transitionLooks(transition: SlideshowTransition, progress: Float): Pair<LayerLook, LayerLook> {
    val p = progress.coerceIn(0f, 1f)
    return when (transition) {
        SlideshowTransition.Zoom -> LayerLook(alpha = 1 - p, scale = 1 + 0.3f * p) to
            LayerLook(alpha = p, scale = 0.75f + 0.25f * p)
        SlideshowTransition.Flip -> LayerLook(alpha = 1 - p, rotationY = 0f - FLIP_DEGREES * p) to
            LayerLook(alpha = p, rotationY = FLIP_DEGREES * (1 - p))
        SlideshowTransition.Blur -> LayerLook(alpha = 1 - p, blur = BLUR_DP * p) to
            LayerLook(alpha = p, blur = BLUR_DP * (1 - p))
        SlideshowTransition.None, SlideshowTransition.Fade, SlideshowTransition.Slide ->
            LayerLook(alpha = 1 - p) to LayerLook(alpha = p)
    }
}

/**
 * The incoming item of a transition: its picture without gestures (a video shows its poster).
 * Requested under the same memory cache keys as the stage, so a preloaded neighbour shows at once.
 */
@Composable
internal fun IncomingItem(item: ViewerItem, imageLoader: ImageLoader, modifier: Modifier = Modifier) {
    val sources = imageSources(item, zoomed = false)
    val context = LocalPlatformContext.current
    val request = remember(context, sources) {
        ImageRequest.Builder(context)
            .data(sources.data)
            .memoryCacheKey(sources.data)
            .placeholderMemoryCacheKey(sources.placeholder?.let { MemoryCache.Key(it) })
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        imageLoader = imageLoader,
        contentScale = ContentScale.Fit,
        modifier = modifier.fillMaxSize(),
    )
}

/**
 * Drives the slideshow (port of the web `Slideshow.tsx`): while [active], waits [intervalMs] on
 * a photo and asks [onAdvance] for the next step. A video is not timed (CONTRACT): with
 * [holdForVideo] the step comes when [videoEnded]. [onAdvance] returns `false` when there is
 * nowhere to go, and the slideshow ends through [onExit]; it returns `true` both after starting a
 * step and while waiting for the next window. Either way it is asked again after another interval
 * on the same item: the next window may have come, or the host did not take the step.
 *
 * The timer starts over with every item ([itemKey]), so each item gets its full interval.
 */
@Composable
internal fun SlideshowTimer(
    active: Boolean,
    itemKey: Any?,
    intervalMs: Int,
    holdForVideo: Boolean,
    videoEnded: Boolean,
    onAdvance: () -> Boolean,
    onExit: () -> Unit,
) {
    val advance by rememberUpdatedState(onAdvance)
    val exit by rememberUpdatedState(onExit)
    val interval = intervalMs.coerceAtLeast(MIN_SLIDE_MS).toLong()
    LaunchedEffect(active, itemKey, interval, holdForVideo, videoEnded) {
        if (!active || (holdForVideo && !videoEnded)) return@LaunchedEffect
        if (!holdForVideo) delay(interval)
        while (true) {
            if (!advance()) {
                exit()
                return@LaunchedEffect
            }
            delay(interval)
        }
    }
}
