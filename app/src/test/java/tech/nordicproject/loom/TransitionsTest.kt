package tech.nordicproject.loom

import tech.nordicproject.loom.data.orderMoves
import tech.nordicproject.loom.data.arranged
import tech.nordicproject.loom.audio.mixOrder
import tech.nordicproject.loom.audio.ListedSong
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.nordicproject.loom.audio.LowSound
import tech.nordicproject.loom.audio.DETAIL_RATE
import tech.nordicproject.loom.audio.Mix
import tech.nordicproject.loom.audio.MixBass
import tech.nordicproject.loom.audio.MixChoice
import tech.nordicproject.loom.audio.MixEffect
import tech.nordicproject.loom.audio.MixStyle
import tech.nordicproject.loom.audio.MixVolume
import tech.nordicproject.loom.audio.STEADY
import tech.nordicproject.loom.audio.SongAnalysis
import tech.nordicproject.loom.audio.Voices
import tech.nordicproject.loom.audio.analyze
import tech.nordicproject.loom.audio.planMix
import tech.nordicproject.loom.audio.renderMix
import tech.nordicproject.loom.audio.tighten
import tech.nordicproject.loom.data.MixSettings
import tech.nordicproject.loom.data.MixSource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

private const val RATE = 44_100
private val A_MINOR = doubleArrayOf(220.0, 261.63, 329.63)

/** Kick on each beat (louder on the first), hats between, and a chord. */
fun fakeSong(bpm: Double, secs: Double, leadIn: Double, chord: DoubleArray = A_MINOR, rate: Int = RATE): ShortArray {
    val beat = 60 / bpm
    val noise = java.util.Random(1)
    val pcm = ShortArray((secs * rate).toInt() * 2)
    for (i in 0 until pcm.size / 2) {
        val t = i.toDouble() / rate - leadIn
        if (t < 0 || t > secs - leadIn - 1) continue
        val k = floor(t / beat)
        val since = t - k * beat
        val kick = (if (k.toLong() % 4 == 0L) 0.75 else 0.45) * exp(-since * 18) * sin(2 * PI * 60 * since)
        val half = t / beat + 0.5
        val hat = 0.1 * exp(-(half - floor(half)) * beat * 60) * (noise.nextDouble() - 0.5)
        val v = ((kick + hat + chord.sumOf { 0.04 * sin(2 * PI * it * t) }) * 32767).toInt().toShort()
        pcm[2 * i] = v
        pcm[2 * i + 1] = v
    }
    return pcm
}

private fun hear(pcm: ShortArray, rate: Int = RATE) = analyze(LowSound(rate).apply { add(pcm, pcm.size / 2) }.toArray())

private fun offGrid(t: Double, bpm: Double, origin: Double, beats: Int): Double {
    val n = (t - origin) * bpm / 60 / beats
    return abs(n - round(n)) * beats * 60 / bpm
}

private fun ShortArray.from(frame: Long) = copyOfRange((frame * 2).toInt(), size)

class TransitionsTest {
    @Test
    fun hearsTempoBarsAndKey() {
        for ((bpm, leadIn, rate) in listOf(Triple(92.0, 1.3, RATE), Triple(124.0, 0.4, 48_000), Triple(143.5, 2.0, RATE))) {
            val a = hear(fakeSong(bpm, 90.0, leadIn, rate = rate), rate)
            assertEquals(bpm, a.bpm.toDouble(), 0.06)
            assertTrue("bar in $bpm", offGrid(a.barIn, bpm, leadIn, 4) < 0.02)
            assertTrue("bar out $bpm", offGrid(a.barOut, bpm, leadIn, 4) < 0.03)
            assertTrue(a.steadyIn > STEADY && a.steadyOut > STEADY)
            assertEquals(leadIn, a.start, 0.15)
            assertEquals(89.0, a.end, 0.5)
            assertEquals("8A", a.camelot)
        }
    }

    @Test
    fun beatsOfBothSongsFallTogether() {
        val sa = fakeSong(120.0, 80.0, 0.5)
        val sb = fakeSong(125.0, 80.0, 1.1)
        val rough = planMix(hear(sa), hear(sb), Voices(), MixChoice())!!
        assertEquals(MixStyle.Blend to 8, rough.style to rough.bars)
        assertEquals(0.96, rough.ratio, 0.001)
        val p = tighten(sa.from(round(rough.out * RATE).toLong()), sb, RATE, rough)
        val m = renderMix(sa.from(round(p.out * RATE).toLong()), sb, RATE, p, 0)
        for (k in 0 until 32) {
            assertTrue(offGrid(p.out + k * p.beat, 120.0, 0.5, 1) < 0.03)
            assertTrue("beat $k", offGrid(m.bAt(k * p.beat * RATE) / RATE, 125.0, 1.1, 1) < 0.04)
        }
        // Enters as the first song, leaves as the second one at its own speed.
        for (i in 0 until 50) {
            assertEquals(sa[((m.out + i) * 2).toInt()].toDouble(), m.pcm[2 * i].toDouble(), 330.0)
            assertEquals(sb[((m.resume - 1 - i) * 2).toInt()].toDouble(), m.pcm[2 * (m.frames - 1 - i)].toDouble(), 1600.0)
        }
    }

