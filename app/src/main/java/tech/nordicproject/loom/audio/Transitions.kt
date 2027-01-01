package tech.nordicproject.loom.audio

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/*
 * Mixed playlists: one song flows into the next, the way a DJ does it. Same engine as the desktop
 * app (transitions.rs): change both together.
 *
 * analyze() finds tempo, beats, key and where the music really starts and ends. planMix() picks
 * where the two songs meet, on a bar line and away from the singing. renderMix() builds the whole
 * passage ahead of time, so playback only has to read it. Sound is interleaved stereo, 16 bits.
 */

enum class MixStyle(val label: String, val note: String) {
    Auto("Auto", "Loom picks what suits these two songs."),
    Blend("Blend", "Both play together, and the bass changes hands halfway."),
    Rise("Rise", "The next song opens up from its highs to its bass."),
    Fade("Fade", "One goes down while the other comes up."),
    Echo("Echo", "The song leaves in an echo and the next one drops in."),
    Off("None", "No transition between these two songs."),
}

/** How the volume of both songs moves. */
enum class MixVolume(val label: String) { Crossfade("Crossfade"), Smooth("Smooth"), Overlap("Overlap"), Cut("Cut") }

/** Which song has the bass. */
enum class MixBass(val label: String) { Both("Flat"), Swap("Bass swap"), EndSwap("End bass swap") }

enum class MixEffect(val label: String) { Nothing("None"), HighPass("High pass"), LowPass("Low pass"), Echo("Echo") }

/**
 * Where everything stands at one moment: first song, then second. Volume and bass go from 0 to 1
 * (untouched), the effect from 0 (none) to 1.
 */
class MixShape {
    val volume = FloatArray(2)
    val bass = FloatArray(2)
    val effect = FloatArray(2)
}

/** What a transition is made of. */
data class Mix(val volume: MixVolume, val bass: MixBass, val effect: MixEffect) {
    /** Where the first song is thrown into the echo. */
    val throwAt: Double get() = if (volume == MixVolume.Cut) 0.5 else 0.62

    /** At [x], from 0 to 1 across a passage of [beats] beats. */
    fun shape(x: Double, beats: Double, into: MixShape = MixShape()): MixShape {
        fun set(to: FloatArray, a: Float, b: Float) {
            to[0] = a
            to[1] = b
        }
        fun part(from: Double, to: Double) = ((x - from) / (to - from)).coerceIn(0.0, 1.0).toFloat()
        when (volume) {
            MixVolume.Crossfade -> set(into.volume, cos(x * PI / 2).toFloat(), sin(x * PI / 2).toFloat())
            MixVolume.Smooth -> set(into.volume, 1 - ease((x - 0.62) / 0.38), ease(x / 0.4))
            MixVolume.Overlap -> set(into.volume, 1 - ease((x - 0.86) / 0.14), ease(x / 0.1))
            MixVolume.Cut -> if (x < 0.5) set(into.volume, 1f, 0f) else set(into.volume, 0f, 1f)
        }
        if (bass == MixBass.Both) {
            set(into.bass, 1f, 1f)
        } else {
            // The bass changes hands on a bar line, within a beat.
            val t = ease((x - if (bass == MixBass.Swap) 0.5 else 0.75) * beats + 0.5)
            set(into.bass, 1 - t, t)
        }
        when (effect) {
            MixEffect.Nothing -> set(into.effect, 0f, 0f)
            MixEffect.HighPass -> set(into.effect, part(0.7, 1.0), 1 - part(0.0, 0.7))
            MixEffect.LowPass -> set(into.effect, part(0.35, 1.0), 1 - part(0.0, 0.6))
            MixEffect.Echo -> set(into.effect, if (x < throwAt) part(throwAt - 0.12, throwAt) else 1 - 0.8f * part(throwAt, 1.0), 0f)
        }
        return into
    }
}

/** What a style is made of. */
private fun MixStyle.mix(): Mix = when (this) {
    MixStyle.Blend -> Mix(MixVolume.Smooth, MixBass.Swap, MixEffect.Nothing)
    MixStyle.Rise -> Mix(MixVolume.Overlap, MixBass.EndSwap, MixEffect.HighPass)
    MixStyle.Echo -> Mix(MixVolume.Cut, MixBass.Both, MixEffect.Echo)
    else -> Mix(MixVolume.Crossfade, MixBass.Both, MixEffect.Nothing)
}

/**
 * What the listener asked for between two songs. [bars] 0 lets Loom decide, and the style gives
 * whatever was not picked by hand.
 */
@Serializable
data class MixChoice(
    val style: MixStyle = MixStyle.Auto,
    val bars: Int = 0,
    val volume: MixVolume? = null,
    val bass: MixBass? = null,
    val effect: MixEffect? = null,
) {
    val byHand: Boolean get() = volume != null || bass != null || effect != null
}

/** Above this, the beat is clear enough to be followed. */
const val STEADY = 1.9f
const val WAVE_RATE = 10.0
const val DETAIL_RATE = 50.0

/** Goes up when [analyze] hears better: songs heard before are listened to again. */
const val EARS = 1

/** Levels are kept as characters, from this one on: light in memory and in JSON. */
private const val DETAIL_ZERO = 35
private const val DETAIL_STEPS = 56

