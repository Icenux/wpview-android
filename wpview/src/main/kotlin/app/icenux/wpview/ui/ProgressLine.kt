package app.icenux.wpview.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.icenux.wpview.contract.Progress

/** Test tag of the progress line. */
internal const val PROGRESS_TAG = "wpview-progress"

private val Track = Color.White.copy(alpha = 0.25f)

/** Share of the width the moving segment of an indeterminate line takes. */
private const val SEGMENT = 0.3f

/**
 * Thin progress line at the bottom edge while the host prepares or downloads the item's file
 * (F-12); [progress] comes from `ItemState.progress`.
 */
@Composable
internal fun ProgressLine(progress: Progress, modifier: Modifier = Modifier) {
    val line = modifier.fillMaxWidth().height(3.dp).testTag(PROGRESS_TAG)
    when (progress) {
        is Progress.Determinate -> {
            val fraction = progress.fraction.coerceIn(0f, 1f)
            Canvas(line.semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) }) {
                drawRect(Track)
                drawRect(Accent, size = Size(size.width * fraction, size.height))
            }
        }
        Progress.Indeterminate -> {
            val start by rememberInfiniteTransition(label = "progress").animateFloat(
                initialValue = -SEGMENT,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1_200, easing = LinearEasing), RepeatMode.Restart),
                label = "segment",
            )
            Canvas(line.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }) {
                drawRect(Track)
                val left = (start * size.width).coerceAtLeast(0f)
                val right = ((start + SEGMENT) * size.width).coerceAtMost(size.width)
                if (right > left) drawRect(Accent, topLeft = Offset(left, 0f), size = Size(right - left, size.height))
            }
        }
    }
}
