package tech.nordicproject.loom.audio

import android.content.Context
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.math.roundToLong

/** A passage to play in place of the end of the song [fromId], on into the song [toId]. */
class ArmedPassage(val fromId: String, val toId: String, val passage: Passage)

/**
 * Sits between the decoder and the phone's audio output. When the song it was armed for reaches the
 * passage, the passage is heard instead, sample for sample, and runs on into the next song. The
 * player itself sees two ordinary songs following each other.
 */
@OptIn(UnstableApi::class)
class PassageSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    @Volatile
    var armed: ArmedPassage? = null

    private val songs = ConcurrentHashMap<Long, String>()

    // Only touched by the playback thread.
    private var song: String? = null
    private var offsetUs = 0L
    private var rate = 0
    private var stereo16 = false
    private var padding = 0

    /** Passage being heard, its next frame, and the silent frames its song ends with. */
    private var playing: ArmedPassage? = null
    private var at = 0
    private var endPadding = 0
    private var joining = false
    private var skip = 0

    private var source: ByteBuffer? = null
    private var ours: ByteBuffer? = null
    private var ourTimeUs = 0L

    /** The renderer tells which song starts at [offsetUs] in the player's time. */
    fun onSong(offsetUs: Long, id: String?) {
        if (songs.size > 16) songs.clear()
        if (id != null) songs[offsetUs] = id
    }

    override fun setOutputStreamOffsetUs(outputStreamOffsetUs: Long) {
        offsetUs = outputStreamOffsetUs
        val next = songs[outputStreamOffsetUs]
        val p = playing
        joining = p != null && p.fromId == song && p.toId == next && at > 0
        if (!joining) playing = null
        song = next
        super.setOutputStreamOffsetUs(outputStreamOffsetUs)
    }

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        stereo16 = inputFormat.pcmEncoding == C.ENCODING_PCM_16BIT && inputFormat.channelCount == 2
        rate = inputFormat.sampleRate
        padding = inputFormat.encoderPadding.coerceAtLeast(0)
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
    }

    override fun flush() {
        forget()
        super.flush()
    }

    override fun reset() {
        forget()
        super.reset()
    }

    private fun forget() {
        playing = null
        joining = false
        at = 0
        skip = 0
        source = null
        ours = null
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (buffer !== source) {
            source = buffer
            ourTimeUs = presentationTimeUs
            ours = replace(buffer, presentationTimeUs)
        }
        val mine = ours
        val done = when {
            mine == null -> super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
            mine.hasRemaining() -> super.handleBuffer(mine, ourTimeUs, encodedAccessUnitCount)
            else -> true
        }
        if (done) {
            if (mine != null) buffer.position(buffer.limit())
            source = null
            ours = null
        }
        return done
    }

    /** What to play instead of [buffer], or null to leave it alone. */
    private fun replace(buffer: ByteBuffer, timeUs: Long): ByteBuffer? {
        if (!stereo16) return null
        val frames = buffer.remaining() / 4
        val first = ((timeUs - offsetUs) * rate / 1e6).roundToLong()
        val p = playing ?: armed?.takeIf { it.fromId == song && it.passage.rate == rate && first + frames > it.passage.out } ?: return null
        val passage = p.passage
        if (song == p.fromId) {
            playing = p
            endPadding = padding
            val start = (first - passage.out).toInt()
            at = start + frames
            return copy(buffer, 0, frames, start, passage)
        }
        if (passage.rate != rate) {
            playing = null
            return null
        }
        if (joining) {
            joining = false
            at -= endPadding
            // The song was started a little early, so that it falls into step by skipping frames.
            skip = (passage.resume - (passage.frames - at) - first).toInt().coerceIn(0, rate / 5)
        }
        val drop = min(skip, frames)
        skip -= drop
        ourTimeUs = timeUs + drop * 1_000_000L / rate
        val out = copy(buffer, drop, frames - drop, at, passage)
        at += frames - drop
        if (at >= passage.frames) playing = null
        return out
    }

    /** [count] frames of [buffer] after [drop], those covered by the passage replaced from its frame [start] on. */
    private fun copy(buffer: ByteBuffer, drop: Int, count: Int, start: Int, passage: Passage): ByteBuffer {
        val out = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
        val src = buffer.duplicate().order(ByteOrder.nativeOrder())
        src.position(buffer.position() + drop * 4)
        val pcm = passage.pcm
        // The last instants melt into the song itself, should they be a hair apart.
        val blend = min(passage.frames, passage.rate / 100)
        val solo = passage.frames - blend
        for (i in 0 until count) {
            val l = src.short
            val r = src.short
            val k = start + i
            when {
                k < 0 || k >= passage.frames -> out.putShort(l).putShort(r)
                k < solo -> out.putShort(pcm[2 * k]).putShort(pcm[2 * k + 1])
                else -> {
                    val t = (k - solo).toFloat() / blend
                    out.putShort((pcm[2 * k] * (1 - t) + l * t).toInt().toShort())
                    out.putShort((pcm[2 * k + 1] * (1 - t) + r * t).toInt().toShort())
                }
            }
        }
        out.flip()
        return out
    }
}

/** The usual audio renderer, telling [sink] which song each stretch of sound belongs to. */
@OptIn(UnstableApi::class)
class PassageRenderer(
    context: Context,
    codecs: MediaCodecAdapter.Factory,
    selector: MediaCodecSelector,
    fallback: Boolean,
    handler: Handler,
    listener: AudioRendererEventListener,
    private val sink: PassageSink,
) : MediaCodecAudioRenderer(context, codecs, selector, fallback, handler, listener, sink) {

    override fun onStreamChanged(formats: Array<out Format>, startPositionUs: Long, offsetUs: Long, mediaPeriodId: MediaSource.MediaPeriodId) {
        val at = timeline.getIndexOfPeriod(mediaPeriodId.periodUid)
        val id = if (at == C.INDEX_UNSET) null else {
            val window = timeline.getPeriod(at, Timeline.Period()).windowIndex
            timeline.getWindow(window, Timeline.Window()).mediaItem.mediaId
        }
        sink.onSong(offsetUs, id)
        super.onStreamChanged(formats, startPositionUs, offsetUs, mediaPeriodId)
    }
}
