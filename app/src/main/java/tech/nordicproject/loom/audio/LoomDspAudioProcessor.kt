package tech.nordicproject.loom.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time stereo PCM DSP processor running inside Media3 ExoPlayer:
 * - 10-Band RBJ Audio EQ Cookbook stereo biquad filters (32 Hz - 16 kHz) with headroom compensation & soft limiter
 * - Lush click-free Freeverb stereo ambient reverberator
 */
@OptIn(UnstableApi::class)
class LoomDspAudioProcessor : BaseAudioProcessor() {

    private val eqEnabled = AtomicBoolean(false)
    private val reverbEnabled = AtomicBoolean(false)
    private val eqBandsBits = AtomicIntegerArray(10).apply {
        for (i in 0 until 10) set(i, java.lang.Float.floatToRawIntBits(0f))
    }

    private var eq = TenBandEq(44_100)
    private var reverb = StereoReverb(44_100)
    private var activeChannels = 2

    fun setReverb(enabled: Boolean) {
        reverbEnabled.set(enabled)
    }

    fun setEq(enabled: Boolean, bandsDb: List<Float>) {
        eqEnabled.set(enabled)
        for (i in 0 until 10) {
            val v = (bandsDb.getOrElse(i) { 0f }).coerceIn(-12f, 12f)
            eqBandsBits.set(i, java.lang.Float.floatToRawIntBits(v))
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        activeChannels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(22_050)
        eq = TenBandEq(sr)
        reverb = StereoReverb(sr)
        return inputAudioFormat
    }

    override fun isActive(): Boolean = super.isActive()

    override fun onFlush() {
        eq.clear()
        reverb.clear()
    }

    override fun onReset() {
        eq.clear()
        reverb.clear()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val eqOn = eqEnabled.get()
        val revOn = reverbEnabled.get()

        // Fast zero-overhead pass-through when both EQ and Reverb are off & reverb tail settled
        if (!eqOn && !revOn && !reverb.hasActiveTail()) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        if (eqOn) {
            val gains = FloatArray(10) { i ->
                java.lang.Float.intBitsToFloat(eqBandsBits.get(i)).coerceIn(-12f, 12f)
            }
            eq.syncGains(gains)
        }

        val out = replaceOutputBuffer(remaining)
        val ch = activeChannels
        val frameBytes = ch * 2
        val frames = remaining / frameBytes
        val invScale = 1f / 32768f

        for (f in 0 until frames) {
            val s0 = inputBuffer.short.toFloat() * invScale
            val s1 = if (ch >= 2) inputBuffer.short.toFloat() * invScale else s0

            var l = s0
            var r = s1
            if (eqOn) {
                eq.processInPlace(l, r)
                l = eq.outL
                r = eq.outR
            }
            reverb.processInPlace(l, r, revOn)
            l = reverb.outL
            r = reverb.outR

            out.putShort((l.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort())
            if (ch >= 2) {
                out.putShort((r.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort())
            }
            for (extra in 2 until ch) {
                out.putShort(inputBuffer.short)
            }
        }

        // Copy any trailing bytes if buffer wasn't frame-aligned
        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }

    // ─── RBJ Stereo Biquad 10-Band EQ ───────────────────────────────────────

    private class StereoBiquad {
        var b0 = 1f; var b1 = 0f; var b2 = 0f; var a1 = 0f; var a2 = 0f
        var z1L = 0f; var z2L = 0f; var z1R = 0f; var z2R = 0f
        var outL = 0f; var outR = 0f

        fun setBypass() {
            b0 = 1f; b1 = 0f; b2 = 0f; a1 = 0f; a2 = 0f
        }

        fun updateLowShelf(sr: Float, freq: Float, gainDb: Float) {
            if (abs(gainDb) < 0.02f) { setBypass(); return }
            val a = 10f.pow(gainDb / 40f)
            val w0 = (2.0 * PI * (freq.coerceAtMost(sr * 0.45f) / sr)).toFloat()
            val cosW0 = cos(w0); val sinW0 = sin(w0)
            val alpha = sinW0 / 2f * sqrt(2f)
            val twoSqrtAAlpha = 2f * sqrt(a) * alpha
            val b0Raw = a * ((a + 1f) - (a - 1f) * cosW0 + twoSqrtAAlpha)
            val b1Raw = 2f * a * ((a - 1f) - (a + 1f) * cosW0)
            val b2Raw = a * ((a + 1f) - (a - 1f) * cosW0 - twoSqrtAAlpha)
            val a0 = (a + 1f) + (a - 1f) * cosW0 + twoSqrtAAlpha
            val a1Raw = -2f * ((a - 1f) + (a + 1f) * cosW0)
            val a2Raw = (a + 1f) + (a - 1f) * cosW0 - twoSqrtAAlpha
            b0 = b0Raw / a0; b1 = b1Raw / a0; b2 = b2Raw / a0; a1 = a1Raw / a0; a2 = a2Raw / a0
        }

        fun updatePeaking(sr: Float, freq: Float, q: Float, gainDb: Float) {
            if (abs(gainDb) < 0.02f) { setBypass(); return }
            val a = 10f.pow(gainDb / 40f)
            val w0 = (2.0 * PI * (freq.coerceAtMost(sr * 0.45f) / sr)).toFloat()
            val cosW0 = cos(w0); val sinW0 = sin(w0)
            val alpha = sinW0 / (2f * q)
            val b0Raw = 1f + alpha * a
            val b1Raw = -2f * cosW0
            val b2Raw = 1f - alpha * a
            val a0 = 1f + alpha / a
            val a1Raw = -2f * cosW0
            val a2Raw = 1f - alpha / a
            b0 = b0Raw / a0; b1 = b1Raw / a0; b2 = b2Raw / a0; a1 = a1Raw / a0; a2 = a2Raw / a0
        }

        fun updateHighShelf(sr: Float, freq: Float, gainDb: Float) {
            if (abs(gainDb) < 0.02f) { setBypass(); return }
            val a = 10f.pow(gainDb / 40f)
            val w0 = (2.0 * PI * (freq.coerceAtMost(sr * 0.45f) / sr)).toFloat()
            val cosW0 = cos(w0); val sinW0 = sin(w0)
            val alpha = sinW0 / 2f * sqrt(2f)
            val twoSqrtAAlpha = 2f * sqrt(a) * alpha
            val b0Raw = a * ((a + 1f) + (a - 1f) * cosW0 + twoSqrtAAlpha)
            val b1Raw = -2f * a * ((a - 1f) + (a + 1f) * cosW0)
            val b2Raw = a * ((a + 1f) + (a - 1f) * cosW0 - twoSqrtAAlpha)
            val a0 = (a + 1f) - (a - 1f) * cosW0 + twoSqrtAAlpha
            val a1Raw = 2f * ((a - 1f) - (a + 1f) * cosW0)
            val a2Raw = (a + 1f) - (a - 1f) * cosW0 - twoSqrtAAlpha
            b0 = b0Raw / a0; b1 = b1Raw / a0; b2 = b2Raw / a0; a1 = a1Raw / a0; a2 = a2Raw / a0
        }

        fun process(inL: Float, inR: Float) {
            val oL = b0 * inL + z1L
            z1L = b1 * inL - a1 * oL + z2L
            z2L = b2 * inL - a2 * oL
            val oR = b0 * inR + z1R
            z1R = b1 * inR - a1 * oR + z2R
            z2R = b2 * inR - a2 * oR
            outL = oL
            outR = oR
        }

        fun clear() {
            z1L = 0f; z2L = 0f; z1R = 0f; z2R = 0f
        }
    }

    private class TenBandEq(sampleRate: Int) {
        private val sr = sampleRate.coerceAtLeast(22_050).toFloat()
        private val filters = Array(10) { StereoBiquad() }
        private val lastGains = FloatArray(10)
        private var preamp = 1f
        var outL = 0f; var outR = 0f

        fun syncGains(gains: FloatArray) {
            var changed = false
            for (i in 0 until 10) {
                if (abs(gains[i] - lastGains[i]) > 0.01f) {
                    changed = true
                    lastGains[i] = gains[i]
                    val freq = EQ_BAND_FREQS[i]
                    when (i) {
                        0 -> filters[i].updateLowShelf(sr, freq, gains[i])
                        9 -> filters[i].updateHighShelf(sr, freq, gains[i])
                        else -> filters[i].updatePeaking(sr, freq, 1.414f, gains[i])
                    }
                }
            }
            if (changed) {
                val maxBoost = gains.maxOrNull()?.coerceAtLeast(0f) ?: 0f
                preamp = 10f.pow((-maxBoost * 0.42f) / 20f)
            }
        }

        fun processInPlace(inL: Float, inR: Float) {
            var l = inL * preamp
            var r = inR * preamp
            for (f in filters) {
                f.process(l, r)
                l = f.outL
                r = f.outR
            }
            outL = softLimit(l)
            outR = softLimit(r)
        }

        private fun softLimit(x: Float): Float {
            val ax = abs(x)
            return if (ax > 0.88f) x.sign * (0.88f + 0.11f * tanh((ax - 0.88f) / 0.11f)) else x
        }

        fun clear() {
            filters.forEach { it.clear() }
        }
    }

    // ─── Freeverb Stereo Ambient Reverb ─────────────────────────────────────

    private class CombFilter(len: Int) {
        private val buf = FloatArray(len.coerceAtLeast(16))
        private var idx = 0
        private var filterStore = 0f

        fun process(input: Float, feedback: Float, damp: Float): Float {
            val output = buf[idx]
            filterStore = output * (1f - damp) + filterStore * damp
            buf[idx] = input + filterStore * feedback
            idx = if (idx + 1 >= buf.size) 0 else idx + 1
            return output
        }

        fun clear() {
            buf.fill(0f); filterStore = 0f; idx = 0
        }
    }

    private class AllpassFilter(len: Int) {
        private val buf = FloatArray(len.coerceAtLeast(16))
        private var idx = 0

        fun process(input: Float): Float {
            val bufout = buf[idx]
            val output = -input + bufout
            buf[idx] = input + bufout * 0.5f
            idx = if (idx + 1 >= buf.size) 0 else idx + 1
            return output
        }

        fun clear() {
            buf.fill(0f); idx = 0
        }
    }

    private class StereoReverb(sampleRate: Int) {
        private val scale = sampleRate.coerceAtLeast(22_050).toFloat() / 44_100f
        private fun s(n: Int) = (n * scale).roundToInt().coerceAtLeast(32)

        private val combsL = arrayOf(
            CombFilter(s(1116)), CombFilter(s(1188)), CombFilter(s(1277)), CombFilter(s(1356))
        )
        private val combsR = arrayOf(
            CombFilter(s(1116 + 23)), CombFilter(s(1188 + 23)), CombFilter(s(1277 + 23)), CombFilter(s(1356 + 23))
        )
        private val allpassL = arrayOf(AllpassFilter(s(556)), AllpassFilter(s(441)))
        private val allpassR = arrayOf(AllpassFilter(s(556 + 23)), AllpassFilter(s(441 + 23)))
        private var wetMix = 0f
        var outL = 0f; var outR = 0f

        fun hasActiveTail(): Boolean = wetMix >= 0.0002f

        fun processInPlace(inL: Float, inR: Float, enabled: Boolean) {
            val targetWet = if (enabled) 0.34f else 0f
            wetMix += (targetWet - wetMix) * 0.0018f
            if (wetMix < 0.0002f && !enabled) {
                outL = inL
                outR = inR
                return
            }
            val mono = (inL + inR) * 0.018f
            var oL = 0f; var oR = 0f
            for (c in combsL) oL += c.process(mono, 0.855f, 0.28f)
            for (c in combsR) oR += c.process(mono, 0.855f, 0.28f)
            for (a in allpassL) oL = a.process(oL)
            for (a in allpassR) oR = a.process(oR)

            val dry = 1f - wetMix * 0.35f
            val wet = wetMix * 1.45f
            outL = (inL * dry + oL * wet).coerceIn(-0.99f, 0.99f)
            outR = (inR * dry + oR * wet).coerceIn(-0.99f, 0.99f)
        }

        fun clear() {
            combsL.forEach { it.clear() }
            combsR.forEach { it.clear() }
            allpassL.forEach { it.clear() }
            allpassR.forEach { it.clear() }
        }
    }
}