@Serializable
data class SongAnalysis(
    val seconds: Double = 0.0,
    val bpm: Float = 120f,
    /** How clearly the beat stands out near the start and near the end. */
    val steadyIn: Float = 0f,
    val steadyOut: Float = 0f,
    /** A bar line near the start and one near the end, in seconds. */
    val barIn: Double = 0.0,
    val barOut: Double = 0.0,
    /** Where the music starts and ends, without silence nor the last seconds of a fade-out. */
    val start: Double = 0.0,
    val end: Double = 0.0,
    /** Camelot number 1-12, and whether the key is major (B) or minor (A). */
    val key: Int = 1,
    val major: Boolean = true,
    /** Loudness, 0-255, [WAVE_RATE] times per second. */
    val wave: List<Int> = emptyList(),
    /** The same, [DETAIL_RATE] times per second, to be drawn. Read it with [detailAt]. */
    val detail: String = "",
    /** [EARS] when it was heard. */
    val ears: Int = 0,
) {
    /** Loudness from 0 to 1. */
    fun detailAt(i: Int): Float = if (i in detail.indices) (detail[i].code - DETAIL_ZERO) / DETAIL_STEPS.toFloat() else 0f

    val camelot: String get() = "$key${if (major) "B" else "A"}"

    /** Loudness over time, 1 being the usual loudness of the song: running total, each value capped at 1. */
    private val loudness: FloatArray by lazy {
        val usual = wave.sorted().getOrElse(wave.size * 7 / 10) { 1 }.coerceAtLeast(1).toFloat()
        val sums = FloatArray(wave.size + 1)
        for (i in wave.indices) sums[i + 1] = sums[i] + min(wave[i] / usual, 1f)
        sums
    }

    /** Seconds of full sound between two moments: a quiet one counts for less, silence for nothing. */
    fun music(from: Double, to: Double): Double {
        if (wave.isEmpty()) return max(to - from, 0.0)
        val sums = loudness
        val last = sums.size - 1
        fun at(t: Double): Double {
            val i = min(max(t, 0.0) * WAVE_RATE, last.toDouble())
            val k = min(i.toInt(), last - 1)
            return lerp(sums[k], sums[k + 1], (i - k).toFloat()).toDouble()
        }
        return max((at(to) - at(from)) / WAVE_RATE, 0.0)
    }

    fun level(from: Double, to: Double): Double = music(from, to) / max(to - from, 1e-6)
}

/** Neighbours on the Camelot wheel sound right together. */
private fun keysAgree(a: SongAnalysis, b: SongAnalysis): Boolean {
    val gap = (a.key - b.key).mod(12)
    return if (a.major == b.major) gap == 0 || gap == 1 || gap == 11 else gap == 0
}

// ─── Analysis ───────────────────────────────────────────────────────────────

private const val LOW_RATE = 11_025
private const val HOP = 128

/** Onset values per second. */
private const val ENV_RATE = LOW_RATE.toDouble() / HOP

private class Floats(size: Int = 1 shl 16) {
    var data = FloatArray(size)
        private set
    var size = 0
        private set

    fun add(v: Float) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }

    fun toArray(): FloatArray = data.copyOf(size)
}

/** Brings sound down to one channel at [LOW_RATE], piece by piece: a whole song never sits in memory. */
class LowSound(rate: Int) {
    private val step = rate.toDouble() / LOW_RATE
    private var next = step
    private var seen = 0L
    private var sum = 0f
    private var count = 0
    private val out = Floats()

    fun add(pcm: ShortArray, frames: Int, from: Int = 0) {
        for (i in from until from + frames) {
            sum += (pcm[2 * i] + pcm[2 * i + 1]) * (1f / 65536f)
            count++
            seen++
            if (seen >= next - 1e-6) {
                out.add(sum / count)
                sum = 0f
                count = 0
                next += step
            }
        }
    }

    val isEmpty: Boolean get() = seen == 0L

    fun silence(frames: Long) {
        for (i in 0 until frames) {
            count++
            if (++seen >= next - 1e-6) {
                out.add(0f)
                count = 0
                next += step
            }
        }
    }

    fun toArray(): FloatArray = out.toArray()
}

private class Spectrum(private val n: Int) {
    private val window = FloatArray(n) { (0.5 - 0.5 * cos(2 * PI * it / n)).toFloat() }
    private val wr = FloatArray(n / 2) { cos(2 * PI * it / n).toFloat() }
    private val wi = FloatArray(n / 2) { (-sin(2 * PI * it / n)).toFloat() }
    private val re = FloatArray(n)
    private val im = FloatArray(n)

    fun run(x: FloatArray, from: Int) {
        for (i in 0 until n) {
            re[i] = x[from + i] * window[i]
            im[i] = 0f
        }
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                val t = re[i]
                re[i] = re[j]
                re[j] = t
            }
        }
        var len = 2
        while (len <= n) {
            val half = len / 2
            val step = n / len
            for (start in 0 until n step len) {
                for (k in 0 until half) {
                    val p = start + k
                    val q = p + half
                    val c = wr[k * step]
                    val s = wi[k * step]
                    val tr = re[q] * c - im[q] * s
                    val ti = re[q] * s + im[q] * c
                    re[q] = re[p] - tr
                    im[q] = im[p] - ti
                    re[p] += tr
                    im[p] += ti
                }
            }
            len *= 2
        }
    }

    fun mag(k: Int): Float = sqrt(re[k] * re[k] + im[k] * im[k])
}

private fun percentile(values: FloatArray, p: Float): Float {
    val v = values.sortedArray()
    return v.getOrElse(((max(v.size, 1) - 1) * p).toInt()) { 0f }
}

