package app.icenux.wpview.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.icenux.wpview.contract.TagOption
import app.icenux.wpview.icons.Lucide

/** Test tag of a tag's row in the picker. */
internal fun tagOptionTag(id: String): String = "wpview-tag-option-$id"

/**
 * Tag choice (F-22): the host's [options] with check marks; assigned tags the host does not
 * offer are listed too, so they can be removed. Creating a tag is outside the viewer (F-23).
 */
@Composable
internal fun TagPicker(options: List<TagOption>, assigned: List<String>, onToggle: (String) -> Unit) {
    val colors = panelColors
    val known = options.mapTo(HashSet()) { it.id }
    val rows = options + assigned.filterNot { it in known }.map { TagOption(it) }
    Column(
        Modifier
            .widthIn(min = 160.dp, max = 280.dp)
            .heightIn(max = 320.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        for (tag in rows) {
            val on = tag.id in assigned
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(tag.id) })
                    .testTag(tagOptionTag(tag.id))
                    .heightIn(min = MinTouchTarget)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (on) {
                    Image(Lucide.Check, contentDescription = null, colorFilter = ColorFilter.tint(Accent), modifier = Modifier.size(20.dp))
                } else {
                    Spacer(Modifier.size(20.dp))
                }
                BasicText(
                    text = tag.label ?: tag.id,
                    style = TextStyle(color = colors.content, fontSize = 15.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
