package tech.nordicproject.loom.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.data.AudioFxState
import java.io.File
import kotlin.math.pow

class LoomAudioController(
    private val context: Context,
    private val dsp: LoomDspAudioProcessor,
) {
    private var exoPlayer: ExoPlayer? = null
    private var controllerBound = false
    private var pendingPlayFile: Triple<File, ApiTrack, Long>? = null
    private var pendingFx: AudioFxState = AudioFxState()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs

    var onTrackEnded: (() -> Unit)? = null
    var onExternalNext: (() -> Unit)? = null
    var onExternalPrev: (() -> Unit)? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val p = exoPlayer ?: return
            if (playbackState == Player.STATE_READY) {
                val dur = p.duration
                if (dur > 0) _durationMs.value = dur
            } else if (playbackState == Player.STATE_ENDED) {
                _isPlaying.value = false
                onTrackEnded?.invoke()
            }
        }
    }

    fun ensureServiceStarted() {
        if (controllerBound) return
        controllerBound = true
        val token = SessionToken(context, ComponentName(context, LoomPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            { runCatching { future.get() } },
            MoreExecutors.directExecutor(),
        )
    }

    internal fun attachPlayer(player: ExoPlayer) {
        exoPlayer = player
        player.addListener(playerListener)
        applyFx(pendingFx)
        pendingPlayFile?.let { (file, track, startPos) ->
            pendingPlayFile = null
            playFile(file, track, startPos)
        }
    }

    internal fun detachPlayer() {
        exoPlayer?.removeListener(playerListener)
        exoPlayer = null
    }

    fun playFile(file: File, track: ApiTrack, startPositionMs: Long = 0L) {
        ensureServiceStarted()
        val p = exoPlayer
        if (p == null) {
            pendingPlayFile = Triple(file, track, startPositionMs)
            return
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artistLine())
            .setAlbumTitle(track.album)
            .setArtworkUri(track.coverUrl?.let(Uri::parse))
            .build()
        val item = MediaItem.Builder()
            .setUri(Uri.fromFile(file))
            .setMediaMetadata(metadata)
            .build()
        p.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
        p.prepare()
        applyFx(pendingFx)
        p.play()
        _isPlaying.value = true
    }

    fun play() {
        exoPlayer?.play()
        _isPlaying.value = true
    }

    fun setVolume(volume: Float) {
        exoPlayer?.volume = volume.coerceIn(0f, 1f)
    }

    fun togglePlayPause(): Boolean {
        val p = exoPlayer ?: return false
        return if (p.isPlaying) {
            p.pause()
            _isPlaying.value = false
            false
        } else {
            p.play()
            _isPlaying.value = true
            true
        }
    }

    fun pause() {
        exoPlayer?.pause()
        _isPlaying.value = false
    }

    fun stop() {
        pendingPlayFile = null
        exoPlayer?.let { p ->
            p.playWhenReady = false
            p.stop()
            p.clearMediaItems()
        }
        _isPlaying.value = false
    }

    fun seekTo(ms: Long) {
        exoPlayer?.seekTo(ms.coerceAtLeast(0L))
    }

    fun currentPositionMs(): Long = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun hasLoadedMedia(): Boolean = (exoPlayer?.mediaItemCount ?: 0) > 0

    fun applyFx(fx: AudioFxState) {
        pendingFx = fx
        val speed = fx.speed.coerceIn(0.5f, 2.0f)
        val pitch = if (fx.linkSpeedPitch) {
            speed
        } else {
            2.0.pow(fx.pitchSemitones.coerceIn(-12f, 12f) / 12.0).toFloat()
        }
        exoPlayer?.playbackParameters = PlaybackParameters(speed, pitch)
        dsp.setReverb(fx.reverbEnabled)
        dsp.setEq(fx.eqEnabled, fx.eqBandsDb)
    }
}
