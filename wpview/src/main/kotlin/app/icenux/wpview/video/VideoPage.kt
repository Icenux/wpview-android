package app.icenux.wpview.video

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.exoplayer.source.MediaSource
import app.icenux.wpview.contract.EditedImage
import app.icenux.wpview.contract.Settings
import app.icenux.wpview.contract.ViewerItem
import app.icenux.wpview.gestures.SwipeThresholds
import app.icenux.wpview.gestures.toScreen
import app.icenux.wpview.ui.VideoError
import app.icenux.wpview.io.safeFile
import app.icenux.wpview.view.displayFilename
import app.icenux.wpview.window.VideoWindow
import coil3.ImageLoader
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

// The video page is ported from the Android gallery client and split for the library: the
// stage draws the picture and takes the gestures, the viewer draws the controls (`ux.md`, Video).

/** Test tag of the area of the current video that takes taps and vertical drags. */
internal const val VIDEO_TAG = "wpview-video"

private const val POSITION_POLL_MS = 250L
private const val FRAME_JPEG_QUALITY = 92
private const val QUARTER_TURN = 90
private const val FULL_TURN = 360

/** Directory under the app's cache where saved frames are written for `onVideoFrame`. */
private const val FRAME_DIR = "wpview-frames"

/**
 * What one video keeps across a configuration change (Review Focus 3): position, whether it
 * played, speed, repeat, the turn of the picture and the orientation lock. A new video starts
 * from the defaults (S-54).
 */
internal class VideoMemory(
    var positionMs: Long = 0L,
    var playing: Boolean = false,
    var speed: Float = 1f,
    var repeat: Boolean = false,
    rotation: Int = 0,
    locked: Boolean = false,
    /** Restored after a configuration change rather than opened anew. */
    val restored: Boolean = false,
) {
    var rotation by mutableIntStateOf(rotation)
    var locked by mutableStateOf(locked)

    /** Reads the live values from the player just before they are saved. */
    var sample: (() -> Unit)? = null

    companion object {
        val Saver: Saver<VideoMemory, List<Any>> = Saver(
            save = { memory ->
                memory.sample?.invoke()
                listOf(memory.positionMs, memory.playing, memory.speed, memory.repeat, memory.rotation, memory.locked)
            },
            restore = { saved ->
                VideoMemory(
                    positionMs = saved[0] as Long,
                    playing = saved[1] as Boolean,
                    speed = saved[2] as Float,
                    repeat = saved[3] as Boolean,
                    rotation = saved[4] as Int,
                    locked = saved[5] as Boolean,
                    restored = true,
                )
            },
        )
    }
}

/** The one player of the viewer, created when the first video is shown and released with the viewer. */
internal class VideoPlayers(private val create: () -> VideoPlayer) {
    private var player: VideoPlayer? = null

    /** Sound off for every video while it is set (the slideshow plays videos muted). */
    var muted: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            player?.setMuted(value)
        }

    fun get(): VideoPlayer = player ?: create().also {
        player = it
        if (muted) it.setMuted(true)
    }

    fun release() {
        player?.release()
        player = null
    }
}

/** The viewer's player holder; [mediaSourceFactory] is the host's source of video data. */
@Composable
internal fun rememberVideoPlayers(mediaSourceFactory: MediaSource.Factory?): VideoPlayers {
    val context = LocalContext.current
    val factory = LocalVideoPlayerFactory.current
    val players = remember(context, factory, mediaSourceFactory) {
        VideoPlayers { factory.create(context, mediaSourceFactory) }
    }
    DisposableEffect(players) { onDispose { players.release() } }
    return players
}

/** Media volume of the device (F-88), 0..1. */
internal class MediaVolume(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)

    fun get(): Float {
        val manager = audio ?: return 0f
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return if (max > 0) manager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max else 0f
    }

    fun set(level: Float) {
        val manager = audio ?: return
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        manager.setStreamVolume(AudioManager.STREAM_MUSIC, (level * max).roundToInt().coerceIn(0, max), 0)
    }
}

/**
 * The current video: its player, what it remembers and what it changed on the window. Exists only
 * while the video is the current item; the controls and the page both talk to it.
 */