/** Against its own surroundings, so that quiet passages count too. */
private fun clean(v: FloatArray): FloatArray {
    val reach = (ENV_RATE * 0.25).toInt()
    val sum = DoubleArray(v.size + 1)
    for (i in v.indices) sum[i + 1] = sum[i] + v[i]
    val out = FloatArray(v.size) { i ->
        val p = max(i - reach, 0)
        val q = min(i + reach + 1, v.size)
        max(v[i] - ((sum[q] - sum[p]) / (q - p)).toFloat(), 0f)
    }
    val mean = max(out.sum() / max(out.size, 1), 1e-6f)
    for (i in out.indices) out[i] = min(out[i] / mean, 12f)
    return out
}

/** How strongly something starts at each instant: whole spectrum, and bass alone. */
private fun onsets(mono: FloatArray): Pair<FloatArray, FloatArray> {
    val n = 512
    val spec = Spectrum(n)
    val last = FloatArray(n / 2)
    val all = Floats(1 shl 12)
    val low = Floats(1 shl 12)
    for (at in 0 until max(mono.size - n, 0) step HOP) {
        spec.run(mono, at)
        var a = 0f
        var b = 0f
        for (k in 1 until n / 2) {
            val m = ln(1f + 30f * spec.mag(k))
            val rise = max(m - last[k], 0f)
            last[k] = m
            a += rise
            if (k <= 7) b += rise
        }
        all.add(a)
        low.add(b)
    }
    return clean(all.toArray()) to clean(low.toArray())
}

private fun FloatArray.at(i: Double): Float {
    val k = floor(i).toInt()
    val t = (i - k).toFloat()
    return getOrElse(k) { 0f } * (1 - t) + getOrElse(k + 1) { 0f } * t
}

private fun tempo(env: FloatArray): Float {
    val n = env.size
    val mean = env.sum() / max(n, 1)
    val acf = FloatArray((ENV_RATE * 4).toInt() + 2) { lag ->
        var s = 0f
        for (i in 0 until n - lag) s += (env[i] - mean) * (env[i + lag] - mean)
        s / max(n - lag, 1)
    }
    var best = -Float.MAX_VALUE
    var centre = 120.0
    for (i in 0..230) {
        val bpm = 65.0 + i * 0.5
        val lag = ENV_RATE * 60 / bpm
        val sum = acf.at(lag) + 0.6f * acf.at(lag * 2) + 0.4f * acf.at(lag * 4) + 0.3f * acf.at(lag * 0.5)
        val taste = exp(-0.5 * (log2(bpm / 115) / 0.75).pow(2)).toFloat()
        if (sum * taste > best) {
            best = sum * taste
            centre = bpm
        }
    }
    // The pulse of the whole song, to a few hundredths of a beat per minute.
    fun pulse(bpm: Double): Double = (1..2).sumOf { h ->
        val w = 2 * PI * bpm * h / 60 / ENV_RATE
        val c = cos(w)
        val s = sin(w)
        var x = 1.0
        var y = 0.0
        var re = 0.0
        var im = 0.0
        for (e in env) {
            re += e * x
            im += e * y
            val t = x * c - y * s
            y = x * s + y * c
            x = t
        }
        hypot(re, im)
    }
    var step = 0.2
    repeat(3) {
        val from = centre
        centre = (-8..8).map { from + it * step }.maxBy { pulse(it) }
        step /= 6
    }
    // Most songs are made on a whole tempo.
    val whole = centre.roundToInt()
    return if (abs(centre - whole) < 0.04) whole.toFloat() else centre.toFloat()
}

/** Bar line inside [from]..[to] (seconds) and how clear the beat is there. */
private fun barLine(all: FloatArray, low: FloatArray, bpm: Float, from: Double, to: Double): Pair<Double, Float> {
    val beat = ENV_RATE * 60 / bpm
    val a = max(from * ENV_RATE, 0.0)
    val b = min(to * ENV_RATE, all.size.toDouble())
    val beats = floor((b - a) / beat).toInt()
    if (beats < 8) return from to 0f
    val scores = FloatArray((beat * 2).toInt()) { i ->
        var s = 0f
        for (k in 0 until beats) {
            val x = a + i * 0.5 + k * beat
            s += all.at(x) + low.at(x)
        }
        s / beats
    }
    val top = scores.indices.maxBy { scores[it] }
    val phase = top * 0.5
    // The first beat of a bar carries the most weight.
    val one = (0..3).maxBy { q ->
        val hits = (q until beats step 4).map { k ->
            val x = a + phase + k * beat
            low.at(x) * 1.5f + all.at(x)
        }
        hits.sum() / max(hits.size, 1)
    }
    // A frame of the envelope looks at what is under its window, half of it ahead.
    val centre = 256.0 / LOW_RATE
    return (a + phase + one * beat) / ENV_RATE + centre to scores[top] / max(scores.sum() / scores.size, 1e-3f)
}

// Krumhansl's profiles: how much each degree belongs to a major or a minor key.
private val MAJOR = floatArrayOf(6.35f, 2.23f, 3.48f, 2.33f, 4.38f, 4.09f, 2.52f, 5.19f, 2.39f, 3.66f, 2.29f, 2.88f)
private val MINOR = floatArrayOf(6.33f, 2.68f, 3.52f, 5.38f, 2.60f, 3.53f, 2.54f, 4.75f, 3.98f, 2.69f, 3.34f, 3.17f)

