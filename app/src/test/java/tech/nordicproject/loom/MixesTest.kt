package tech.nordicproject.loom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.data.DISCOVERY
import tech.nordicproject.loom.data.Radio
import tech.nordicproject.loom.data.Taste
import tech.nordicproject.loom.data.TasteLog
import tech.nordicproject.loom.data.artistKey
import tech.nordicproject.loom.data.queueContinuation
import tech.nordicproject.loom.data.songKey

class MixesTest {
    private fun t(title: String, artist: String) = ApiTrack("$artist-$title", title, listOf(artist), durationMs = 200_000)

    private val history = List(40) { t("h${it % 15}", "Artist${it % 6}") }
    private val liked = List(20) { t("l$it", "Artist${it % 9}") }
    private val playlists = List(30) { t("p$it", "Artist${it % 12}") }

    private fun taste(log: TasteLog = TasteLog()) = Taste(history, liked, playlists, emptyList(), emptyList(), log)

    private fun radios(seeds: List<ApiTrack>) =
        seeds.mapIndexed { s, seed -> Radio(seed, List(40) { t("r$s-$it", "New$s-${it % 20}") }) }

    private fun daily(taste: Taste, day: Long) = taste.build(radios(taste.seeds(day)), day)

    @Test
    fun sameSongFromTwoSourcesIsOneSong() {
        assertEquals(songKey(t("Dedans (feat. X)", "L2B")), songKey(t("Dedans", "l2b")))
        assertEquals(songKey(t("Run - Radio Edit", "Rim'K")), songKey(t("Run", "Rim’K")))
        assertEquals(songKey(t("Petit matin", "A & Tiakola")), songKey(t("Petit matin", "A")))
        assertNotEquals(songKey(t("(Intro)", "A")), songKey(t("(Outro)", "A")))
    }

    @Test
    fun mixesAreVariedAndStableForTheDay() {
        val a = daily(taste(), 7)
        assertEquals(a, daily(taste(), 7))
        assertEquals(5, a.mixes.size)
        assertEquals(DISCOVERY, a.mixes.last().title)
        val all = a.mixes.flatMap { m -> m.tracks.map(::songKey) }
        assertEquals("no song is in two mixes", all.size, all.toSet().size)
        a.mixes.forEach { m ->
            m.tracks.zipWithNext { x, y -> assertNotEquals(artistKey(x), artistKey(y)) }
        }
    }

    @Test
    fun mixesBlendKnownSongsWithDiscoveries() {
        val taste = taste()
        val mixes = daily(taste, 3).mixes
        val first = mixes.first()
        assertTrue(first.tracks.count(taste::knows) in 3..first.tracks.size / 2)
        assertEquals(first.title, first.tracks.first().artists.first())
        assertTrue(mixes.last().tracks.none(taste::knowsArtist))
    }

    @Test
    fun skippedSongsDisappear() {
        val bad = t("r0-0", "New0-0")
        var log = TasteLog()
        repeat(3) { log = log.note(bad, skipped = true) }
        val taste = taste(log)
        val daily = daily(taste, 1)
        assertTrue(daily.mixes.none { m -> m.tracks.any { it.id == bad.id } })
        assertTrue(taste.quickPicks(daily.fresh, emptyList(), 1, 200).none { it.track.id == bad.id })
        assertTrue(queueContinuation(listOf(bad, liked[0]), listOf(liked[0]), log).isEmpty())
    }

    @Test
    fun quickPicksMixReasonsAndChangeWithTheSeed() {
        val taste = taste()
        val fresh = daily(taste, 1).fresh
        val picks = taste.quickPicks(fresh, emptyList(), 1, 12)
        assertEquals(12, picks.size)
        assertTrue(picks.map { it.why }.toSet().size >= 3)
        assertTrue("the last song played is never suggested", picks.none { it.track.id == history[0].id })
        assertNotEquals(picks, taste.quickPicks(fresh, emptyList(), 2, 12))
    }

    @Test
    fun anEmptyLibraryGivesSuggestionsOnly() {
        val taste = Taste(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), TasteLog())
        assertTrue(taste.seeds(1).isEmpty() && taste.buildOffline(1).isEmpty())
        assertEquals(2, taste.quickPicks(emptyList(), listOf(t("a", "A"), t("b", "B")), 1, 12).size)
        assertTrue(taste().buildOffline(1).isNotEmpty())
    }
}
