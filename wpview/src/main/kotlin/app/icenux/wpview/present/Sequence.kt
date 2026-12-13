package app.icenux.wpview.present

import app.icenux.wpview.contract.MediaType
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.SlideshowContent
import app.icenux.wpview.contract.ViewerItem

/** What the slideshow does next. */
internal sealed interface NextSlide {
    /** Move to [index] of the window. */
    data class Go(val index: Int) : NextSlide

    /** End of the window, but the host has more (`hasMore.next`): wait for the next window. */
    data object Wait : NextSlide

    /** Nothing left: the slideshow stops. */
    data object End : NextSlide
}

private fun ViewerItem.playsIn(content: SlideshowContent): Boolean = when (content) {
    SlideshowContent.All -> true
    SlideshowContent.Photos -> type != MediaType.Video
    SlideshowContent.Videos -> type == MediaType.Video
}

/**
 * Order of the slideshow (port of the web `sequence.ts`): in turn or at random, only the items
 * `slideshowContent` allows, starting over with `slideshowLoop`. It works on the window [items]
 * only, not on the whole gallery, so shuffle and loop stay in the window (CONTRACT, windowing).
 */
internal fun nextSlide(
    items: List<ViewerItem>,
    index: Int,
    settings: Settings,
    hasMoreNext: Boolean,
    random: () -> Double = Math::random,
): NextSlide {
    val others = items.indices.filter { it != index && items[it].playsIn(settings.slideshowContent) }
    if (settings.slideshowShuffle) {
        if (others.isEmpty()) return NextSlide.End
        val pick = (random() * others.size).toInt().coerceIn(0, others.lastIndex)
        return NextSlide.Go(others[pick])
    }
    others.firstOrNull { it > index }?.let { return NextSlide.Go(it) }
    if (hasMoreNext) return NextSlide.Wait
    if (settings.slideshowLoop) others.firstOrNull { it < index }?.let { return NextSlide.Go(it) }
    return NextSlide.End
}
