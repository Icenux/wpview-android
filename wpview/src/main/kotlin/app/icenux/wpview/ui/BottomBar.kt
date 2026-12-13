package app.icenux.wpview.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import app.icenux.wpview.actions.Action
import app.icenux.wpview.actions.BarSlot
import app.icenux.wpview.contract.ColorLabel
import app.icenux.wpview.contract.ItemState
import app.icenux.wpview.contract.TagOption
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide

/** Test tag of the row of bottom bar buttons. */
internal const val BOTTOM_BAR_TAG = "wpview-bottom-bar"

/** Narrowest a button gets when every action is offered on a small phone. */
private val MinButtonWidth = 32.dp

/**
 * What the bottom bar's buttons do; each was already let through by the capability gate.
 * Quick rotate, quick crop and the editor arrive with the editing milestone.
 */
internal class BarActions(
    val rate: (Int) -> Unit = {},
    val favorite: (Boolean) -> Unit = {},
    val colorLabel: (ColorLabel?) -> Unit = {},
    val tagToggle: (String) -> Unit = {},
    val rotateLeft: () -> Unit = {},
    val rotateRight: () -> Unit = {},
    val crop: () -> Unit = {},
    val edit: () -> Unit = {},
    val info: () -> Unit = {},
    val share: () -> Unit = {},
    val delete: () -> Unit = {},
    val restore: () -> Unit = {},
)

/**
 * The bottom chrome: chips of the item's tags (R-04), the photobar (F-10) and one centred row of
 * icon buttons (R-02) in the order of [slots]. Shows nothing when there is nothing to show.
 *
 * @param shown The item's state with the optimistic changes on top.
 * @param tagsEditable Whether chips get a cross for removing the tag.
 * @param photoBar The photobar when it is open; `null` = closed.
 */
@Composable
internal fun BottomChrome(
    slots: List<BarSlot>,
    shown: ItemState,
    availableTags: List<TagOption>,
    tagsEditable: Boolean,
    actions: BarActions,
    modifier: Modifier = Modifier,
    photoBar: (@Composable () -> Unit)? = null,
) {
    val tags = shown.tags.orEmpty()
    if (slots.isEmpty() && tags.isEmpty() && photoBar == null) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, ChromeScrim)))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(top = 16.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (tags.isNotEmpty()) {
            val labels = availableTags.mapNotNull { tag -> tag.label?.let { tag.id to it } }.toMap()
            TagChips(tags, labels, onRemove = if (tagsEditable) actions.tagToggle else null)
        }
        photoBar?.invoke()
        if (slots.isNotEmpty()) BottomBar(slots, shown, availableTags, actions)
    }
}

/** One row of buttons, narrowed evenly when all of them do not fit at the full touch size. */
@Composable
private fun BottomBar(slots: List<BarSlot>, shown: ItemState, availableTags: List<TagOption>, actions: BarActions) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = min(ChromeButtonSize, maxOf(maxWidth / slots.size, MinButtonWidth))
        Row(
            modifier = Modifier.fillMaxWidth().testTag(BOTTOM_BAR_TAG),
            horizontalArrangement = Arrangement.Center,
        ) {
            var open by remember { mutableStateOf<Action?>(null) }
            for (slot in slots) {
                Box {
                    BarButton(slot, shown, width, actions, onOpen = { open = slot.action })
                    if (open == slot.action) {
                        AnchoredPanel(onDismiss = { open = null }) {
                            when (slot.action) {
                                Action.Rate -> RatingPicker(shown.rating ?: 0) {
                                    open = null
                                    actions.rate(it)
                                }
                                Action.ColorLabel -> ColorLabelPicker(shown.colorLabel) {
                                    open = null
                                    actions.colorLabel(it)
                                }
                                Action.Tags -> TagPicker(availableTags, shown.tags.orEmpty(), actions.tagToggle)
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BarButton(slot: BarSlot, shown: ItemState, width: Dp, actions: BarActions, onOpen: () -> Unit) {
    fun use(action: () -> Unit): (() -> Unit)? = if (slot.interactive) action else null
    when (slot.action) {
        Action.Rate -> {
            val rating = shown.rating ?: 0
            ChromeIconButton(
                icon = if (rating > 0) Lucide.StarFilled else Lucide.Star,
                label = texts[Text.Rate],
                onClick = use(onOpen),
                badge = rating.takeIf { it > 0 }?.toString(),
                width = width,
            )
        }
        Action.Favorite -> {
            val favorite = shown.favorite == true
            ChromeIconButton(
                icon = if (favorite) Lucide.HeartFilled else Lucide.Heart,
                label = texts[if (favorite) Text.Unfavorite else Text.Favorite],
                onClick = use { actions.favorite(!favorite) },
                tint = if (favorite) FavoriteRed else ChromeContent,
                width = width,
            )
        }
        Action.ColorLabel -> {
            val label = shown.colorLabel
            ChromeIconButton(
                icon = if (label != null) rememberLabelIcon(label, ChromeContent) else Lucide.Circle,
                label = texts[Text.ColorLabel],
                onClick = use(onOpen),
                tint = if (label != null) null else ChromeContent,
                width = width,
            )
        }
        Action.Tags -> ChromeIconButton(Lucide.Tag, texts[Text.Tags], use(onOpen), width = width)
        Action.RotateLeft -> ChromeIconButton(Lucide.RotateCcw, texts[Text.RotateLeft], use(actions.rotateLeft), width = width)
        Action.RotateRight -> ChromeIconButton(Lucide.RotateCw, texts[Text.RotateRight], use(actions.rotateRight), width = width)
        Action.Crop -> ChromeIconButton(Lucide.Crop, texts[Text.Crop], use(actions.crop), width = width)
        Action.Edit -> ChromeIconButton(Lucide.WandSparkles, texts[Text.Edit], use(actions.edit), width = width)
        Action.Info -> ChromeIconButton(Lucide.Info, texts[Text.Info], use(actions.info), width = width)
        Action.Share -> ChromeIconButton(Lucide.Share2, texts[Text.Share], use(actions.share), width = width)
        Action.Delete -> ChromeIconButton(Lucide.Trash2, texts[Text.Delete], use(actions.delete), width = width)
        Action.Restore -> ChromeIconButton(Lucide.ArchiveRestore, texts[Text.Restore], use(actions.restore), width = width)
        Action.Slideshow, Action.FaceTap, Action.VideoFrame, Action.PictureInPicture -> Unit
    }
}