@Stable
internal class VideoController(
    val item: ViewerItem,
    val player: VideoPlayer,
    val memory: VideoMemory,
    private val window: VideoWindow,
    private val volume: MediaVolume,
) {
    val status: PlaybackStatus get() = player.status

    /** Position shown by the seek bar, polled from the player. */
    var positionMs by mutableLongStateOf(memory.positionMs)
        private set

    /** What a vertical drag changes right now and to what level; `null` = no drag. */
    var adjusting by mutableStateOf<Pair<Adjustment, Float>?>(null)
        private set

    /** The video cannot be played (`video.error`). */
    val failed: Boolean get() = status.loadedId == item.id && status.failed

    val locked: Boolean get() = memory.locked

    /** Shape of the picture-in-picture window: what is seen, so a picture turned a quarter is upright. */
    val windowAspectRatio: Float
        get() {
            val ratio = status.aspectRatio.takeIf { it > 0f } ?: item.aspectRatio()
            return if (memory.rotation % (2 * QUARTER_TURN) != 0) 1f / ratio else ratio
        }

    /** The player drew a frame of this video; until then its poster stays. */
    val showsPicture: Boolean get() = status.loadedId == item.id && status.firstFrame

    /** Loads the video; a restored one continues where it was, a new one starts from the defaults (S-54). */
    fun start(autoplay: Boolean) {
        if (status.loadedId != item.id) player.load(item.id, item.fullSrc)
        if (memory.restored) {
            if (memory.positionMs > 0) player.seekTo(memory.positionMs)
            player.setSpeed(memory.speed)
            player.setRepeat(memory.repeat)
            if (memory.locked) window.setLocked(true)
            if (memory.playing) player.play()
        } else {
            player.setSpeed(1f)
            player.setRepeat(false)
            if (autoplay) player.play()
        }
        memory.sample = ::sync
    }

    /** The video is left (another item, the viewer closes): it stops and the window gets its state back (R-14). */
    fun stop() {
        memory.sample = null
        player.pause()
        window.restore()
    }

    fun sync() {
        memory.positionMs = player.positionMs
        memory.playing = status.playing
        memory.speed = status.speed
        memory.repeat = status.repeat
        positionMs = memory.positionMs
    }

    /** Play or pause; after the end, play starts over (`ux.md`, Video). */
    fun togglePlay() {
        if (status.playing) {
            player.pause()
        } else {
            if (status.ended) player.seekTo(0)
            player.play()
        }
    }

    /** The slideshow plays the video once to its end (`ux.md`, Slideshow): from the start after an end, without repeat. */
    fun playToEnd() {
        if (status.repeat) player.setRepeat(false)
        if (status.ended) player.seekTo(0)
        if (!status.playing) player.play()
    }

    /** One step back or forward (F-81). */
    fun step(forward: Boolean, stepSeconds: Int) {
        seekTo(seekTarget(player.positionMs, status.durationMs, forward, stepSeconds))
    }

    fun seekTo(target: Long) {
        player.seekTo(target)
        positionMs = target
    }

    fun setSpeed(speed: Float) = player.setSpeed(speed)

    fun toggleRepeat() = player.setRepeat(!status.repeat)

    /** Turns the picture a quarter clockwise; only the view, not the file (F-85). */
    fun rotate() {
        memory.rotation = (memory.rotation + QUARTER_TURN) % FULL_TURN
    }

    fun toggleLock() {
        memory.locked = !memory.locked
        window.setLocked(memory.locked)
    }

    /** Listener of vertical drags with the gestures [settings] allow (F-87, F-88). */
    fun adjustListener(settings: Settings): AdjustListener = object : AdjustListener {
        override fun adjustmentFor(leftHalf: Boolean): Adjustment? = if (leftHalf) {
            Adjustment.Brightness.takeIf { settings.brightnessGesture }
        } else {
            Adjustment.Volume.takeIf { settings.volumeGesture }
        }

        override fun onStart(adjustment: Adjustment): Float = when (adjustment) {
            Adjustment.Brightness -> window.brightness()
            Adjustment.Volume -> volume.get()
        }

        override fun onLevel(adjustment: Adjustment, level: Float) {
            when (adjustment) {
                Adjustment.Brightness -> window.setBrightness(level)
                Adjustment.Volume -> volume.set(level)
            }
            adjusting = adjustment to level
        }

        override fun onEnd() {
            adjusting = null
        }
    }

    /**
     * Saves the frame shown now as JPEG (quality 92) under the app's cache; `null` when there is
     * no picture yet.
     */
    suspend fun saveFrame(context: Context): Pair<EditedImage, Long>? {
        val position = player.positionMs
        val frame = player.captureFrame() ?: return null
        val name = frameName(displayFilename(item), position)
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, FRAME_DIR).apply { mkdirs() }
            // The name comes from the host's data; never write outside the frame directory.
            val out = safeFile(dir, name)
            out?.outputStream()?.use { frame.compress(Bitmap.CompressFormat.JPEG, FRAME_JPEG_QUALITY, it) }
            frame.recycle()
            out
        } ?: return null
        return EditedImage(file, "image/jpeg") to position
    }
}

/**
 * The controller of the current video [item]: loads it into the viewer's player, plays it when
 * [autoplay] says so (F-90) and stops it when the item is left. In the background the video
 * pauses; a configuration change neither pauses it nor loses its place.
 */