private fun key(mono: FloatArray): Pair<Int, Boolean> {
    val n = 4096
    val spec = Spectrum(n)
    val chroma = FloatArray(12)
    val degree = IntArray(500) { k ->
        if (k < 22) 0 else (69 + 12 * log2(k.toDouble() * LOW_RATE / n / 440)).roundToInt().mod(12)
    }
    for (from in 0 until max(mono.size - n, 0) step n) {
        spec.run(mono, from)
        val one = FloatArray(12)
        for (k in 22 until 500) one[degree[k]] += spec.mag(k)
        val sum = one.sum()
        if (sum > 1f) for (i in 0..11) chroma[i] += one[i] / sum
    }
    fun fit(profile: FloatArray, root: Int): Float {
        val mp = profile.sum() / 12
        val mc = chroma.sum() / 12
        var xy = 0f
        var xx = 0f
        var yy = 1e-9f
        for (i in 0..11) {
            val x = profile[i] - mp
            val y = chroma[(i + root) % 12] - mc
            xy += x * y
            xx += x * x
            yy += y * y
        }
        return xy / sqrt(xx * yy)
    }
    val (root, major) = (0..11).flatMap { listOf(it to true, it to false) }
        .maxBy { (r, maj) -> fit(if (maj) MAJOR else MINOR, r) }
    // C major is 8B, and each fifth up adds one. A minor shares its number with C major.
    val tonic = if (major) root else (root + 3) % 12
    return (tonic * 7 + 7) % 12 + 1 to major
}

fun analyze(mono: FloatArray): SongAnalysis {
    val seconds = mono.size.toDouble() / LOW_RATE
    val slice = 0.05
    val per = (LOW_RATE * slice).toInt()
    val rms = FloatArray((mono.size + per - 1) / per) { i ->
        val to = min((i + 1) * per, mono.size)
        var s = 0f
        for (k in i * per until to) s += mono[k] * mono[k]
        sqrt(s / (to - i * per))
    }
    // Slices are a hair shorter than `slice`: their real length keeps long songs in time.
    val real = per.toDouble() / LOW_RATE
    val smooth = FloatArray(rms.size) { i ->
        val p = max(i - 4, 0)
        val q = min(i + 5, rms.size)
        var s = 0f
        for (k in p until q) s += rms[k]
        s / (q - p)
    }
    val usual = max(percentile(smooth, 0.7f), 1e-5f)
    val start = max(rms.indexOfFirst { it > usual * 0.12f }, 0) * real
    val end = smooth.indexOfLast { it > usual * 0.32f }.let { if (it < 0) seconds else min((it + 1) * real, seconds) }

    val (all, low) = onsets(mono)
    val bpm = tempo(FloatArray(all.size) { all[it] + low[it] })
    // The beat is looked for where the song is in full swing, not in a quiet opening or ending.
    val span = (4 / real).toInt()
    val full = (smooth.indices step span).map { i ->
        val to = min(i + span, smooth.size)
        var sum = 0f
        for (k in i until to) sum += smooth[k]
        sum / (to - i) > usual * 0.5f
    }
    val from = full.indexOf(true).let { if (it < 0) start else (it * span * real).coerceIn(start, start + 20) }
    val to = full.lastIndexOf(true).let { if (it < 0) end else ((it + 1) * span * real).coerceIn(end - 30, end) }
    val (barIn, steadyIn) = barLine(all, low, bpm, from, min(from + 32, seconds))
    val (barOut, steadyOut) = barLine(all, low, bpm, max(to - 40, 0.0), to)
    val (key, major) = key(mono)

    val peak = max(percentile(rms, 0.98f), 1e-5f)
    val wave = List((seconds * WAVE_RATE).toInt()) { i ->
        val p = (i / WAVE_RATE / real).toInt().coerceAtMost(rms.lastIndex)
        val loud = max(rms[p], rms.getOrElse(p + 1) { 0f })
        (min(loud / peak, 1f) * 255).toInt()
    }
    val fine = LOW_RATE / DETAIL_RATE
    val tops = FloatArray((mono.size / fine).toInt()) { i ->
        var m = 0f
        for (k in (i * fine).toInt() until min(((i + 1) * fine).toInt(), mono.size)) m = max(m, abs(mono[k]))
        m
    }
    val top = max(percentile(tops, 0.99f), 1e-5f)
    val detail = String(CharArray(tops.size) { (DETAIL_ZERO + (min(tops[it] / top, 1f) * DETAIL_STEPS).roundToInt()).toChar() })
    return SongAnalysis(seconds, bpm, steadyIn, steadyOut, barIn, barOut, start, end, key, major, wave, detail, EARS)
}

// ─── Plan ───────────────────────────────────────────────────────────────────

/** When the singing ends in the first song and starts in the second, in seconds, when lyrics tell. */
data class Voices(val outEnds: Double? = null, val inStarts: Double? = null)

/** Everything in seconds: [out] in the first song, [bIn] in the second. */
data class MixPlan(
    val style: MixStyle,
    val mix: Mix,
    val bars: Int,
    /** Where the passage starts in the first song, and its length. */
    val out: Double,
    val len: Double,
    /** Where the second song starts. Below zero it waits. */
    val bIn: Double,
    /** Speed of the second song while both play, and the time it takes to come back to its own. */
    val ratio: Double,
    val settle: Double,
    /** One beat of the first song. */
    val beat: Double,
) {
    val beats: Double get() = len / beat

    /** The whole passage, back to normal speed and with room for an echo to die away. */
    val total: Double get() = max(len + settle, if (mix.effect == MixEffect.Echo) len * mix.throwAt + beat * 7 else 0.0)

    /** How much of the second song a passage of [seconds] reads. */
    fun bSeconds(seconds: Double): Double = max(bIn, 0.0) + max(total, seconds) * max(ratio, 1.0) + 1
}

/** Brings [b] next to [a] by halving or doubling: 70 and 140 share the same beat. */
private fun nearestTempo(a: Float, b: Float): Float =
    listOf(b * 0.5f, b, b * 2f).minBy { abs(ln(it / a)) }

