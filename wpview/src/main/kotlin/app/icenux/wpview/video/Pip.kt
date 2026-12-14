package app.icenux.wpview.video

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.util.Rational
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.app.OnPictureInPictureModeChangedProvider
import androidx.core.app.OnUserLeaveHintProvider
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import app.icenux.wpview.R

// Ported from the Android gallery client's picture-in-picture support. The activity enters the
// window itself (`onPictureInPictureRequest`); the viewer only sets how the window looks.

/** Play / pause from the picture-in-picture window; stays inside the app. */
internal const val ACTION_TOGGLE_PLAYBACK = "app.icenux.wpview.TOGGLE_PLAYBACK"

/** Widest and narrowest window the system allows. */
private const val MAX_PIP_RATIO = 2.39f

private const val RATIO_PRECISION = 1000

/** Whether the device can show picture-in-picture at all. */
internal fun Context.supportsPictureInPicture(): Boolean =
    packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

/** Whether the activity is in picture-in-picture now; follows the changes both ways. */
@Composable
internal fun rememberInPictureInPicture(activity: Activity?): Boolean {
    val provider = activity as? OnPictureInPictureModeChangedProvider ?: return false
    var inPip by remember(activity) { mutableStateOf(activity.isInPictureInPictureMode) }
    DisposableEffect(provider) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        provider.addOnPictureInPictureModeChangedListener(listener)
        onDispose { provider.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return inPip
}

/** Window shape after the video and a play / pause button showing what it will do. */
private fun pictureInPictureParams(context: Context, aspectRatio: Float, playing: Boolean, label: String): PictureInPictureParams {
    val ratio = aspectRatio.takeIf { it > 0f }?.coerceIn(1f / MAX_PIP_RATIO, MAX_PIP_RATIO) ?: (16f / 9f)
    val toggle = PendingIntent.getBroadcast(
        context,
        0,
        Intent(ACTION_TOGGLE_PLAYBACK).setPackage(context.packageName),
        PendingIntent.FLAG_IMMUTABLE,
    )
    val icon = Icon.createWithResource(context, if (playing) R.drawable.wpview_pip_pause else R.drawable.wpview_pip_play)
    return PictureInPictureParams.Builder()
        .setAspectRatio(Rational((ratio * RATIO_PRECISION).toInt(), RATIO_PRECISION))
        .setActions(listOf(RemoteAction(icon, label, label, toggle)))
        .build()
}

/** Sets how the window looks; does nothing where the system does not allow it. */
private fun Activity.updatePictureInPicture(params: PictureInPictureParams) {
    if (!supportsPictureInPicture()) return
    try {
        setPictureInPictureParams(params)
    } catch (_: IllegalStateException) {
        // The activity does not declare picture-in-picture support.
    } catch (_: IllegalArgumentException) {
        // Ratio or actions the system refuses.
    }
}

/**
 * Picture-in-picture for the current video (F-89): the window's shape and its play / pause
 * button, and the request to enter it when the user leaves the app while the video plays
 * (`autoPictureInPicture`). Without [request] the host does not offer picture-in-picture and
 * nothing is set.
 *
 * @param request `onPictureInPictureRequest`; called with `true` on leaving the app.
 * @param label Text of the window's button: what it will do.
 */
@Composable
internal fun PictureInPictureLink(
    activity: Activity?,
    playing: Boolean,
    aspectRatio: Float,
    auto: Boolean,
    label: String,
    request: ((Boolean) -> Unit)?,
    onToggle: () -> Unit,
) {
    if (activity == null || request == null) return
    val toggle by rememberUpdatedState(onToggle)
    val ask by rememberUpdatedState(request)
    val leaving by rememberUpdatedState(auto && playing)
    DisposableEffect(activity) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = toggle()
        }
        ContextCompat.registerReceiver(activity, receiver, IntentFilter(ACTION_TOGGLE_PLAYBACK), ContextCompat.RECEIVER_NOT_EXPORTED)
        val leaveHint = Runnable { if (leaving) ask(true) }
        (activity as? OnUserLeaveHintProvider)?.addOnUserLeaveHintListener(leaveHint)
        onDispose {
            activity.unregisterReceiver(receiver)
            (activity as? OnUserLeaveHintProvider)?.removeOnUserLeaveHintListener(leaveHint)
            // Away from the video the window has no button that would control it.
            activity.updatePictureInPicture(PictureInPictureParams.Builder().setActions(emptyList()).build())
        }
    }
    LaunchedEffect(activity, playing, aspectRatio, label) {
        activity.updatePictureInPicture(pictureInPictureParams(activity, aspectRatio, playing, label))
    }
}
