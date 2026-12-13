package app.icenux.wpview.window

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** What the viewer changes on the system bars, read before it changes anything. */
internal data class SystemBarsState(
    val visible: Boolean,
    val lightStatusBar: Boolean,
    val lightNavigationBar: Boolean,
    val transientBehavior: Boolean,
)

/** The system bars of the host activity's window (R-14). */
internal interface SystemBars {
    fun read(): SystemBarsState

    /** Light icons on the black viewer; hidden bars come back with a swipe from the edge. */
    fun enter()

    fun setHidden(hidden: Boolean)

    fun restore(before: SystemBarsState)
}

/** Replaces the activity window in tests. */
internal val LocalSystemBars = staticCompositionLocalOf<SystemBars?> { null }

private class WindowSystemBars(private val window: Window, private val view: View) : SystemBars {
    private val controller = WindowCompat.getInsetsController(window, view)
    private val barTypes = WindowInsetsCompat.Type.systemBars()

    override fun read() = SystemBarsState(
        visible = ViewCompat.getRootWindowInsets(view)?.isVisible(barTypes) ?: true,
        lightStatusBar = controller.isAppearanceLightStatusBars,
        lightNavigationBar = controller.isAppearanceLightNavigationBars,
        transientBehavior = controller.systemBarsBehavior ==
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
    )

    override fun enter() {
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun setHidden(hidden: Boolean) {
        if (hidden) controller.hide(barTypes) else controller.show(barTypes)
    }

    override fun restore(before: SystemBarsState) {
        setHidden(!before.visible)
        controller.isAppearanceLightStatusBars = before.lightStatusBar
        controller.isAppearanceLightNavigationBars = before.lightNavigationBar
        controller.systemBarsBehavior = if (before.transientBehavior) {
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Immersive mode (F-05, R-14): the system bars hide together with the viewer's chrome. When the
 * viewer leaves the composition (close button, gesture, back, host decision) the window gets
 * back exactly what it had before, including bars that were already hidden.
 */
@Composable
internal fun ImmersiveMode(hideSystemBars: Boolean) {
    val override = LocalSystemBars.current
    val view = LocalView.current
    val bars = override ?: remember(view) {
        view.context.findActivity()?.window?.let { WindowSystemBars(it, view) }
    } ?: return
    DisposableEffect(bars) {
        val before = bars.read()
        bars.enter()
        onDispose { bars.restore(before) }
    }
    LaunchedEffect(bars, hideSystemBars) { bars.setHidden(hideSystemBars) }
}
