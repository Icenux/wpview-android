package app.icenux.wpview.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide

/**
 * Five stars over the rating button (F-20): a tap sets the value, a tap on the current value
 * clears it to 0.
 */
@Composable
internal fun RatingPicker(value: Int, onPick: (Int) -> Unit) {
    val colors = panelColors
    Row {
        for (star in 1..5) {
            ChromeIconButton(
                icon = if (star <= value) Lucide.StarFilled else Lucide.Star,
                label = texts.format(Text.RatingValue, "n" to star),
                onClick = { onPick(if (star == value) 0 else star) },
                tint = colors.content,
                modifier = Modifier.semantics { selected = star == value },
            )
        }
    }
}
