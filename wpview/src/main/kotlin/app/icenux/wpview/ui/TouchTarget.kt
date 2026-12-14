package app.icenux.wpview.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The smallest touch target of a control, each way (Android accessibility guidelines). */
internal val MinTouchTarget = 48.dp

/**
 * Makes the control at least [MinTouchTarget] each way and centres what is inside. Put the click
 * and the semantics before it and the drawn shape after it: the finger and TalkBack get 48 dp,
 * the control keeps the size it is drawn at. Never larger than the space the parent gives.
 */
internal fun Modifier.touchTarget(minWidth: Dp = MinTouchTarget, minHeight: Dp = MinTouchTarget): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val width = maxOf(placeable.width, minWidth.roundToPx(), constraints.minWidth).coerceAtMost(constraints.maxWidth)
        val height = maxOf(placeable.height, minHeight.roundToPx(), constraints.minHeight).coerceAtMost(constraints.maxHeight)
        layout(width, height) {
            placeable.place((width - placeable.width) / 2, (height - placeable.height) / 2)
        }
    }
