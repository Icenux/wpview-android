package app.icenux.wpview.video

import android.content.Context
import android.graphics.Bitmap
import android.view.TextureView
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource

/** What the controls show about the player; updated by the player, read by Compose. */
@Stable
internal class PlaybackStatus {
    /** Id of the item whose video is loaded. */
    var loadedId by mutableStateOf<String?>(null)
    var playing by mutableStateOf(false)
    var ended by mutableStateOf(false)
    var failed by mutableStateOf(false)

    /** A frame of the video was drawn; until then the poster stays visible. */
    var firstFrame by mutableStateOf(false)

    /** Length in ms; `0` while unknown. */
    var durationMs by mutableLongStateOf(0L)

    /** Width over height of the picture; `0` while unknown. */
    var aspectRatio by mutableFloatStateOf(0f)
    var speed by mutableFloatStateOf(1f)
    var repeat by mutableStateOf(false)

    /** Sound off (the slideshow plays videos muted). */
    var muted by mutableStateOf(false)
}

/**
 * The video player behind the viewer. One player serves the whole viewer; the current video is
 * loaded into it. Media3 in the app, a fake in tests (Robolectric cannot decode video).
 */
internal interface VideoPlayer {
    val status: PlaybackStatus

    /** Current position in ms. */
    val positionMs: Long

    /** Loads the video of item [id] from [source]; paused, at the start. */
    fun load(id: String, source: String)

    fun play()

    fun pause()

    fun seekTo(positionMs: Long)

    fun setSpeed(speed: Float)

    fun setRepeat(repeat: Boolean)

    /** Sound off or on; stays for the videos loaded later. */
    fun setMuted(muted: Boolean)

    /** Where the picture is drawn; `null` detaches [view]. */
    fun setSurface(view: TextureView?)

    /** The picture shown right now in the video's size; `null` when there is none yet. */
    fun captureFrame(): Bitmap?

    fun release()
}

/** Creates the player; [mediaSourceFactory] is the host's source of video data, `null` = Media3's default. */
internal fun interface VideoPlayerFactory {
    fun create(context: Context, mediaSourceFactory: MediaSource.Factory?): VideoPlayer
}

/** Media3 ExoPlayer, with the host's [MediaSource.Factory] when it gives one. */
internal val Media3PlayerFactory = VideoPlayerFactory { context, factory -> Media3VideoPlayer(context, factory) }

/** Replaces the player in tests. */
internal val LocalVideoPlayerFactory = staticCompositionLocalOf { Media3PlayerFactory }

internal class Media3VideoPlayer(context: Context, mediaSourceFactory: MediaSource.Factory?) : VideoPlayer {
    private val player: ExoPlayer = ExoPlayer.Builder(context)
        .apply { if (mediaSourceFactory != null) setMediaSourceFactory(mediaSourceFactory) }
        .build()
    private var surface: TextureView? = null

    override val status = PlaybackStatus()

    override val positionMs: Long get() = player.currentPosition.coerceAtLeast(0)

    init {
        player.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    status.playing = isPlaying
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    status.ended = playbackState == Player.STATE_ENDED
                    if (playbackState == Player.STATE_READY && player.duration > 0) status.durationMs = player.duration
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    status.aspectRatio = videoSize.aspectRatio()
                }

                override fun onRenderedFirstFrame() {
                    status.firstFrame = true
                }

                override fun onPlayerError(error: PlaybackException) {
                    status.failed = true
                }
            },
        )
    }

    override fun load(id: String, source: String) {
        player.setMediaItem(MediaItem.Builder().setUri(source).setMediaId(id).build())
        player.playWhenReady = false
        player.prepare()
        status.loadedId = id
        status.playing = false
        status.ended = false
        status.failed = false
        status.firstFrame = false
        status.durationMs = 0L
        status.aspectRatio = 0f
    }

    override fun play() = player.play()

    override fun pause() = player.pause()

    override fun seekTo(positionMs: Long) = player.seekTo(positionMs)

    override fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        status.speed = speed
    }

    override fun setRepeat(repeat: Boolean) {
        player.repeatMode = if (repeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        status.repeat = repeat
    }

    override fun setMuted(muted: Boolean) {
        player.volume = if (muted) 0f else 1f
        status.muted = muted
    }

    override fun setSurface(view: TextureView?) {
        val old = surface
        if (view == null) {
            if (old != null) player.clearVideoTextureView(old)
        } else {
            player.setVideoTextureView(view)
        }
        surface = view
    }

    override fun captureFrame(): Bitmap? {
        val view = surface?.takeIf { it.isAvailable } ?: return null
        val size = player.videoSize
        return if (size.width > 0 && size.height > 0) view.getBitmap(size.width, size.height) else view.bitmap
    }

    override fun release() = player.release()
}

private fun VideoSize.aspectRatio(): Float = if (width > 0 && height > 0) width * pixelWidthHeightRatio / height else 0f