/** How much is missing for this level to sound full, from 0 to 1. */
private fun hole(level: Double): Double = max(1 - level / 0.75, 0.0)

/** A bar line where a song can leave or come in, and what it costs. */
private class Door(val at: Double, val cost: Double)

/** How far from the end, or from the start, the songs may meet, and the full music this may cost. */
private const val LEAVE = 32.0
private const val LEAVE_LOSS = 7.0
private const val ENTER = 18.0
private const val ENTER_LOSS = 5.0

/**
 * Goes through the places where the songs can meet, and the styles and lengths left open, and keeps
 * what sounds best: no hole in the sound, no voice over another, and as little music lost as
 * possible. Costs are in seconds: one second of silence weighs more than one of music left out.
 */
fun planMix(a: SongAnalysis, b: SongAnalysis, voices: Voices, choice: MixChoice): MixPlan? = weigh(a, b, voices, choice)?.second

/** The best plan, and its cost. */
private fun weigh(a: SongAnalysis, b: SongAnalysis, voices: Voices, choice: MixChoice): Pair<Double, MixPlan>? {
    if (choice.style == MixStyle.Off || a.seconds < 40 || b.seconds < 40) return null
    val near = a.bpm.toDouble() / nearestTempo(a.bpm, b.bpm)
    val steadyOut = a.steadyOut > STEADY
    val steadyIn = b.steadyIn > STEADY
    val onBeat = steadyOut && steadyIn && near in 0.92..1.08
    // Two beats that do not go together, if both are heard.
    val fight = !onBeat && steadyOut && steadyIn
    val agree = keysAgree(a, b)
    val beat = 60.0 / a.bpm
    val bar = beat * 4
    val barB = 240.0 / b.bpm
    val sungUntil = voices.outEnds?.takeIf { it < a.seconds }
    val sungFrom = voices.inStarts

    // Bar lines where the first song can be gone, and what this leaves out.
    val latest = min(a.end + bar, a.seconds)
    val lastLine = if (steadyOut) a.barOut + floor((latest - a.barOut) / bar) * bar else a.end
    val exits = generateSequence(0) { it + 1 }.map { lastLine - it * bar }.takeWhile { it > a.end - LEAVE }.mapNotNull { at ->
        val lost = a.music(at, a.end)
        val unsung = sungUntil?.let { a.music(at, it) } ?: 0.0
        if (lost <= LEAVE_LOSS) Door(at, lost * 0.5 + unsung * 2) else null
    }.toList()
    // Bar lines where the second one can come in.
    val firstLine = if (steadyIn) b.barIn + ceil((b.start - 0.08 - b.barIn) / barB) * barB else b.start
    val entries = generateSequence(-1) { it + 1 }.map { firstLine + it * barB }.takeWhile { it < b.start + ENTER }.mapNotNull { at ->
        val lost = b.music(b.start, at)
        val unsung = sungFrom?.let { max(at - it + 0.3, 0.0) } ?: 0.0
        if (at >= 0 && lost <= ENTER_LOSS && unsung < barB) Door(at, lost * 0.5 + unsung * 3) else null
    }.toList()

    val auto = choice.style == MixStyle.Auto
    val styles = if (auto) {
        listOf(MixStyle.Blend, MixStyle.Rise, MixStyle.Echo, MixStyle.Fade).map { it to it.mix() } +
            // The first song stays up while a quiet beginning comes in under it.
            (MixStyle.Fade to MixStyle.Fade.mix().copy(volume = MixVolume.Smooth))
    } else {
        listOf(choice.style to choice.style.mix())
    }
    var best: MixPlan? = null
    var least = Double.MAX_VALUE
    for ((style, base) in styles) {
        val mix = Mix(choice.volume ?: base.volume, choice.bass ?: base.bass, choice.effect ?: base.effect)
        val cut = mix.volume == MixVolume.Cut
        // How well the style suits these two songs, wherever they meet.
        val taste = when {
            !auto -> 0.0
            style == MixStyle.Blend && onBeat -> if (agree) 0.0 else 3.0
            style == MixStyle.Rise && onBeat -> if (agree) 1.0 else 0.0
            style == MixStyle.Echo && steadyOut -> if (onBeat) 2.5 else 0.0
            style == MixStyle.Fade -> if (onBeat) 4.0 else 1.0
            else -> continue
        }
        val lengths = when {
            choice.bars > 0 -> listOf(choice.bars to 0.0)
            cut -> listOf(2 to 0.0)
            style == MixStyle.Blend -> listOf(8 to 0.0, 4 to 0.8, 2 to 2.5)
            style == MixStyle.Rise -> listOf(4 to 0.0, 8 to 0.3, 2 to 1.5)
            else -> listOf(4 to 0.0, 2 to 0.6, 8 to 0.5)
        }
        val ratio = if (onBeat && !cut) near else 1.0
        for ((bars, short) in lengths) {
            val len = min(min(bars * bar, a.seconds * 0.4), (b.seconds - b.start) * 0.4)
            val half = if (cut) len * 0.5 else 0.0
            val long = if (choice.bars == 0) max(len - 20, 0.0) * 0.3 else 0.0
            // Volumes in the middle of each beat.
            val steps = max((len / beat).roundToInt(), 1)
            val step = len / steps
            val volumes = Array(steps) { mix.shape((it + 0.5) / steps, steps.toDouble()).volume }
            val first = DoubleArray(steps)
            for (exit in exits) {
                var out = exit.at - len
                // Only a length cut short can fall beside a bar line.
                if (steadyOut) out = a.barOut + floor((out - a.barOut) / bar + 0.01) * bar
                if (out < a.seconds * 0.4) continue
                val fixed = taste + short + long + exit.cost
                if (least <= fixed) continue
                for (k in 0 until steps) first[k] = volumes[k][0] * a.level(out + k * step, out + (k + 1) * step)
                // An echo needs something to throw.
                val thrown = if (mix.effect == MixEffect.Echo) {
                    val at = out + len * mix.throwAt
                    hole(a.level(at - 2 * beat, at)) * 5
                } else {
                    0.0
                }
                for (entry in entries) {
                    var cost = fixed + entry.cost + thrown
                    var both = 0.0
                    for (k in 0 until steps) {
                        val t = k * step
                        val tb = entry.at + (t - half) * ratio
                        val second = volumes[k][1] * b.level(tb, tb + step * ratio)
                        cost += hole(sqrt(first[k] * first[k] + second * second)) * step * 2.5
                        if (fight) cost += max(min(first[k], second) - 0.15, 0.0) * step * 1.5
                        val singsA = sungUntil != null && out + t + step * 0.5 < sungUntil && volumes[k][0] > 0.35f
                        val singsB = sungFrom != null && tb + step * 0.5 > sungFrom && volumes[k][1] > 0.35f
                        if (singsA && singsB) both += step
                    }
                    cost += max(both - bar * 0.5, 0.0) * 1.5
                    // The second song must hold by itself once it is alone.
                    val alone = entry.at + (len - half) * ratio
                    for (k in 0 until 4) cost += hole(b.level(alone + k * barB, alone + (k + 1) * barB)) * barB * 0.6
                    if (cost < least) {
                        least = cost
                        best = MixPlan(
                            style = style,
                            mix = mix,
                            bars = bars,
                            out = out,
                            len = len,
                            // On a cut, the second song drops in halfway, on its first beat.
                            bIn = entry.at - half,
                            ratio = ratio,
                            settle = if (abs(ratio - 1) > 0.0005) 8.0 else 0.0,
                            beat = beat,
                        )
                    }
                }
            }
        }
    }
    return best?.let { least to it }
}

