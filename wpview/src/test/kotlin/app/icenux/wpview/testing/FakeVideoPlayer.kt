package app.icenux.wpview.testing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.view.TextureView
import androidx.media3.exoplayer.source.MediaSource
import app.icenux.wpview.video.PlaybackStatus
import app.icenux.wpview.video.VideoPlayer
import app.icenux.wpview.video.VideoPlayerFactory

/**
 * A player that only records what the viewer asks of it; Robolectric cannot decode video. Every
 * call lands in [calls] as `load:id`, `play`, `pause`, `seek:ms`, `speed:x`, `repeat:b`, `muted:b`, `release`.
 * A test plays the player's side by changing [status] and [positionMs].
 */
internal class FakeVideoPlayer : VideoPlayer {
    val calls = mutableListOf<String>()
    override val status = PlaybackStatus()
    override var positionMs: Long = 0L

    /** Length every loaded video reports. */
    var durationOnLoad = 60_000L

    override fun load(id: String, source: String) {
        calls += "load:$id"
        status.loadedId = id
        status.playing = false
        status.ended = false
        status.failed = false
        status.firstFrame = false
        status.durationMs = durationOnLoad
        positionMs = 0L
    }

    override fun play() {
        calls += "play"
        status.playing = true
    }

    override fun pause() {
        calls += "pause"
        status.playing = false
    }

    override fun seekTo(positionMs: Long) {
        calls += "seek:$positionMs"
        this.positionMs = positionMs
        status.ended = false
    }

    override fun setSpeed(speed: Float) {
        calls += "speed:$speed"
        status.speed = speed
    }

    override fun setRepeat(repeat: Boolean) {
        calls += "repeat:$repeat"
        status.repeat = repeat
    }

    override fun setMuted(muted: Boolean) {
        calls += "muted:$muted"
        status.muted = muted
    }

    override fun setSurface(view: TextureView?) = Unit

    override fun captureFrame(): Bitmap = Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }

    override fun release() {
        calls += "release"
    }
}

/** Hands out [FakeVideoPlayer]s and records the host's media source factory each was made with. */
internal class FakePlayers : VideoPlayerFactory {
    val created = mutableListOf<FakeVideoPlayer>()
    val sourceFactories = mutableListOf<MediaSource.Factory?>()

    /** The player made last. */
    val last: FakeVideoPlayer get() = created.last()

    override fun create(context: Context, mediaSourceFactory: MediaSource.Factory?): VideoPlayer {
        sourceFactories += mediaSourceFactory
        return FakeVideoPlayer().also { created += it }
    }
}
