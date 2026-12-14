package app.icenux.wpview.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.icenux.wpview.contract.ColorLabel
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide

/** Display color of a color label. */
internal fun ColorLabel.color(): Color = when (this) {
    ColorLabel.Red -> Color(0xFFEF4444)
    ColorLabel.Yellow -> Color(0xFFEAB308)
    ColorLabel.Green -> Color(0xFF22C55E)
    ColorLabel.Blue -> Color(0xFF3B82F6)
    ColorLabel.Purple -> Color(0xFF8B5CF6)
}

private fun ColorLabel?.text(): Text = when (this) {
    null -> Text.LabelNone
    ColorLabel.Red -> Text.LabelRed
    ColorLabel.Yellow -> Text.LabelYellow
    ColorLabel.Green -> Text.LabelGreen
    ColorLabel.Blue -> Text.LabelBlue
    ColorLabel.Purple -> Text.LabelPurple
}

/** `circle` filled with the label's color, outlined in [stroke]. */
@Composable
internal fun rememberLabelIcon(label: ColorLabel, stroke: Color) =
    remember(label, stroke) { Lucide.circleFilled(label.color(), stroke) }

/**
 * Color label choice (F-24): none (`circle-off`), red, yellow, green, blue, purple. Tapping the
 * current label picks none.
 */
@Composable
internal fun ColorLabelPicker(value: ColorLabel?, onPick: (ColorLabel?) -> Unit) {
    val colors = panelColors
    Row {
        for (option in listOf(null) + ColorLabel.entries) {
            val current = option == value
            val ring = if (current) Modifier.border(2.dp, Accent, CircleShape) else Modifier
            ChromeIconButton(
                icon = if (option == null) Lucide.CircleOff else rememberLabelIcon(option, colors.content),
                label = texts[option.text()],
                onClick = { onPick(if (current) null else option) },
                tint = if (option == null) colors.content else null,
                modifier = ring.semantics { selected = current },
            )
        }
    }
}
