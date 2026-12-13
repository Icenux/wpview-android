package app.icenux.wpview.gestures

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration

/** Long press without moving past the tap threshold opens the context menu (R-13). */
internal const val LONG_PRESS_MS = 500L

/**
 * The platform's gesture configuration with the spec's long press (500 ms) and tap threshold
 * (8 dp), so every detector in the viewer (including telephoto's) uses the same values.
 */
private class ViewerViewConfiguration(base: ViewConfiguration, private val slop: Float) : ViewConfiguration by base {
    override val longPressTimeoutMillis: Long get() = LONG_PRESS_MS
    override val touchSlop: Float get() = slop
}

/** Provides the spec's gesture timing and thresholds to [content]. */
@Composable
internal fun ViewerGestureConfiguration(content: @Composable () -> Unit) {
    val base = LocalViewConfiguration.current
    val density = LocalDensity.current
    val configuration = remember(base, density) { ViewerViewConfiguration(base, with(density) { TAP_SLOP.toPx() }) }
    CompositionLocalProvider(LocalViewConfiguration provides configuration, content = content)
}

/** A point in [coordinates] in screen px, as `onContextMenu` reports it. */
internal fun LayoutCoordinates?.toScreen(local: Offset): Offset =
    if (this == null || !isAttached) local else localToScreen(local)

/**
 * Tap and long press on content without zoom (video poster, error state). The long press
 * reports the point in screen px.
 */
internal fun Modifier.tapAndLongPress(
    coordinates: () -> LayoutCoordinates?,
    onTap: () -> Unit,
    onLongPress: ((Offset) -> Unit)?,
): Modifier = pointerInput(onLongPress != null) {
    detectTapGestures(
        onTap = { onTap() },
        onLongPress = onLongPress?.let { report -> { report(coordinates().toScreen(it)) } },
    )
}

/**
 * Right click (secondary mouse button) reports the point in screen px, like a long press
 * (R-13). The whole click is consumed before the content sees it, so it neither toggles the
 * chrome nor starts a swipe.
 */
internal fun Modifier.secondaryClick(
    enabled: Boolean,
    coordinates: () -> LayoutCoordinates?,
    onSecondaryClick: (Offset) -> Unit,
): Modifier = if (!enabled) {
    this
} else {
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val press = awaitPointerEvent(PointerEventPass.Initial)
                if (press.type != PointerEventType.Press || !press.buttons.isSecondaryPressed) continue
                press.changes.forEach { it.consume() }
                onSecondaryClick(coordinates().toScreen(press.changes.first().position))
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }
}
