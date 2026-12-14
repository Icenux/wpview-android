package app.icenux.wpview.view

import app.icenux.wpview.contract.ViewerItem

/** How many neighbours on each side stay composed, and so loaded, around the current item (F-09). */
internal const val PRELOAD_RADIUS = 1

/** An item placed on the stage: [offset] 0 is the current item, −1 the previous, 1 the next. */
internal data class StageSlot(val offset: Int, val item: ViewerItem)

/**
 * The items kept on the stage around [index]. The neighbours are laid out next to the current
 * item, so a swipe slides them in already loaded. Out of range = nothing.
 */
internal fun stageSlots(items: List<ViewerItem>, index: Int, radius: Int = PRELOAD_RADIUS): List<StageSlot> {
    if (index !in items.indices) return emptyList()
    return (-radius..radius).mapNotNull { offset -> items.getOrNull(index + offset)?.let { StageSlot(offset, it) } }
}
