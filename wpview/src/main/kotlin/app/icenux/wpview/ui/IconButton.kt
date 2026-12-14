package app.icenux.wpview.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Color of icons and text on the black viewer. */
internal val ChromeContent = Color.White

/** Background of an active toggle in the chrome. */
private val ActiveBackground = Color.White.copy(alpha = 0.22f)

/** Size of a chrome button: the recommended touch target. */
internal val ChromeButtonSize = 48.dp

/**
 * Round icon button of the chrome; [label] is its content description.
 *
 * @param onClick `null` = the icon only shows a value and cannot be used (R-12).
 * @param selected State of a toggle (highlighted when on); `null` = a plain button.
 * @param tint Color of the icon; `null` = the icon's own colors.
 * @param badge Short text drawn over the middle of the icon (the rating in a filled star).
 * @param width Width of the button; narrower than [ChromeButtonSize] only when the bar is full.
 */
@Composable
internal fun ChromeIconButton(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    tint: Color? = ChromeContent,
    badge: String? = null,
    width: Dp = ChromeButtonSize,
) {
    val action = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .height(ChromeButtonSize)
            .width(width)
            .clip(CircleShape)
            .background(if (selected == true) ActiveBackground else Color.Transparent)
            .then(action)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                if (selected != null) this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = icon,
            contentDescription = null,
            colorFilter = tint?.let { ColorFilter.tint(it) },
            modifier = Modifier.size(24.dp),
        )
        if (badge != null) {
            BasicText(
                text = badge,
                style = TextStyle(color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}
