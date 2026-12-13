package app.icenux.wpview.present

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.icenux.wpview.contract.Direction
import app.icenux.wpview.contract.HasMore
import app.icenux.wpview.contract.MediaType
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.i18n.Text
import app.icenux.wpview.i18n.texts
import app.icenux.wpview.icons.Lucide
import coil3.ImageLoader
import coil3.compose.AsyncImage

/** Test tag of the photobar's list. */
internal const val PHOTO_BAR_TAG = "wpview-photobar"

/** Test tag of an item's thumbnail in the photobar. */
internal fun photoBarItemTag(id: String): String = "wpview-photobar-$id"

/** How close to the end of the list (in thumbnails) the photobar asks for more items. */
internal const val PHOTO_BAR_EDGE = 4

private val ThumbSize = 56.dp
private val CurrentSize = 68.dp
private val ThumbShape = RoundedCornerShape(6.dp)

/**
 * The photobar (F-10, port of the web `PhotoBar.tsx`): thumbnails of the window in one row, the
 * current item larger, highlighted and scrolled to the middle. A tap proposes the item's index;
 * a drag scrolls the row and never navigates (S-57). Scrolled near an end of the window it asks
 * [onRequestMore] for more, once per direction and window size (S-52); a window extended at the
 * start keeps the visible thumbnails in place because the rows are keyed by id.
 */
@Composable
internal fun PhotoBar(
    items: List<ViewerItem>,
    index: Int,
    imageLoader: ImageLoader,
    hasMore: HasMore,
    onSelect: (Int) -> Unit,
    onRequestMore: ((Direction) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = index.coerceAtLeast(0))
    val placed = remember { BooleanArray(1) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Padding of half the free width puts the first visible thumbnail, the current one, in the middle.
        val side = ((maxWidth - CurrentSize) / 2).coerceAtLeast(0.dp)
        LaunchedEffect(index, items.size) {
            if (index !in items.indices) return@LaunchedEffect
            // The first placement jumps, later moves glide.
            if (placed[0]) state.animateScrollToItem(index) else state.scrollToItem(index)
            placed[0] = true
        }
        EdgeRequests(state, items.size, hasMore, onRequestMore)
        LazyRow(
            state = state,
            modifier = Modifier.fillMaxWidth().height(CurrentSize).testTag(PHOTO_BAR_TAG),
            contentPadding = PaddingValues(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { itemIndex, item ->
                Thumb(
                    item = item,
                    position = itemIndex + 1,
                    current = itemIndex == index,
                    imageLoader = imageLoader,
                    size = if (itemIndex == index) CurrentSize else ThumbSize,
                    onClick = { onSelect(itemIndex) },
                )
            }
        }
    }
}

/** Asks for the next window when the row is scrolled near one of its ends. */
@Composable
private fun EdgeRequests(
    state: LazyListState,
    size: Int,
    hasMore: HasMore,
    onRequestMore: ((Direction) -> Unit)?,
) {
    val request by rememberUpdatedState(onRequestMore)
    val more by rememberUpdatedState(hasMore)
    // Each direction is asked at most once per window size, like on the web.
    val asked = remember { IntArray(2) { -1 } }
    LaunchedEffect(state, size) {
        snapshotFlow {
            val visible = state.layoutInfo.visibleItemsInfo
            (visible.firstOrNull()?.index ?: -1) to (visible.lastOrNull()?.index ?: -1)
        }.collect { (first, last) ->
            val call = request ?: return@collect
            if (first < 0 || size == 0) return@collect
            if (first < PHOTO_BAR_EDGE && more.prev && asked[0] != size) {
                asked[0] = size
                call(Direction.Prev)
            }
            if (last >= size - PHOTO_BAR_EDGE && more.next && asked[1] != size) {
                asked[1] = size
                call(Direction.Next)
            }
        }
    }
}

@Composable
private fun Thumb(
    item: ViewerItem,
    position: Int,
    current: Boolean,
    imageLoader: ImageLoader,
    size: Dp,
    onClick: () -> Unit,
) {
    val label = texts.format(Text.PhotoBarItem, "n" to position)
    Box(
        Modifier
            .size(size)
            .clip(ThumbShape)
            .background(Color.White.copy(alpha = 0.08f))
            .then(if (current) Modifier.border(2.dp, Color.White, ThumbShape) else Modifier)
            .selectable(selected = current, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(photoBarItemTag(item.id)),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = item.thumbSrc,
            contentDescription = null,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (item.type == MediaType.Video) {
            Image(
                imageVector = Lucide.Play,
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(18.dp).padding(1.dp),
            )
        }
    }
}
