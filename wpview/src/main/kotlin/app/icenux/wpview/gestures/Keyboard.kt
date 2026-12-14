package app.icenux.wpview.gestures

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type

/** A viewer shortcut (F-40, `ux.md`). */
internal sealed interface ViewerKey {
    data object Next : ViewerKey

    data object Previous : ViewerKey

    data object Close : ViewerKey

    data object Favorite : ViewerKey

    data object Info : ViewerKey

    data class Rate(val value: Int) : ViewerKey
}

private val RatingKeys = mapOf(Key.One to 1, Key.Two to 2, Key.Three to 3, Key.Four to 4, Key.Five to 5)

/**
 * The shortcut of a key press (port of the web `useKeyboard.ts`); `null` = not a viewer key.
 * Presses with Ctrl, Alt or Meta are left to the app and the system.
 */
internal fun viewerKey(key: Key, ctrl: Boolean = false, alt: Boolean = false, meta: Boolean = false): ViewerKey? {
    if (ctrl || alt || meta) return null
    return when (key) {
        Key.DirectionRight -> ViewerKey.Next
        Key.DirectionLeft -> ViewerKey.Previous
        Key.Escape -> ViewerKey.Close
        Key.F -> ViewerKey.Favorite
        Key.I -> ViewerKey.Info
        else -> RatingKeys[key]?.let(ViewerKey::Rate)
    }
}

/** Focus of the viewer for the keyboard; a tap on the stage takes it back from elsewhere. */
internal class ViewerFocus(val requester: FocusRequester = FocusRequester()) {
    fun take() {
        try {
            requester.requestFocus()
        } catch (_: IllegalStateException) {
            // Not attached yet (or any more): nothing to focus.
        }
    }
}

@Composable
internal fun rememberViewerFocus(): ViewerFocus = remember { ViewerFocus() }

/**
 * Keyboard shortcuts of the viewer, regardless of the chrome. The viewer's root takes the focus
 * when it opens; keys pressed while something else has it, a text field above all, never get
 * here, so typing is never taken for a shortcut (S-04). [enabled] `false` turns the shortcuts
 * off (the editor has its own).
 */
@Composable
internal fun Modifier.viewerKeys(focus: ViewerFocus, enabled: Boolean = true, onKey: (ViewerKey) -> Unit): Modifier {
    val handle by rememberUpdatedState(onKey)
    val on by rememberUpdatedState(enabled)
    LaunchedEffect(focus) { focus.take() }
    return this
        .focusRequester(focus.requester)
        .onKeyEvent { event -> on && event.isViewerKeyDown()?.also(handle) != null }
        .focusable()
}

private fun KeyEvent.isViewerKeyDown(): ViewerKey? =
    if (type != KeyEventType.KeyDown) null else viewerKey(key, isCtrlPressed, isAltPressed, isMetaPressed)
