package tech.nordicproject.loom.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.data.AudioFxState
import tech.nordicproject.loom.data.PreparedMix
import tech.nordicproject.loom.data.TrackLoader
import kotlin.math.pow

@OptIn(UnstableApi::class)
class LoomAudioController(
    private val context: Context,
    private val dsp: LoomDspAudioProcessor,
    private val loader: TrackLoader,
) {
    private var exoPlayer: ExoPlayer? = null
    private var controller: ListenableFuture<MediaController>? = null
    private var pendingPlay: Pair<ApiTrack, Long>? = null
    private var pendingFx: AudioFxState = AudioFxState()

    /** The transition waiting at the end of the current song, or being heard. */
    private class Mix(val from: String, val track: ApiTrack, val prepared: PreparedMix) {
        var turn: PlayerMessage? = null
        /** The next song leads: for the listener it is the current one. */
        var turned = false
    }

    private var passages: PassageSink? = null
    private var mix: Mix? = null
    /** What was asked about the next song while the player was still finishing the previous one. */
    private var later: (() -> Unit)? = null
    /** A transition was given up because its beginning had gone by. */
    private var missed = false

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs

    var onTrackEnded: (() -> Unit)? = null
    /** The player moved on by itself to the song given to [setNext]. */
    var onAdvanced: ((trackId: String) -> Unit)? = null
    /** The next song had to be dropped: it should be given again. */
    var onNextLost: (() -> Unit)? = null
    var onPlaybackError: ((trackId: String) -> Unit)? = null
    var onExternalNext: (() -> Unit)? = null
    var onExternalPrev: (() -> Unit)? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || mediaItem == null) return
            exoPlayer?.let { p ->
                if (p.currentMediaItemIndex > 0) p.removeMediaItems(0, p.currentMediaItemIndex)
            }
            val turned = mix?.turned == true
            dropMix()
            currentDurationMs().let { if (it > 0) _durationMs.value = it }
            if (!turned) onAdvanced?.invoke(mediaItem.mediaId)
            later?.let {
                later = null
                it()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                val dur = currentDurationMs()
                if (dur > 0) _durationMs.value = dur
            } else if (playbackState == Player.STATE_ENDED) {
                _isPlaying.value = false
                onTrackEnded?.invoke()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _isPlaying.value = false
            (mix?.takeIf { it.turned }?.track?.id ?: exoPlayer?.currentMediaItem?.mediaId)?.let { onPlaybackError?.invoke(it) }
        }
    }

    private fun ensureServiceStarted() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, LoomPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controller = future
        future.addListener(
            { runCatching { future.get() }.onFailure { controller = null } },
            MoreExecutors.directExecutor(),
        )
    }

    internal fun attachPlayer(player: ExoPlayer, sink: PassageSink) {
        exoPlayer = player
        passages = sink
        player.addListener(playerListener)
        applyFx(pendingFx)
        pendingPlay?.let { (track, startPos) ->
            pendingPlay = null
            playTrack(track, startPos)
        }
    }

    /** The service is gone: the next song has to start it again. */
    internal fun detachPlayer() {
        dropMix()
        later = null
        exoPlayer?.removeListener(playerListener)
        exoPlayer = null
        passages = null
        controller?.let(MediaController::releaseFuture)
        controller = null
        _isPlaying.value = false
    }

    private fun mediaItem(track: ApiTrack, fromMs: Long = 0L): MediaItem {
        loader.remember(track)
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(TrackDataSource.uri(track.id))
            .setClippingConfiguration(
                // Every packet of a song can be a start: no need for the player to stop and look for one.
                MediaItem.ClippingConfiguration.Builder().setStartPositionMs(fromMs).setStartsAtKeyFrame(true).build()
            )
            .setMediaMetadata(metadata(track))
            .build()
    }

    private fun metadata(track: ApiTrack) = MediaMetadata.Builder()
        .setTitle(track.title)
        .setArtist(track.artistLine())
        .setAlbumTitle(track.album)
        .setArtworkUri(track.coverUrl?.let(Uri::parse))
        .build()

    /** Replaces the current song at once. The player buffers until the audio is there. */
    fun playTrack(track: ApiTrack, startPositionMs: Long = 0L) {
        ensureServiceStarted()
        val p = exoPlayer
        if (p == null) {
            pendingPlay = track to startPositionMs
            return
        }
        dropMix()
        later = null
        p.setMediaItem(mediaItem(track), startPositionMs.coerceAtLeast(0L))
        p.prepare()
        applyFx(pendingFx)
        p.play()
    }

    /** Song the player goes on with, without a gap. Its audio should already be on the phone. */
    fun setNext(track: ApiTrack?) = nextIs { p ->
        val from = p.currentMediaItemIndex + 1
        val same = track != null && mix == null && p.mediaItemCount > from && p.getMediaItemAt(from).mediaId == track.id
        if (!same) replaceNext(p, track?.let(::mediaItem))
    }

    /** The player goes on with [track] through [prepared], made for the end of the song [fromId]. */
    fun setMix(fromId: String, track: ApiTrack, prepared: PreparedMix) = nextIs { p ->
        val passage = prepared.passage
        val outMs = passage.out * 1000 / passage.rate
        val item = p.currentMediaItem
        if (item?.mediaId != fromId) return@nextIs
        if (currentPositionMs() > outMs - LATEST_MS) {
            // Too late: it simply follows.
            if (p.mediaItemCount == p.currentMediaItemIndex + 1) replaceNext(p, mediaItem(track))
            missed = true
            return@nextIs
        }
        replaceNext(p, mediaItem(track, prepared.startMs))
        val m = Mix(fromId, track, prepared)
        mix = m
        passages?.armed = ArmedPassage(fromId, track.id, passage)
        val leadMs = (passage.out + passage.lead) * 1000 / passage.rate
        m.turn = p.createMessage { _, _ -> turn(m) }
            .setLooper(Looper.getMainLooper())
            .setPosition(p.currentMediaItemIndex, leadMs - item.clippingConfiguration.startPositionMs)
            .send()
    }

    /** Runs [change] now, or once the player is done with the song that is being mixed out. */
    private fun nextIs(change: (ExoPlayer) -> Unit) {
        val p = exoPlayer ?: return
        if (p.mediaItemCount == 0) return
        val m = mix
        when {
            m == null -> change(p)
            m.turned -> later = { exoPlayer?.let(change) }
            // Both songs are being heard: what comes next was decided already.
            currentPositionMs() * m.prepared.passage.rate / 1000 < m.prepared.passage.out - m.prepared.passage.rate -> change(p)
        }
    }

    private fun replaceNext(p: ExoPlayer, item: MediaItem?) {
        dropMix()
        val from = p.currentMediaItemIndex + 1
        if (p.mediaItemCount > from) p.removeMediaItems(from, p.mediaItemCount)
        if (item != null && p.playbackState != Player.STATE_ENDED) p.addMediaItem(item)
    }

    private fun dropMix() {
        missed = false
        passages?.armed = null
        mix?.turn?.cancel()
        mix = null
    }

    /** Halfway through the passage, the screen and the notification turn to the next song. */
    private fun turn(m: Mix) {
        val p = exoPlayer ?: return
        val item = p.currentMediaItem
        if (mix !== m || m.turned || item?.mediaId != m.from) return
        m.turned = true
        p.replaceMediaItem(p.currentMediaItemIndex, item.buildUpon().setMediaMetadata(metadata(m.track)).build())
        currentDurationMs().let { if (it > 0) _durationMs.value = it }
        onAdvanced?.invoke(m.track.id)
    }

    fun play() {
        val p = exoPlayer ?: return
        if (p.playbackState == Player.STATE_IDLE) p.prepare()
        p.play()
    }

    fun setVolume(volume: Float) {
        exoPlayer?.volume = volume.coerceIn(0f, 1f)
    }

    fun togglePlayPause(): Boolean {
        val p = exoPlayer ?: return false
        val active = p.playWhenReady &&
            (p.playbackState == Player.STATE_READY || p.playbackState == Player.STATE_BUFFERING)
        if (active) p.pause() else play()
        return !active
    }

    fun pause() {
        pendingPlay = null
        exoPlayer?.pause()
        _isPlaying.value = false
    }

    fun stop() {
        pendingPlay = null
        dropMix()
        later = null
        exoPlayer?.let { p ->
            p.playWhenReady = false
            p.stop()
            p.clearMediaItems()
        }
        _isPlaying.value = false
    }

    fun seekTo(ms: Long) {
        val p = exoPlayer ?: return
        val to = ms.coerceAtLeast(0L)
        val m = mix
        if (m != null && m.turned) {
            restart(p, mediaItem(m.track), to)
            return
        }
        val item = p.currentMediaItem ?: return
        val clip = item.clippingConfiguration.startPositionMs
        if (to < clip) {
            restart(p, item.buildUpon().setClippingConfiguration(MediaItem.ClippingConfiguration.UNSET).build(), to)
            return
        }
        if (m != null && to > m.prepared.passage.let { it.out * 1000 / it.rate } - 500) {
            // Past the beginning of the transition: the next song simply follows.
            replaceNext(p, mediaItem(m.track))
            missed = true
            p.seekTo(to - clip)
            return
        }
        p.seekTo(to - clip)
        if (missed) {
            missed = false
            onNextLost?.invoke()
        }
    }

    /** The current song, whole again: a transition had it start somewhere in the middle. */
    private fun restart(p: ExoPlayer, item: MediaItem, ms: Long) {
        dropMix()
        later = null
        p.setMediaItem(item, ms)
        p.prepare()
        onNextLost?.invoke()
    }

    /** Position in the song being listened to. */
    fun currentPositionMs(): Long {
        val p = exoPlayer ?: return 0L
        val clip = p.currentMediaItem?.clippingConfiguration?.startPositionMs ?: 0L
        val at = p.currentPosition.coerceAtLeast(0L) + clip
        val passage = mix?.takeIf { it.turned }?.prepared?.passage ?: return at
        return (passage.bAt(at * passage.rate / 1000.0 - passage.out) * 1000 / passage.rate).toLong()
    }

    fun currentDurationMs(): Long {
        mix?.takeIf { it.turned }?.let { return it.track.durationMs }
        val p = exoPlayer ?: return 0L
        val clip = p.currentMediaItem?.clippingConfiguration?.startPositionMs ?: 0L
        return if (p.duration > 0) p.duration + clip else p.duration
    }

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

    private companion object {
        /** The phone's audio output is fed a little ahead: a transition cannot be set up at the last moment. */
        const val LATEST_MS = 3_000L
    }
}
