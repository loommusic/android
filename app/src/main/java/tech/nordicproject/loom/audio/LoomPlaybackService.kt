package tech.nordicproject.loom.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import tech.nordicproject.loom.LoomApp
import tech.nordicproject.loom.MainActivity
import tech.nordicproject.loom.R

/**
 * Background Foreground MediaSessionService powering lock-screen artwork, notification controls,
 * Bluetooth/headphone Next/Prev/Play/Pause keys, and custom real-time Studio DSP!
 */
@OptIn(UnstableApi::class)
class LoomPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as LoomApp
        val dsp = app.dspProcessor

        val passages = PassageSink(DefaultAudioSink.Builder(this).setAudioProcessors(arrayOf(dsp)).build())
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioRenderers(
                context: Context,
                extensionRendererMode: Int,
                mediaCodecSelector: MediaCodecSelector,
                enableDecoderFallback: Boolean,
                audioSink: AudioSink,
                eventHandler: Handler,
                eventListener: AudioRendererEventListener,
                out: ArrayList<Renderer>,
            ) {
                out += PassageRenderer(
                    context, codecAdapterFactory, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, passages,
                )
            }
        }

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(TrackDataSource.Factory(app.trackLoader)))
            // Keeps the processor and Wi-Fi awake while a song plays or loads with the screen off.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        // ForwardingPlayer intercepts lock-screen / Bluetooth Next & Previous commands
        // and routes them to LoomViewModel's smart Radio/Queue navigation!
        val forwarding = object : ForwardingPlayer(exoPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(COMMAND_SEEK_TO_NEXT)
                    .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(COMMAND_SEEK_TO_PREVIOUS)
                    .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    COMMAND_SEEK_TO_NEXT,
                    COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    COMMAND_SEEK_TO_PREVIOUS,
                    COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            // While two songs are mixed, the player is still on the first one when the second is heard.
            override fun getCurrentPosition(): Long = app.audioController.currentPositionMs()
            override fun getContentPosition(): Long = currentPosition
            override fun getDuration(): Long = app.audioController.currentDurationMs()
            override fun getContentDuration(): Long = duration
            override fun getBufferedPosition(): Long = currentPosition + super.getTotalBufferedDuration()
            override fun getContentBufferedPosition(): Long = bufferedPosition
            override fun seekTo(positionMs: Long) = app.audioController.seekTo(positionMs)
            override fun seekTo(mediaItemIndex: Int, positionMs: Long) = app.audioController.seekTo(positionMs)

            override fun seekToNext() {
                app.audioController.onExternalNext?.invoke()
            }

            override fun seekToNextMediaItem() {
                app.audioController.onExternalNext?.invoke()
            }

            override fun seekToPrevious() {
                app.audioController.onExternalPrev?.invoke()
            }

            override fun seekToPreviousMediaItem() {
                app.audioController.onExternalPrev?.invoke()
            }
        }

        app.audioController.attachPlayer(exoPlayer, passages)
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider(this).apply { setSmallIcon(R.drawable.ic_loom_logo) }
        )

        val launchIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, forwarding)
            .setSessionActivity(launchIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        val app = application as LoomApp
        mediaSession?.run {
            app.audioController.detachPlayer()
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