@Composable
internal fun rememberVideoController(
    item: ViewerItem,
    players: VideoPlayers,
    activity: Activity?,
    autoplay: Boolean,
): VideoController {
    val context = LocalContext.current
    val memory = rememberSaveable(item.id, saver = VideoMemory.Saver) { VideoMemory() }
    val controller = remember(item.id, players) {
        VideoController(item, players.get(), memory, VideoWindow(activity), MediaVolume(context))
    }
    DisposableEffect(controller) {
        controller.start(autoplay)
        onDispose {
            // The viewer is recreated after a configuration change: the place is saved, the old
            // player goes away with it, so there is nothing to stop.
            if (activity?.isChangingConfigurations == true) controller.memory.sample?.invoke()
            controller.stop()
        }
    }
    LaunchedEffect(controller) {
        while (isActive) {
            controller.sync()
            delay(POSITION_POLL_MS)
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, controller) {
        val observer = LifecycleEventObserver { _, event ->
            // In picture-in-picture the activity is only paused, so the video plays on.
            if (event == Lifecycle.Event.ON_STOP && activity?.isChangingConfigurations != true) controller.player.pause()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return controller
}

/** Holds the layout coordinates of the page for converting a long press to screen px. */
private class PageCoordinates {
    var value: LayoutCoordinates? = null
}

/**
 * A video on the stage. The current one ([controller] given) shows the player's picture once a
 * frame is there, takes double taps (seek) and vertical drags (brightness, volume); any video
 * shows its poster until then. A video that cannot be played shows `video.error`; chrome,
 * swiping and closing keep working.
 */
@Composable
internal fun VideoPage(
    item: ViewerItem,
    imageLoader: ImageLoader,
    controller: VideoController?,
    settings: Settings,
    onTap: () -> Unit,
    onLongPress: ((Offset) -> Unit)?,
) {
    val coordinates = remember { PageCoordinates() }
    val density = LocalDensity.current
    val thresholds = remember(density) { SwipeThresholds.of(density) }
    val doubleTap: ((Boolean) -> Unit)? = if (controller != null && settings.doubleTapSeek) {
        { forward -> controller.step(forward, settings.seekStepSeconds) }
    } else {
        null
    }
    val adjust = remember(controller, settings.brightnessGesture, settings.volumeGesture) {
        controller?.adjustListener(settings)
    }
    Box(
        Modifier
            .fillMaxSize()
            .then(if (controller != null) Modifier.testTag(VIDEO_TAG) else Modifier)
            .onGloballyPositioned { coordinates.value = it }
            .videoTaps(
                key = controller ?: item.id,
                onTap = onTap,
                onDoubleTap = doubleTap,
                onLongPress = onLongPress?.let { report -> { at -> report(coordinates.value.toScreen(at)) } },
            )
            .then(if (adjust != null) Modifier.verticalAdjust(thresholds, adjust) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val failed = controller?.failed == true
        if (controller != null && !failed) {
            val ratio = controller.status.aspectRatio.takeIf { it > 0f } ?: item.aspectRatio()
            VideoSurface(controller.player, ratio, controller.memory.rotation)
        }
        if (controller == null || (!controller.showsPicture && !failed)) {
            AsyncImage(
                model = item.thumbSrc,
                contentDescription = displayFilename(item),
                imageLoader = imageLoader,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (failed) VideoError()
    }
}

private const val DEFAULT_ASPECT_RATIO = 16f / 9f

/** Aspect ratio from the item's size; a common wide one when it is not known. */
internal fun ViewerItem.aspectRatio(): Float {
    val w = width
    val h = height
    return if (w != null && h != null && w > 0 && h > 0) w.toFloat() / h else DEFAULT_ASPECT_RATIO
}

/**
 * The picture fitted into the page with its aspect ratio, turned by [rotation]. A `TextureView`,
 * so a frame can be taken from it and it can be turned.
 */
@Composable
private fun VideoSurface(player: VideoPlayer, aspectRatio: Float, rotation: Int) {
    var view by remember { mutableStateOf<TextureView?>(null) }
    DisposableEffect(player, view) {
        val texture = view
        if (texture != null) player.setSurface(texture)
        onDispose { if (texture != null) player.setSurface(null) }
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val rotated = rotation % (2 * QUARTER_TURN) != 0
        val (width, height) = fittedVideoSize(maxWidth.value, maxHeight.value, aspectRatio, rotated)
        AndroidView(
            factory = { TextureView(it).also { created -> view = created } },
            // A turned area may exceed the page with its original size; after turning it fits.
            modifier = Modifier.requiredSize(width.dp, height.dp).graphicsLayer { rotationZ = rotation.toFloat() },
        )
    }
}
