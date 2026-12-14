package app.icenux.wpview.window

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.provider.Settings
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
        visible = barsVisible(ViewCompat.getRootWindowInsets(view)),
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

/**
 * Whether the system bars are shown, judged by the status bar. `isVisible(systemBars())` is true
 * only when every bar type is visible, and some never are on a given device (the caption bar,
 * the navigation bar with gesture navigation on some tablets); the viewer would then think the
 * bars were hidden before it opened and leave them hidden on close.
 */
internal fun barsVisible(insets: WindowInsetsCompat?): Boolean =
    insets?.isVisible(WindowInsetsCompat.Type.statusBars()) ?: true

internal tailrec fun Context.findActivity(): Activity? = when (this) {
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

/** Darkest window brightness the gesture allows; full darkness would leave the user without a picture. */
internal const val MIN_BRIGHTNESS = 0.02f

/** Brightness assumed when neither the window nor the system tells it. */
private const val DEFAULT_BRIGHTNESS = 0.5f

/**
 * Window brightness (F-87) and orientation lock (F-86) of one video (R-14). Nothing is touched
 * until the user changes it; [restore] gives the window back exactly what it had before, when the
 * video is left or the viewer closes.
 */
internal class VideoWindow(private val activity: Activity?) {
    private var brightnessBefore: Float? = null
    private var orientationBefore: Int? = null

    /** The orientation is locked by this video. */
    val locked: Boolean get() = orientationBefore != null

    /** Current brightness 0..1: the window's own, or the system's when the window has none. */
    fun brightness(): Float {
        val host = activity ?: return DEFAULT_BRIGHTNESS
        val own = host.window?.attributes?.screenBrightness ?: return DEFAULT_BRIGHTNESS
        if (own >= 0f) return own
        val system = runCatching {
            Settings.System.getInt(host.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrNull()
        return system?.let { it / MAX_SYSTEM_BRIGHTNESS } ?: DEFAULT_BRIGHTNESS
    }

    /** Sets the brightness of this window only, never below [MIN_BRIGHTNESS]. */
    fun setBrightness(level: Float) {
        val window = activity?.window ?: return
        if (brightnessBefore == null) brightnessBefore = window.attributes.screenBrightness
        window.attributes = window.attributes.apply { screenBrightness = level.coerceIn(MIN_BRIGHTNESS, 1f) }
    }

    /** Locks the screen in its current orientation, or gives the orientation back. */
    fun setLocked(lock: Boolean) {
        val target = activity ?: return
        if (lock) {
            if (orientationBefore == null) orientationBefore = target.requestedOrientation
            target.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        } else {
            orientationBefore?.let { target.requestedOrientation = it }
            orientationBefore = null
        }
    }

    /** Brightness and orientation as they were before this video changed them. */
    fun restore() {
        val window = activity?.window
        brightnessBefore?.let { before ->
            if (window != null) window.attributes = window.attributes.apply { screenBrightness = before }
        }
        brightnessBefore = null
        setLocked(false)
    }
}

private const val MAX_SYSTEM_BRIGHTNESS = 255f

/** The activity window of the composition, for [VideoWindow]. */
@Composable
internal fun rememberHostActivity(): Activity? {
    val view = LocalView.current
    return remember(view) { view.context.findActivity() }
}
