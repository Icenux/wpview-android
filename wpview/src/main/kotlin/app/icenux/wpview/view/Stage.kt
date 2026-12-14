package app.icenux.wpview.view

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import app.icenux.wpview.contract.FaceBox
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.gestures.SwipeAxis
import app.icenux.wpview.gestures.SwipeListener
import app.icenux.wpview.gestures.SwipeOutcome
import app.icenux.wpview.gestures.SwipeThresholds
import app.icenux.wpview.gestures.dismissAlpha
import app.icenux.wpview.gestures.isZoomedIn
import app.icenux.wpview.gestures.rememberPhotoZoomState
import app.icenux.wpview.gestures.secondaryClick
import app.icenux.wpview.gestures.swipeGestures
import app.icenux.wpview.gestures.swipeOutcome
import app.icenux.wpview.video.VideoController
import coil3.ImageLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomableImageState

/** Test tag of the stage (the area that takes the gestures). */
internal const val STAGE_TAG = "wpview-stage"

/** Duration of the slide after a committed swipe; the index is proposed when it ends. */
internal const val SWIPE_SETTLE_MS = 200

/** How long the stage waits for the host to apply a proposed index before sliding back. */
internal const val INDEX_WAIT_MS = 1_000L

/** A committed swipe waiting for the host: the stage stays slid until the current item changes. */
private data class Pending(val fromId: String)

/** Things the swipe listener reads at the moment of the gesture. */
private class StageInputs(
    val items: List<ViewerItem>,
    val index: Int,
    val onIndexChange: (Int) -> Unit,
    val onClose: (() -> Unit)?,
)

private class ZoomRef {
    var current: ZoomableImageState? = null
}

private class StageCoordinates {
    var value: LayoutCoordinates? = null
}

/**
 * The stage: the current item with its neighbours laid out left and right (F-09), one-finger
 * swipe to navigate (F-01) and to close (F-04), zoom and pan of the current photo (F-03).
 *
 * A committed swipe first slides the neighbour fully in and only then proposes the new index
 * (S-01). The viewer never changes the index itself: it keeps the slid position until the host
 * applies it, and slides back when the host does not within [INDEX_WAIT_MS].
 *
 * A long press or a right click on the current item reports [onContextMenu] (R-13).
 *
 * @param faces Face boxes to draw per item id; empty when faces are hidden.
 * @param onFaceTap Tap on a face box (item id, face id, screen point); `null` = no face taps.
 * @param video Player of the current item when it is a video.
 */
@Composable
internal fun Stage(
    items: List<ViewerItem>,
    index: Int,
    imageLoader: ImageLoader,
    doubleTapFactor: Float,
    onIndexChange: (Int) -> Unit,
    onClose: (() -> Unit)?,
    onTap: () -> Unit,
    onContextMenu: ((String, Offset) -> Unit)?,
    modifier: Modifier = Modifier,
    faces: (String) -> List<FaceBox> = { emptyList() },
    onFaceTap: ((itemId: String, faceId: String, at: Offset) -> Unit)? = null,
    video: VideoController? = null,
    settings: Settings = Settings(),
) {
    val stageCoordinates = remember { StageCoordinates() }
    val contextMenu by rememberUpdatedState(onContextMenu)
    val density = LocalDensity.current
    val thresholds = remember(density) { SwipeThresholds.of(density) }
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var width by remember { mutableFloatStateOf(0f) }
    var pending by remember { mutableStateOf<Pending?>(null) }
    val zoomRef = remember { ZoomRef() }
    val current = items.getOrNull(index)

    // The host applied the index (or changed it otherwise): the new current item sits in the middle.
    val moved = pending.let { it != null && it.fromId != current?.id }
    LaunchedEffect(moved) {
        if (moved) {
            offsetX.snapTo(0f)
            pending = null
        }
    }
    LaunchedEffect(pending) {
        val waiting = pending ?: return@LaunchedEffect
        delay(INDEX_WAIT_MS)
        if (pending == waiting) {
            pending = null
            offsetX.animateTo(0f, tween(SWIPE_SETTLE_MS))
        }
    }

    val inputs by rememberUpdatedState(StageInputs(items, index, onIndexChange, onClose))
    val listener = remember(scope) {
        object : SwipeListener {
            override fun canStart(): Boolean =
                pending == null && !offsetX.isRunning && zoomRef.current?.isZoomedIn != true

            override fun onDrag(axis: SwipeAxis, dx: Float, dy: Float) {
                scope.launch {
                    if (axis == SwipeAxis.Horizontal) offsetX.snapTo(dx) else offsetY.snapTo(dy.coerceAtLeast(0f))
                }
            }

            override fun onEnd(axis: SwipeAxis, dx: Float, dy: Float) {
                val now = inputs
                val next = now.items.getOrNull(now.index + 1)
                val prev = now.items.getOrNull(now.index - 1)
                val from = now.items.getOrNull(now.index) ?: return onCancel()
                when (swipeOutcome(axis, dx, dy, canNext = next != null, canPrev = prev != null, thresholds)) {
                    SwipeOutcome.Next -> commit(-width, from.id) { now.onIndexChange(now.index + 1) }
                    SwipeOutcome.Prev -> commit(width, from.id) { now.onIndexChange(now.index - 1) }
                    SwipeOutcome.Close -> {
                        val close = now.onClose ?: return onCancel()
                        scope.launch { offsetY.snapTo(0f) }
                        close()
                    }
                    SwipeOutcome.Cancel -> onCancel()
                }
            }

            override fun onCancel() {
                scope.launch { offsetX.animateTo(0f, tween(SWIPE_SETTLE_MS)) }
                scope.launch { offsetY.animateTo(0f, tween(SWIPE_SETTLE_MS)) }
            }

            private fun commit(target: Float, fromId: String, propose: () -> Unit) {
                scope.launch {
                    offsetX.animateTo(target, tween(SWIPE_SETTLE_MS))
                    pending = Pending(fromId)
                    propose()
                }
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { width = it.width.toFloat() }
            .onGloballyPositioned { stageCoordinates.value = it }
            .testTag(STAGE_TAG)
            .secondaryClick(
                enabled = onContextMenu != null,
                coordinates = { stageCoordinates.value },
                onSecondaryClick = { at -> inputs.items.getOrNull(inputs.index)?.let { contextMenu?.invoke(it.id, at) } },
            )
            .swipeGestures(thresholds, listener),
    ) {
        for (slot in stageSlots(items, index)) {
            key(slot.item.id) {
                val zoom = rememberPhotoZoomState()
                val isCurrent = slot.offset == 0
                if (isCurrent) SideEffect { zoomRef.current = zoom }
                // A photo that is no longer current returns to the fitted size.
                LaunchedEffect(isCurrent) { if (!isCurrent) zoom.zoomableState.resetZoom(animationSpec = snap()) }
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = slot.offset * width + if (moved) 0f else offsetX.value
                            if (isCurrent) {
                                translationY = offsetY.value
                                alpha = dismissAlpha(offsetY.value, thresholds.down)
                            }
                        },
                ) {
                    ItemView(
                        item = slot.item,
                        imageLoader = imageLoader,
                        zoom = zoom,
                        doubleTapFactor = doubleTapFactor,
                        onTap = onTap,
                        onLongPress = onContextMenu?.let { report -> { at -> report(slot.item.id, at) } },
                        faces = faces(slot.item.id),
                        onFaceTap = onFaceTap?.let { report -> { faceId, at -> report(slot.item.id, faceId, at) } },
                        video = video?.takeIf { isCurrent && it.item.id == slot.item.id },
                        settings = settings,
                    )
                }
            }
        }
    }
}
