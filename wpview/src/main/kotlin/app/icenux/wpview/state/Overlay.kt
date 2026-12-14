package app.icenux.wpview.state

import app.icenux.wpview.contract.ColorLabel
import app.icenux.wpview.contract.ItemState

/** A value the viewer has shown before the host confirmed it; wraps it so that `null` can be pending too. */
internal data class Pending<T>(val value: T)

/**
 * Optimistic changes of one item (F-26). A `null` field has nothing pending; a pending
 * [colorLabel] of `Pending(null)` means "no label".
 */
internal data class OverlayEntry(
    val rating: Pending<Int>? = null,
    val tags: Pending<List<String>>? = null,
    val favorite: Pending<Boolean>? = null,
    val colorLabel: Pending<ColorLabel?>? = null,
) {
    val isEmpty: Boolean get() = rating == null && tags == null && favorite == null && colorLabel == null

    /** This entry with [other]'s pending fields on top. */
    fun merge(other: OverlayEntry): OverlayEntry = OverlayEntry(
        rating = other.rating ?: rating,
        tags = other.tags ?: tags,
        favorite = other.favorite ?: favorite,
        colorLabel = other.colorLabel ?: colorLabel,
    )
}

/** Optimistic changes keyed by item id; they are never carried over to another id (S-22). */
internal data class Overlay(val entries: Map<String, OverlayEntry>) {
    /** The host's [truth] for [id] with this overlay's pending values on top. */
    fun display(id: String, truth: ItemState?): ItemState {
        val base = truth ?: ItemState()
        val entry = entries[id] ?: return base
        return base.copy(
            rating = entry.rating?.let { it.value } ?: base.rating,
            tags = entry.tags?.let { it.value } ?: base.tags,
            favorite = entry.favorite?.let { it.value } ?: base.favorite,
            colorLabel = if (entry.colorLabel != null) entry.colorLabel.value else base.colorLabel,
        )
    }

    /** Reconciles every pending id with [itemState]; the same instance when nothing changed (S-23). */
    fun reconcileAll(itemState: Map<String, ItemState>): Overlay =
        entries.keys.fold(this) { state, id -> reduce(state, OverlayAction.Reconcile(id, itemState[id])) }

    companion object {
        val Empty: Overlay = Overlay(emptyMap())
    }
}

/** What can happen to the overlay. */
internal sealed interface OverlayAction {
    /** The user changed something; [patch]'s pending fields are merged into [id]'s entry. */
    data class Set(val id: String, val patch: OverlayEntry) : OverlayAction

    /** The host's [truth] for [id] arrived; fields it now matches are dropped. */
    data class Reconcile(val id: String, val truth: ItemState?) : OverlayAction

    /** Drops [id]'s entry regardless of the truth. */
    data class Clear(val id: String) : OverlayAction
}

/**
 * The overlay reducer, a port of the web viewer's. Every no-op returns the same [state] instance,
 * so reconciling on each new truth cannot loop (S-23).
 */
internal fun reduce(state: Overlay, action: OverlayAction): Overlay = when (action) {
    is OverlayAction.Set -> {
        val merged = (state.entries[action.id] ?: OverlayEntry()).merge(action.patch)
        state.copy(entries = state.entries + (action.id to merged))
    }

    is OverlayAction.Reconcile -> {
        val entry = state.entries[action.id]
        if (entry == null) {
            state
        } else {
            val truth = action.truth
            val remaining = OverlayEntry(
                rating = entry.rating?.takeUnless { it.value == truth?.rating },
                tags = entry.tags?.takeUnless { sameTags(it.value, truth?.tags) },
                favorite = entry.favorite?.takeUnless { it.value == truth?.favorite },
                colorLabel = entry.colorLabel?.takeUnless { it.value == truth?.colorLabel },
            )
            when {
                remaining == entry -> state
                remaining.isEmpty -> state.copy(entries = state.entries - action.id)
                else -> state.copy(entries = state.entries + (action.id to remaining))
            }
        }
    }

    is OverlayAction.Clear -> if (action.id in state.entries) state.copy(entries = state.entries - action.id) else state
}

/** Tags compare by content; order does not matter. */
private fun sameTags(a: List<String>, b: List<String>?): Boolean = b != null && a.size == b.size && a.sorted() == b.sorted()
