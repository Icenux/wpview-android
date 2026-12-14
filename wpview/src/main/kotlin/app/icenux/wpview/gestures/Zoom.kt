package app.icenux.wpview.gestures

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import me.saket.telephoto.zoomable.DoubleClickToZoomListener
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableImageState
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState

/** Zoom range over the fitted photo (`ux.md`: 1× to 6×). */
internal const val MAX_ZOOM = 6f

/** Below this fraction of the zoom range the photo counts as not zoomed (rounding after a pinch). */
private const val ZOOMED_IN_FRACTION = 0.02f

/** Zoom and pan of one photo (telephoto). */
@Composable
internal fun rememberPhotoZoomState(): ZoomableImageState =
    rememberZoomableImageState(rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = MAX_ZOOM)))

/** `scale > 1`: a drag pans the photo instead of swiping (S-10). */
internal val ZoomableImageState.isZoomedIn: Boolean
    get() = zoomableState.isZoomedIn

private val ZoomableState.isZoomedIn: Boolean
    get() = (zoomFraction ?: 0f) > ZOOMED_IN_FRACTION

/**
 * Double tap zooms to [factor] × the fitted size (`Settings.doubleTapZoom`) around the tapped
 * point, and a zoomed photo back to fit (R-08). Telephoto's own `cycle` counts the factor from the
 * image's pixel size, which is not what the spec means.
 */
internal fun doubleTapZoom(factor: Float): DoubleClickToZoomListener = DoubleTapZoom(factor.coerceIn(1f, MAX_ZOOM))

private class DoubleTapZoom(private val factor: Float) : DoubleClickToZoomListener {
    override suspend fun onDoubleClick(state: ZoomableState, centroid: Offset) {
        if (state.isZoomedIn) state.resetZoom() else state.zoomBy(zoomFactor = factor, centroid = centroid)
    }
}