// ─── Order ──────────────────────────────────────────────────────────────────

/** A song of a playlist to be put in order. */
class ListedSong(
    val song: SongAnalysis,
    val voices: Voices,
    /** Main artist: the same one twice in a row is better avoided. */
    val artist: String,
)

/** How far apart two songs are, before looking at where they could meet. */
private fun distance(a: ListedSong, b: ListedSong): Double {
    val x = a.song
    val y = b.song
    val gap = abs(ln((x.bpm / nearestTempo(x.bpm, y.bpm)).toDouble()))
    val tempo = when {
        x.steadyOut <= STEADY || y.steadyIn <= STEADY -> 3.0
        gap <= 0.08 -> gap * 20
        else -> 5 + min(gap * 5, 2.0)
    }
    val steps = (x.key - y.key).mod(12).let { min(it, 12 - it) }
    val key = when {
        x.major == y.major && steps == 0 -> 0.0
        x.major == y.major && steps == 1 -> 0.4
        x.major == y.major && steps == 2 -> 2.0
        x.major != y.major && steps == 0 -> 0.5
        x.major != y.major && steps == 1 -> 1.5
        else -> 3.5
    }
    return tempo + key + if (a.artist == b.artist) 1.5 else 0.0
}

/** For each song, how many of the closest ones are looked at in detail. */
private const val CLOSE = 8

/**
 * The order in which each song mixes best into the next one. Takes a few seconds for long lists:
 * [check] is called all along, and may throw to stop.
 */
fun mixOrder(songs: List<ListedSong>, wanted: MixChoice, check: () -> Unit = {}): List<Int> {
    val n = songs.size
    if (n < 3) return songs.indices.toList()
    val choice = if (wanted.style == MixStyle.Off) MixChoice() else wanted
    val costs = Array(n) { i ->
        val far = DoubleArray(n) { distance(songs[i], songs[it]) }
        val row = DoubleArray(n) { far[it] + 4 }
        for (j in songs.indices.filter { it != i }.sortedBy { far[it] }.take(CLOSE)) {
            check()
            val voices = Voices(songs[i].voices.outEnds, songs[j].voices.inStarts)
            row[j] = far[j] + min(weigh(songs[i].song, songs[j].song, voices, choice)?.first ?: 12.0, 12.0)
        }
        row
    }

    // From a few starting points, always on to the closest song left. The best one is then improved.
    val path = (0 until n step (n + 11) / 12).map { start ->
        check()
        val used = BooleanArray(n).also { it[start] = true }
        val path = IntArray(n).also { it[0] = start }
        for (k in 1 until n) {
            val row = costs[path[k - 1]]
            var next = -1
            for (j in 0 until n) if (!used[j] && (next < 0 || row[j] < row[next])) next = j
            used[next] = true
            path[k] = next
        }
        path
    }.minBy { p -> (1 until n).sumOf { costs[p[it - 1]][p[it]] } }

    // Moves stretches of songs to wherever they fit better, as long as something gets better.
    fun edge(i: Int, j: Int) = if (i < 0 || j >= n) 0.0 else costs[path[i]][path[j]]
    for (round in 0 until 40) {
        var better = false
        for (size in 1..min(n / 2, 24)) {
            check()
            for (i in 0..n - size) {
                val last = i + size - 1
                val gain = edge(i - 1, i) + edge(last, last + 1) - if (i > 0 && last + 1 < n) costs[path[i - 1]][path[last + 1]] else 0.0
                var most = 1e-6
                var spot = -1
                // Between `k - 1` and `k`.
                for (k in 0..n) {
                    if (k in i..last + 1) continue
                    val before = if (k > 0) costs[path[k - 1]][path[i]] else 0.0
                    val after = if (k < n) costs[path[last]][path[k]] else 0.0
                    val saved = gain - (before + after - if (k in 1 until n) costs[path[k - 1]][path[k]] else 0.0)
                    if (saved > most) {
                        most = saved
                        spot = k
                    }
                }
                if (spot >= 0) {
                    val moved = path.copyOfRange(i, last + 1)
                    if (spot < i) {
                        path.copyInto(path, spot + size, spot, i)
                        moved.copyInto(path, spot)
                    } else {
                        path.copyInto(path, i, last + 1, spot)
                        moved.copyInto(path, spot - size)
                    }
                    better = true
                }
            }
        }
        if (!better) break
    }
    return path.toList()
}

