package app.icenux.wpview.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide

/** Test tag of the row of tag chips. */
internal const val TAG_CHIPS_TAG = "wpview-tag-chips"

private val ChipBackground = Color.White.copy(alpha = 0.18f)

/**
 * Chips of the assigned tags, a row of their own above the bottom bar (R-04). With [onRemove]
 * each chip has a cross; without it the chips only show the tags (R-12).
 *
 * @param labels Text per tag id; a tag without one shows its id.
 */
@Composable
internal fun TagChips(tagIds: List<String>, labels: Map<String, String>, onRemove: ((String) -> Unit)?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .testTag(TAG_CHIPS_TAG),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (id in tagIds) {
            val label = labels[id] ?: id
            val removeLabel = texts.format(Text.RemoveTag, "tag" to label)
            Row(
                modifier = Modifier
                    .height(MinTouchTarget)
                    .drawBehind {
                        // The chip is drawn 32 dp tall; the row is 48 dp so its remove button is a full target.
                        val chip = 32.dp.toPx()
                        drawRoundRect(
                            ChipBackground,
                            topLeft = Offset(0f, (size.height - chip) / 2),
                            size = Size(size.width, chip),
                            cornerRadius = CornerRadius(chip / 2),
                        )
                    }
                    .padding(start = 12.dp, end = if (onRemove != null) 0.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(label, style = TextStyle(color = ChromeContent, fontSize = 14.sp))
                if (onRemove != null) {
                    Box(
                        modifier = Modifier
                            .size(MinTouchTarget)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onRemove(id) }
                            .semantics { contentDescription = removeLabel },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(Lucide.X, contentDescription = null, colorFilter = ColorFilter.tint(ChromeContent), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