    @Test
    fun anOffBeatIsPutBack() {
        val sa = fakeSong(120.0, 80.0, 0.5)
        val sb = fakeSong(120.0, 80.0, 0.5)
        val right = planMix(hear(sa), hear(sb), Voices(), MixChoice())!!
        val moved = tighten(sa.from(round(right.out * RATE).toLong()), sb, RATE, right.copy(bIn = right.bIn + 0.2))
        assertTrue("${moved.bIn} ${right.bIn}", offGrid(moved.bIn, 120.0, right.bIn, 1) < 0.02)
    }

    @Test
    fun everyStyleKeepsTheLevelAndLandsRight() {
        val s = fakeSong(100.0, 70.0, 0.0)
        val a = hear(s)
        fun level(x: ShortArray, from: Int, to: Int): Double {
            var sum = 0.0
            for (i in from until to) sum += (x[2 * i] / 32768.0).let { it * it }
            return sqrt(sum / (to - from))
        }
        val usual = level(s, RATE * 10, RATE * 30)
        for (style in listOf(MixStyle.Fade, MixStyle.Blend, MixStyle.Rise, MixStyle.Echo)) {
            val p = planMix(a, a, Voices(), MixChoice(style, 4))!!
            val long = ((p.len + 3) * RATE).toInt()
            val m = renderMix(s.from(round(p.out * RATE).toLong()), s, RATE, p, long)
            assertEquals(long, m.frames)
            val bar = (p.beat * 4 * RATE).toInt()
            for (k in 0 until long / bar) {
                val l = level(m.pcm, k * bar, (k + 1) * bar) / usual
                assertTrue("$style $l", l in 0.3..1.6)
            }
            for (i in 1..200) {
                assertEquals("$style", s[((m.resume - i) * 2).toInt()].toDouble(), m.pcm[2 * (long - i)].toDouble(), 660.0)
            }
        }
    }

    @Test
    fun volumeBassAndEffectCanBePickedApart() {
        val s = fakeSong(100.0, 70.0, 0.0)
        val a = hear(s)
        assertEquals(70.0 * DETAIL_RATE, a.detail.length.toDouble(), 2.0)
        assertTrue((0 until a.detail.length).maxOf { a.detailAt(it) } == 1f)
        for (volume in MixVolume.entries) for (bass in MixBass.entries) for (effect in MixEffect.entries) {
            val choice = MixChoice(MixStyle.Auto, 2, volume, bass, effect)
            val p = planMix(a, a, Voices(), choice)!!
            assertEquals(Mix(volume, bass, effect), p.mix)
            val m = renderMix(s.from(round(p.out * RATE).toLong()), s, RATE, p, 0)
            // Starts as the first song and ends as the second, whatever was picked.
            for (i in 0 until 40) {
                assertEquals("$choice", s[((m.out + i) * 2).toInt()].toDouble(), m.pcm[2 * i].toDouble(), 1000.0)
                assertEquals("$choice", s[((m.resume - 1 - i) * 2).toInt()].toDouble(), m.pcm[2 * (m.frames - 1 - i)].toDouble(), 1000.0)
            }
        }
        // Choices saved before these existed are still read.
        assertEquals(MixChoice(MixStyle.Rise, 4), Json.decodeFromString<MixChoice>("""{"style":"Rise","bars":4}"""))
    }

