package app.icenux.wpview.edit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.icenux.wpview.ui.Accent
import kotlin.math.roundToInt

/** Colors of the editor: always dark (`ux.md`), so the surroundings do not skew the photo's colors. */
internal object EditorColors {
    val Background = Color(0xFF111111)
    val Raised = Color(0xFF1F1F1F)
    val Well = Color(0xFF333333)
    val Content = Color(0xFFF5F5F5)
    val Muted = Color(0xFF9CA3AF)
    val Danger = Color(0xFFEF4444)
}

internal val LabelStyle = TextStyle(color = EditorColors.Muted, fontSize = 13.sp)

/** Room for a slider's value ("-100") at the normal font size. */
private val ValueWidth = 40.dp
private val ValueFontSize = 14.sp

/**
 * A slider with its label and value. A drag is one edit step: [onDrag] reports every value and
 * [onFinished] the end (F-67). Accessibility services and tests set a value in one go.
 */
@Composable
internal fun ValueSlider(
    label: String,
    value: Int,
    range: IntRange,
    onDrag: (Int) -> Unit,
    onFinished: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BasicText(label, style = LabelStyle, modifier = Modifier.widthIn(min = 64.dp))
        Track(label, value, range, onDrag, onFinished, enabled, Modifier.weight(1f))
        // Grows with the font, but not with the value: the track must keep its width while dragged.
        val valueWidth = with(LocalDensity.current) { maxOf(ValueWidth, ValueWidth * (ValueFontSize.toDp() / ValueFontSize.value.dp)) }
        BasicText(
            text = value.toString(),
            style = TextStyle(color = EditorColors.Content, fontSize = ValueFontSize, textAlign = TextAlign.End),
            modifier = Modifier.width(valueWidth),
            softWrap = false,
            maxLines = 1,
        )
    }
}

@Composable
private fun Track(
    label: String,
    value: Int,
    range: IntRange,
    onDrag: (Int) -> Unit,
    onFinished: () -> Unit,
    enabled: Boolean,
    modifier: Modifier,
) {
    val drag by rememberUpdatedState(onDrag)
    val finish by rememberUpdatedState(onFinished)
    val span = (range.last - range.first).toFloat()
    fun valueAt(x: Float, width: Int): Int = (range.first + (x / width).coerceIn(0f, 1f) * span).roundToInt()
    Canvas(
        modifier
            .height(48.dp)
            .testTag(SLIDER_TAG)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat())
                if (enabled) {
                    setProgress { target ->
                        drag(target.roundToInt().coerceIn(range))
                        finish()
                        true
                    }
                } else {
                    disabled()
                }
            }
            .pointerInput(enabled, range) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    drag(valueAt(down.position.x, size.width))
                    down.consume()
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        drag(valueAt(change.position.x, size.width))
                        change.consume()
                    }
                    finish()
                }
            },
    ) {
        val y = size.height / 2
        val fraction = ((value - range.first) / span).coerceIn(0f, 1f)
        val track = if (enabled) EditorColors.Content.copy(alpha = 0.3f) else EditorColors.Well
        drawLine(track, Offset(0f, y), Offset(size.width, y), strokeWidth = 4.dp.toPx())
        // From zero for a range around it (adjustments), from the start otherwise.
        val zero = if (range.first < 0) ((0 - range.first) / span) * size.width else 0f
        val at = fraction * size.width
        if (enabled) drawLine(Accent, Offset(minOf(zero, at), y), Offset(maxOf(zero, at), y), strokeWidth = 4.dp.toPx())
        drawCircle(if (enabled) EditorColors.Content else EditorColors.Muted, radius = 10.dp.toPx(), center = Offset(at, y))
    }
}

internal const val SLIDER_TAG = "wpview-editor-slider"

/** A pill to pick one of several options. */
@Composable
internal fun Pill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .clip(shape)
                .background(if (selected) Accent else EditorColors.Well)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            BasicText(text, style = TextStyle(color = EditorColors.Content, fontSize = 14.sp))
        }
    }
}

/**
 * A text button with an optional icon.
 *
 * @param primary The main action (accent background); otherwise a quiet button.
 */
@Composable
internal fun TextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    color: Color = EditorColors.Content,
) {
    val shape = RoundedCornerShape(20.dp)
    val background = when {
        primary && enabled -> Accent
        primary -> EditorColors.Well
        else -> Color.Transparent
    }
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .background(background)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        val tint = if (enabled) color else EditorColors.Muted
        if (icon != null) Image(icon, contentDescription = null, colorFilter = ColorFilter.tint(tint), modifier = Modifier.size(20.dp))
        BasicText(text, style = TextStyle(color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium))
    }
}

/** A round icon button of the editor; [label] is its content description. */
@Composable
internal fun EditorIconButton(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            icon,
            contentDescription = null,
            colorFilter = ColorFilter.tint(if (enabled) EditorColors.Content else EditorColors.Muted.copy(alpha = 0.5f)),
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * A modal question inside the editor (F-69, R-10): drawn over the editor, so it survives a
 * configuration change with the editor's state and needs no window of its own.
 */
@Composable
internal fun EditorDialog(
    title: String,
    body: String,
    confirm: String,
    dismiss: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .testTag(DIALOG_TAG)
            // Taps outside the box keep editing, like a dialog's outside.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); onDismiss() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .widthIn(max = 400.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(EditorColors.Raised)
                // A tap inside the box is no tap outside.
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText(title, style = TextStyle(color = EditorColors.Content, fontSize = 20.sp, fontWeight = FontWeight.Medium))
            BasicText(body, style = TextStyle(color = EditorColors.Muted, fontSize = 15.sp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(dismiss, onDismiss)
                TextButton(confirm, onConfirm, color = EditorColors.Danger)
            }
        }
    }
}

internal const val DIALOG_TAG = "wpview-editor-dialog"