// ─── Render ─────────────────────────────────────────────────────────────────

/** Reads between frames (Catmull-Rom), into [l] and [r]. */
private class Reader(private val pcm: ShortArray) {
    private val frames = pcm.size / 2
    var l = 0f
    var r = 0f

    private fun get(i: Int, c: Int): Float = if (i in 0 until frames) pcm[2 * i + c] * (1f / 32768f) else 0f

    private fun between(i: Int, t: Float, c: Int): Float {
        val p = get(max(i - 1, 0), c)
        val q = get(i, c)
        val r = get(i + 1, c)
        val s = get(i + 2, c)
        return 0.5f * (2 * q + (r - p) * t + (2 * p - 5 * q + 4 * r - s) * t * t + (3 * q - p - 3 * r + s) * t * t * t)
    }

    fun to(pos: Double) {
        if (pos < 0) {
            l = 0f
            r = 0f
            return
        }
        val i = pos.toInt()
        val t = (pos - i).toFloat()
        if (t == 0f) {
            l = get(i, 0)
            r = get(i, 1)
        } else {
            l = between(i, t, 0)
            r = between(i, t, 1)
        }
    }
}

/**
 * Compares the real beats of both songs where they meet, and moves the second one if it would fall
 * beside, on the off-beat for example. [a] starts at [MixPlan.out], [b] at its very beginning.
 */
fun tighten(a: ShortArray, b: ShortArray, rate: Int, plan: MixPlan): MixPlan {
    if (plan.mix.volume == MixVolume.Cut || (plan.style != MixStyle.Blend && plan.style != MixStyle.Rise)) return plan
    val len = (plan.len * rate).toInt()
    val reader = Reader(b)
    val side = ShortArray(len * 2)
    for (i in 0 until len) {
        reader.to(plan.bIn * rate + i * plan.ratio)
        side[2 * i] = (reader.l * 32767).toInt().coerceIn(-32768, 32767).toShort()
        side[2 * i + 1] = (reader.r * 32767).toInt().coerceIn(-32768, 32767).toShort()
    }
    fun envelope(pcm: ShortArray, frames: Int): FloatArray {
        val (all, low) = onsets(LowSound(rate).apply { add(pcm, frames) }.toArray())
        return FloatArray(all.size) { all[it] + low[it] - 2f }
    }
    val x = envelope(a, min(len, a.size / 2))
    val y = envelope(side, len)
    val norm = max(sqrt(x.fold(0f) { s, v -> s + v * v } * y.fold(0f) { s, v -> s + v * v }), 1e-6f)
    fun like(lag: Int): Float {
        var s = 0f
        for (i in x.indices) s += x[i] * y.getOrElse(i + lag) { 0f }
        return s / norm
    }
    val half = (plan.beat * ENV_RATE / 2).toInt()
    val best = (-half..half).maxBy { like(it) }
    val lag = best / ENV_RATE
    val likeness = like(best)
    return if (likeness > 0.25f && likeness > like(0) * 1.3f && plan.bIn + lag > 0) {
        plan.copy(bIn = plan.bIn + lag * plan.ratio)
    } else {
        plan
    }
}

/** Second-order filter, run twice for a steep slope. */
private class Filter(private val rate: Int) {
    private var b0 = 1f
    private var b1 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private val z = FloatArray(8)
    var l = 0f
    var r = 0f

    /** Keeps what is above [hz], or below when [low]. */
    fun tune(hz: Float, low: Boolean) {
        val w = 2 * PI * hz.coerceIn(10f, 18_000f) / rate
        val c = cos(w)
        val alpha = sin(w) / (2 * 0.7071)
        val a0 = 1 + alpha
        b0 = ((if (low) 1 - c else 1 + c) / 2 / a0).toFloat()
        b1 = ((if (low) 1 - c else -(1 + c)) / a0).toFloat()
        a1 = (-2 * c / a0).toFloat()
        a2 = ((1 - alpha) / a0).toFloat()
    }

    private fun stage(x: Float, i: Int): Float {
        val y = b0 * x + z[i]
        z[i] = b1 * x - a1 * y + z[i + 1]
        z[i + 1] = b0 * x - a2 * y
        return y
    }

    fun run(inL: Float, inR: Float) {
        l = stage(stage(inL, 0), 2)
        r = stage(stage(inR, 4), 6)
    }
}