    @Test
    fun leavesRoomForTheVoicesAndPicksWhatFits() {
        val base = SongAnalysis(
            seconds = 200.0, bpm = 120f, steadyIn = 4f, steadyOut = 4f,
            barIn = 0.0, barOut = 160.0, start = 0.0, end = 198.0, key = 8, major = false,
        )
        fun p(b: SongAnalysis, outEnds: Double? = null, inStarts: Double? = null) =
            planMix(base, b, Voices(outEnds, inStarts), MixChoice())!!
        // Nobody sings over anybody: long blend. Less and less room: shorter, then a clean cut.
        assertEquals(8, p(base, 180.0, 16.0).bars)
        assertEquals(4, p(base, 192.0, 4.0).bars)
        assertEquals(MixStyle.Echo, p(base, 198.0, 0.0).style)
        assertEquals(MixStyle.Rise, p(base.copy(key = 2)).style)
        p(base.copy(bpm = 95f)).let { assertEquals(MixStyle.Echo to 1.0, it.style to it.ratio) }
        assertEquals(120.0 / 122, p(base.copy(bpm = 61f)).ratio, 1e-4)
        assertEquals(MixStyle.Fade, planMix(base.copy(steadyOut = 1f), base, Voices(), MixChoice())!!.style)
        assertNull(planMix(base, base, Voices(), MixChoice(MixStyle.Off)))
    }

    @Test
    fun automaticStaysWhereThereIsSound() {
        fun song(vararg parts: Pair<Int, Int>) = SongAnalysis(
            seconds = parts.sumOf { it.first }.toDouble(), bpm = 120f, steadyIn = 4f, steadyOut = 4f,
            start = 0.0, end = parts.sumOf { it.first }.toDouble(), key = 8, major = false,
            wave = parts.flatMap { (secs, level) -> List(secs * 10) { level } },
        )
        val full = song(200 to 200)
        // A long ending without sound: the next song is there before it. In full swing to the end: nothing is lost.
        planMix(song(180 to 200, 20 to 5), full, Voices(), MixChoice())!!.let { assertTrue(it.out <= 176 && it.out + it.len in 180.0..192.0) }
        planMix(full, full, Voices(), MixChoice())!!.let { assertEquals(200.0 to 0.0, it.out + it.len to it.bIn) }
        // A silent beginning is jumped over, but never too far into the song.
        assertTrue(planMix(full, song(12 to 5, 190 to 200), Voices(), MixChoice())!!.let { it.bIn + it.len * it.ratio } >= 12)
        assertTrue(planMix(full, song(40 to 110, 160 to 200), Voices(), MixChoice())!!.bIn <= 18)
    }

    @Test
    fun orderPutsSongsThatMixWellSideBySide() {
        // Two families, shuffled: 120 BPM around 8A, 95 BPM around 2A.
        val all = listOf(120f to 8, 95f to 2, 121f to 9, 96f to 3, 119f to 7, 94f to 1, 122f to 10).map { (bpm, key) ->
            SongAnalysis(seconds = 200.0, bpm = bpm, steadyIn = 4f, steadyOut = 4f, end = 200.0, key = key, major = false, wave = List(2000) { 200 })
        }
        val order = mixOrder(all.mapIndexed { i, s -> ListedSong(s, Voices(), "$i") }, MixChoice())
        assertEquals(all.indices.toList(), order.sorted())
        val (same, other) = order.zipWithNext().partition { (a, b) -> (all[a].bpm > 110) == (all[b].bpm > 110) }
        assertEquals("$order", 1, other.size)
        assertTrue("$order", same.all { (a, b) -> kotlin.math.abs(all[a].key - all[b].key) == 1 })
    }

    @Test
    fun ordersAreReachedWithFewMoves() {
        fun keys(s: String) = s.map { it.toString() }
        for ((from, to, most) in listOf(
            Triple("abcdef", "bcdefa", 1), Triple("abcdef", "fabcde", 1), Triple("abcdef", "acbdfe", 2), Triple("abcdef", "fedcba", 5), Triple("ab", "ab", 0),
        )) {
            val now = keys(from).toMutableList()
            val moves = orderMoves(now, keys(to))
            assertEquals(most, moves.size)
            for ((a, b) in moves) now.add(b, now.removeAt(a))
            assertEquals(keys(to), now)
        }
        assertEquals(keys("xcba"), keys("xabc").arranged(keys("cba"), newFirst = true) { it })
        assertEquals(keys("abcx"), keys("xcba").arranged(keys("abc"), newFirst = false) { it })
    }

    @Test
    fun aPairKeepsItsOwnChoiceOverTheList() {
        val blend = MixChoice(MixStyle.Blend)
        val echo = MixChoice(MixStyle.Echo, 2)
        val s = MixSettings().with("liked", MixSource(true, blend)).with("liked", "a", "b", echo)
        assertEquals(echo to blend, s.choice("liked", "a", "b") to s.choice("liked", "b", "a"))
        assertEquals(MixChoice(), s.choice("other", "a", "b"))
        assertEquals(blend, s.with("liked", "a", "b", null).choice("liked", "a", "b"))
    }
}
