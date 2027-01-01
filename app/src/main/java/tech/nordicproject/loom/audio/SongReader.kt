package tech.nordicproject.loom.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaFormat
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.MediaExtractorCompat
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Decodes a song faster than it plays. Uses the same extractors as the player and keeps the silent
 * frames some files start with, so that a frame here is the same frame there.
 */
@OptIn(UnstableApi::class)
object SongReader {
    /** Receives interleaved stereo: samples, frames, place of the first frame, rate. False stops. */
    fun interface Taker {
        fun take(pcm: ShortArray, frames: Int, at: Long, rate: Int): Boolean
    }

    class Part(val pcm: ShortArray, val rate: Int, val channels: Int)

    /** Exactly [seconds] of sound from [from]; silence where the song has none. */
    fun part(context: Context, file: File, from: Double, seconds: Double, alive: () -> Boolean): Part {
        var out: ShortArray? = null
        var rate = 0
        var first = 0L
        val channels = read(context, file, from) { pcm, frames, at, r ->
            val all = out ?: ShortArray((seconds * r).toInt() * 2).also {
                out = it
                rate = r
                first = (from * r).roundToLong()
            }
            val begin = max(at, first)
            val end = min(at + frames, first + all.size / 2)
            if (end > begin) {
                pcm.copyInto(all, ((begin - first) * 2).toInt(), ((begin - at) * 2).toInt(), ((end - at) * 2).toInt())
            }
            at + frames < first + all.size / 2 && alive()
        }
        return Part(out ?: error("Could not read this song."), rate, channels)
    }

    /** Returns the number of channels of the file. */
    fun read(context: Context, file: File, from: Double, taker: Taker): Int {
        val extractor = MediaExtractorCompat(context)
        try {
            extractor.setDataSource(Uri.fromFile(file), 0)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")
            } ?: error("No sound in this file.")
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            // The decoder needs a few packets to find its feet.
            if (from > 0) extractor.seekTo(((from - 0.2).coerceAtLeast(0.0) * 1e6).toLong(), MediaExtractorCompat.SEEK_TO_PREVIOUS_SYNC)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val out = Output(taker)
            out.format(format)
            if (mime == "audio/raw") readRaw(extractor, out) else decode(extractor, format, mime, out)
            return out.channels
        } finally {
            extractor.release()
        }
    }

    private class Output(private val taker: Taker) {
        var channels = 2
            private set
        private var rate = 44_100
        private var at = -1L
        private var stereo = ShortArray(0)

        fun format(f: MediaFormat) {
            channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val encoding = if (f.containsKey(MediaFormat.KEY_PCM_ENCODING)) f.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
            check(encoding == AudioFormat.ENCODING_PCM_16BIT) { "Unsupported sound format." }
        }

        fun put(buffer: ByteBuffer, timeUs: Long): Boolean {
            val samples = buffer.order(ByteOrder.nativeOrder()).asShortBuffer()
            val frames = samples.remaining() / channels
            if (frames == 0) return true
            if (at < 0) at = (timeUs * rate / 1e6).roundToLong()
            if (stereo.size < frames * 2) stereo = ShortArray(frames * 2)
            if (channels == 2) {
                samples.get(stereo, 0, frames * 2)
            } else {
                for (i in 0 until frames) {
                    stereo[2 * i] = samples.get(i * channels)
                    stereo[2 * i + 1] = samples.get(i * channels + min(1, channels - 1))
                }
            }
            val go = taker.take(stereo, frames, at, rate)
            at += frames
            return go
        }
    }

    private fun readRaw(extractor: MediaExtractorCompat, out: Output) {
        while (extractor.sampleTrackIndex >= 0) {
            val buffer = ByteBuffer.allocateDirect(extractor.sampleSize.toInt().coerceAtLeast(1)).order(ByteOrder.nativeOrder())
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) return
            val time = extractor.sampleTime
            buffer.position(0).limit(size)
            if (!out.put(buffer, time)) return
            extractor.advance()
        }
    }

    private fun decode(extractor: MediaExtractorCompat, format: MediaFormat, mime: String, out: Output) {
        // Like the player, which cuts the silent frames itself.
        format.setInteger(MediaFormat.KEY_ENCODER_DELAY, 0)
        format.setInteger(MediaFormat.KEY_ENCODER_PADDING, 0)
        val codec = MediaCodec.createDecoderByType(mime)
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var fed = false
            var idle = 0
            while (true) {
                if (!fed) {
                    val i = codec.dequeueInputBuffer(5_000)
                    if (i >= 0) {
                        val size = if (extractor.sampleTrackIndex < 0) -1 else extractor.readSampleData(codec.getInputBuffer(i)!!, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            fed = true
                        } else {
                            codec.queueInputBuffer(i, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, if (fed) 10_000 else 0)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    out.format(codec.outputFormat)
                } else if (o >= 0) {
                    idle = 0
                    val buffer = codec.getOutputBuffer(o)!!
                    buffer.position(info.offset).limit(info.offset + info.size)
                    val go = out.put(buffer, info.presentationTimeUs)
                    codec.releaseOutputBuffer(o, false)
                    if (!go || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                } else if (fed && ++idle > 500) {
                    error("The decoder stopped answering.")
                }
            }
        } finally {
            codec.release()
        }
    }
}