private fun ease(v: Double): Float {
    val x = v.coerceIn(0.0, 1.0).toFloat()
    return x * x * (3 - 2 * x)
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/** The two songs together, ready to be played in place of the end of the first one. */
class Passage(
    val rate: Int,
    /** Frame of the first song where it starts. */
    val out: Long,
    val pcm: ShortArray,
    /** From this frame on, the second song is the one being listened to. */
    val lead: Int,
    /** Position in the second song (frames) every [MARK] frames of the passage. */
    private val marks: DoubleArray,
    /** Frame of the second song that follows the passage. */
    val resume: Long,
) {
    val frames: Int get() = pcm.size / 2

    fun bAt(frame: Double): Double {
        val i = max(frame / MARK, 0.0)
        val k = min(i.toInt(), marks.size - 2)
        return max(marks[k] + (marks[k + 1] - marks[k]) * (i - k), 0.0)
    }

    companion object {
        const val MARK = 1024
    }
}

/**
 * [a] starts at the frame [out], [b] at its very beginning. The passage runs for at least [minFrames],
 * the second song going on alone at the end.
 */
fun renderMix(a: ShortArray, b: ShortArray, rate: Int, plan: MixPlan, minFrames: Int): Passage {
    val r = rate.toDouble()
    val len = (plan.len * r).roundToInt()
    val settle = (plan.settle * r).toInt()
    val total = max((plan.total * r).toInt(), max(len + settle, minFrames))
    val half = len / 2
    val beat = plan.beat * r
    val mix = plan.mix
    val beats = plan.beats
    val pcm = ShortArray(total * 2)
    val marks = DoubleArray((total + Passage.MARK - 1) / Passage.MARK + 2)
    // Without bass, then through the effect: one of each per song.
    val thin = Array(2) { Filter(rate).apply { tune(200f, false) } }
    val swept = Array(2) { Filter(rate) }
    val lowPass = mix.effect == MixEffect.LowPass
    val sweeps = lowPass || mix.effect == MixEffect.HighPass
    val echoes = mix.effect == MixEffect.Echo
    val thrown = (len * mix.throwAt).toInt()
    val delay = max((beat * 0.75).toInt(), 1)
    val echo = FloatArray(if (echoes) delay * 2 else 2)
    val shape = MixShape()
    val left = FloatArray(2)
    val right = FloatArray(2)
    val reader = Reader(b)
    var pos = plan.bIn * r
    // No need to guess between frames when the speed does not change.
    if (plan.ratio == 1.0) pos = pos.roundToLong().toDouble()

    for (n in 0 until total) {
        if (n % Passage.MARK == 0) marks[n / Passage.MARK] = pos
        val x = n.toDouble() / len
        val within = n < len && 2 * n + 1 < a.size
        val al = if (within) a[2 * n] * (1f / 32768f) else 0f
        val ar = if (within) a[2 * n + 1] * (1f / 32768f) else 0f
        reader.to(pos)

        if (n < len) {
            mix.shape(x, beats, shape)
            if (mix.volume == MixVolume.Cut) {
                // Too quick to be heard as a fade, slow enough not to click.
                val cut = ease((n - half) / (r * 0.012) + 1)
                shape.volume[0] = 1 - cut
                shape.volume[1] = cut
            }
        } else {
            shape.volume[0] = 0f
            shape.volume[1] = 1f
            shape.bass.fill(1f)
            shape.effect.fill(0f)
        }
        left[0] = al
        right[0] = ar
        left[1] = reader.l
        right[1] = reader.r
        for (i in 0..1) {
            val bare = thin[i]
            bare.run(left[i], right[i])
            left[i] = lerp(bare.l, left[i], shape.bass[i])
            right[i] = lerp(bare.r, right[i], shape.bass[i])
            if (sweeps && n < len) {
                val f = swept[i]
                if (n % 32 == 0) {
                    val rest = if (lowPass) 18_000f else 20f
                    val full = if (lowPass) 350f else if (i == 0) 900f else 1800f
                    f.tune(rest * (full / rest).pow(shape.effect[i]), lowPass)
                }
                val wet = ease(shape.effect[i] / 0.08)
                f.run(left[i], right[i])
                left[i] = lerp(left[i], f.l, wet)
                right[i] = lerp(right[i], f.r, wet)
            }
        }
        // Two songs at full volume are louder than one.
        val ga = shape.volume[0]
        val gb = shape.volume[1]
        val trim = 1 / max(sqrt(ga * ga + gb * gb), 1f)
        var l = trim * (ga * left[0] + gb * left[1])
        var rr = trim * (ga * right[0] + gb * right[1])

        if (echoes) {
            // The last beats before the throw keep coming back, thinner and quieter.
            val slot = n % delay * 2
            val feed = if (n + delay >= thrown && n < thrown) ga else 0f
            val wet = if (n < thrown) 0f else 0.62f * (1 - ease((n - thrown - beat * 2) / (beat * 5)))
            l += echo[slot] * wet
            rr += echo[slot + 1] * wet
            echo[slot] = thin[0].l * feed + echo[slot] * 0.58f
            echo[slot + 1] = thin[0].r * feed + echo[slot + 1] * 0.58f
        }
        pcm[2 * n] = toShort(l)
        pcm[2 * n + 1] = toShort(rr)

        pos += if (n < len) {
            plan.ratio
        } else {
            plan.ratio + (1 - plan.ratio) * ease((n - len).toDouble() / max(settle, 1))
        }
    }
    marks[marks.size - 2] = pos
    marks[marks.size - 1] = pos + Passage.MARK
    return Passage(rate, (plan.out * r).roundToLong(), pcm, half, marks, max(pos.roundToLong(), 0))
}

/** Rounds off the rare peak instead of letting it crackle. */
private fun toShort(v: Float): Short {
    val x = if (abs(v) > 0.95f) sign(v) * (0.95f + 0.05f * tanh((abs(v) - 0.95f) / 0.05f)) else v
    return (x * 32768f).roundToInt().coerceIn(-32768, 32767).toShort()
}
