package tech.nordicproject.loom.data

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.serialization.Serializable

/**
 * Taste engine: quick picks and daily mixes. Same rules as desktop (src/mixes.rs) and the PWA
 * (src/mixes.ts).
 *
 * The listener's own library (history, likes, playlists, monthly top) and a small local log of
 * full plays and skips give every artist and song a weight. Each mix then starts from one artist
 * the listener loves: the YouTube Music radio of one of their songs brings discoveries, and songs
 * they already know from the same circle are woven in between.
 */
private const val DAY_MS = 86_400_000L
private const val MIX_LEN = 30
private const val MIX_MIN = 8
private const val DISCOVERY_LEN = 25
private const val RADIO_SEEDS = 8
private const val MAX_ARTIST_MIXES = 4
private const val MAX_LOGGED_SONGS = 800
const val DISCOVERY = "Discovery"

fun mixDay(): Long = System.currentTimeMillis() / DAY_MS

// ─── Identity ───────────────────────────────────────────────────────────────

private fun norm(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

private val JOINED = Regex(", | & ")

/** The catalogue sometimes joins names ("A, B & C"): the first one owns the song. */
private fun firstName(raw: String) = raw.split(JOINED, 2).first()

private fun mainName(t: ApiTrack) = firstName(t.artists.firstOrNull().orEmpty())

fun artistKey(t: ApiTrack): String = norm(mainName(t))

/** Same song across sources: "Title (feat. X)" and "Title - Radio Edit" share one key. */
fun songKey(t: ApiTrack): String {
    val title = t.title.lowercase()
    val cut = listOf("(", "[", " - ", " feat", " ft.").map { title.indexOf(it) }.filter { it > 0 }.minOrNull()
    val base = norm(title.take(cut ?: title.length)).ifEmpty { norm(title) }
    return "$base|${artistKey(t)}"
}

private val ALTERED = listOf(
    "sped up", "speed up", "slowed", "nightcore", "karaoke", "8d audio", "instrumental", "reverb", "cover)",
    "remix", "1 hour",
)

/** Altered versions and non-songs that radios sometimes return. */
private fun isFiller(t: ApiTrack): Boolean {
    val title = t.title.lowercase()
    return ALTERED.any { it in title } || (t.durationMs > 0 && t.durationMs !in 60_000L..600_000L)
}

// ─── Saved state ────────────────────────────────────────────────────────────

@Serializable
data class SongLog(val track: ApiTrack, val plays: Int = 0, val skips: Int = 0, val last: Long = 0)

/** Full plays and skips on this phone. */
@Serializable
data class TasteLog(val songs: Map<String, SongLog> = emptyMap()) {
    fun note(track: ApiTrack, skipped: Boolean, now: Long = System.currentTimeMillis()): TasteLog {
        val key = songKey(track)
        val old = songs[key] ?: SongLog(track)
        val song = old.copy(
            plays = old.plays + if (skipped) 0 else 1,
            skips = old.skips + if (skipped) 1 else 0,
            last = now,
        )
        val next = songs + (key to song)
        return TasteLog(if (next.size > MAX_LOGGED_SONGS) next - next.minBy { it.value.last }.key else next)
    }

    fun disliked(key: String): Boolean = songs[key]?.let { it.skips >= 2 && it.skips > it.plays * 2 } == true
}

@Serializable
data class DailyMix(val number: Int, val title: String, val blurb: String, val tracks: List<ApiTrack>) {
    val name: String get() = if (title == DISCOVERY) title else "$title mix"

    /** Some sources give no duration: those songs count as average ones. */
    val minutes: Long
        get() {
            val known = tracks.filter { it.durationMs > 0 }
            return if (known.isEmpty()) 0 else known.sumOf { it.durationMs } / known.size * tracks.size / 60_000
        }
}

/** A song the listener has not played, with the artist that led to it. */
@Serializable
data class FreshTrack(val track: ApiTrack, val because: String)

@Serializable
data class DailyMusic(
    val day: Long = 0,
    val mixes: List<DailyMix> = emptyList(),
    val fresh: List<FreshTrack> = emptyList(),
    val topArtists: List<ApiWrappedTopArtist> = emptyList(),
    val topTracks: List<ApiWrappedTopTrack> = emptyList(),
)

data class QuickPick(val track: ApiTrack, val why: String)

data class Radio(val seed: ApiTrack, val tracks: List<ApiTrack>)

// ─── Taste ──────────────────────────────────────────────────────────────────

/** Weighted shuffle: heavier items tend to come first without always being the same ones. */
private fun <T> Random.shuffleBy(items: List<T>, weight: (T) -> Double): List<T> =
    items.map { it to -ln(max(nextDouble(), 1e-6)) / max(weight(it), 0.01) }.sortedBy { it.second }.map { it.first }

/** Everything known about the listener, weighted. */
class Taste(
    /** Newest first, repeats kept: they show what is on repeat. */
    history: List<ApiTrack>,
    liked: List<ApiTrack>,
    playlists: List<ApiTrack>,
    topArtists: List<ApiWrappedTopArtist>,
    topTracks: List<ApiWrappedTopTrack>,
    private val log: TasteLog,
) {
    private class Song(var track: ApiTrack) {
        var score = 0.0
        var plays = 0L
        var liked = false
        var recent = false
    }

    private class Artist(var name: String) {
        var score = 0.0
    }

    private val songs = LinkedHashMap<String, Song>()
    private val artists = LinkedHashMap<String, Artist>()
    private val lastPlayed = history.take(3).map(::songKey).toSet()
    private val byScore = compareByDescending<Song> { it.score }.thenBy { it.track.id }

    init {
        history.forEachIndexed { i, t ->
            add(t, 3.0 * 0.98.pow(i)).apply {
                plays += 1
                recent = true
            }
        }
        liked.forEach { add(it, 2.0).liked = true }
        playlists.forEach { add(it, 0.8) }
        val now = System.currentTimeMillis()
        log.songs.values.forEach { s ->
            val age = max(0L, now - s.last).toDouble() / DAY_MS
            add(s.track, (s.plays - s.skips * 1.5) * 0.5.pow(age / 21) * 2).apply {
                // The server history already holds some of these plays.
                plays = max(plays, s.plays.toLong())
                recent = recent || age < 14
            }
        }
        val byId = songs.values.associateBy { it.track.id }
        topTracks.forEach { top ->
            byId[top.trackId]?.apply {
                plays = max(plays, top.plays)
                score += sqrt(top.plays.toDouble()) * 1.5
            }
        }
        val most = max(1L, topArtists.maxOfOrNull { it.plays } ?: 1L)
        topArtists.forEach { addArtist(it.name, 14.0 * it.plays / most) }
    }

    private fun addArtist(raw: String, weight: Double) {
        val key = norm(firstName(raw))
        if (key.isEmpty() || key == "unknownartist" || key == "youtubemusic") return
        val artist = artists.getOrPut(key) { Artist(raw) }
        if (raw.length < artist.name.length) artist.name = raw
        artist.score += weight
    }

    private fun add(t: ApiTrack, weight: Double): Song {
        addArtist(t.artists.firstOrNull().orEmpty(), weight)
        val song = songs.getOrPut(songKey(t)) { Song(t) }
        song.score += weight
        // Keep the richest copy.
        val richer = (song.track.coverUrl == null && t.coverUrl != null) ||
            (song.track.durationMs <= 0 && t.durationMs > 0)
        if (richer) song.track = t
        return song
    }

    fun knows(t: ApiTrack) = songKey(t) in songs
    fun knowsArtist(t: ApiTrack) = artistKey(t) in artists
    private fun nameOf(t: ApiTrack) = artists[artistKey(t)]?.name ?: mainName(t)

    /**
     * One song for each of the artists that will anchor today's mixes. The two favourites are
     * always there, the others rotate from day to day.
     */
    fun seeds(day: Long): List<ApiTrack> {
        val random = Random(day)
        val ranked = artists.entries.filter { it.value.score > 0 }
            .sortedWith(compareByDescending<Map.Entry<String, Artist>> { it.value.score }.thenBy { it.key })
            .take(18)
        return (ranked.take(2) + random.shuffleBy(ranked.drop(2)) { it.value.score }).mapNotNull { (key, _) ->
            val own = songs.values.filter { it.score > 0 && artistKey(it.track) == key }.sortedWith(byScore).take(4)
            random.shuffleBy(own) { it.score }.firstOrNull()?.track
        }.take(RADIO_SEEDS)
    }

    fun build(
        all: List<Radio>,
        day: Long,
        topArtists: List<ApiWrappedTopArtist> = emptyList(),
        topTracks: List<ApiWrappedTopTrack> = emptyList(),
    ): DailyMusic {
        val random = Random(day xor 0x5EED)
        val radios = all
            .map { r -> r.copy(tracks = r.tracks.filter { !isFiller(it) && !log.disliked(songKey(it)) }) }
            .filter { it.tracks.isNotEmpty() }
        val circles = radios.map { r -> r.tracks.map(::artistKey).toSet() + artistKey(r.seed) }

        // Radios of neighbouring artists return the same names: keep the ones that differ.
        val chosen = mutableListOf<Int>()
        for (limit in listOf(0.35, 0.6, 1.1)) {
            for (i in radios.indices) {
                if (chosen.size == MAX_ARTIST_MIXES || i in chosen) continue
                val near = chosen.any { j ->
                    val common = circles[i].count { it in circles[j] }
                    common.toDouble() / min(circles[i].size, circles[j].size) >= limit
                }
                if (!near) chosen += i
            }
        }

        // Every mix opens with its own seed: the others may not take it.
        val used = chosen.map { songKey(radios[it].seed) }.toMutableSet()
        val mixes = mutableListOf<DailyMix>()
        for (i in chosen) {
            val seed = radios[i].seed
            used -= songKey(seed)
            val anchor = artistKey(seed)
            val known = songs.values.filter { it.score > 0 && artistKey(it.track) in circles[i] }.sortedWith(byScore)
            val familiar = random.shuffleBy(known) { it.score * if (artistKey(it.track) == anchor) 1.6 else 1.0 }
            val tracks = weave(
                listOf(seed) + familiar.map { it.track },
                radios[i].tracks.filterNot(::knows),
                3,
                used,
            )
            if (tracks.size < MIX_MIN) continue
            mixes += DailyMix(mixes.size + 1, nameOf(seed), blurb(tracks, anchor), tracks)
        }

        // Songs by artists absent from the library, one each, taken from every radio in turn.
        var fresh = mutableListOf<FreshTrack>()
        val names = mutableSetOf<String>()
        for (k in 0 until (radios.maxOfOrNull { it.tracks.size } ?: 0)) {
            for (r in radios) {
                val t = r.tracks.getOrNull(k) ?: continue
                if (!knows(t) && !knowsArtist(t) && songKey(t) !in used && names.add(artistKey(t))) {
                    fresh += FreshTrack(t, nameOf(r.seed))
                }
            }
        }
        // Artists already heard in today's other mixes come last.
        val heard = mixes.flatMap { m -> m.tracks.map(::artistKey) }.toSet()
        fresh = fresh.sortedBy { artistKey(it.track) in heard }.toMutableList()
        if (fresh.size >= MIX_MIN) {
            val tracks = fresh.take(DISCOVERY_LEN).map { it.track }
            mixes += DailyMix(mixes.size + 1, DISCOVERY, "${tracks.size} artists you have never played", tracks)
        }
        // Quick picks also draw from new songs by artists the listener already knows.
        val have = fresh.map { songKey(it.track) }.toMutableSet()
        for (r in radios) {
            for (t in r.tracks.take(12)) {
                if (!knows(t) && have.add(songKey(t))) fresh += FreshTrack(t, nameOf(r.seed))
            }
        }
        return DailyMusic(day, mixes, fresh, topArtists, topTracks)
    }

    /** Offline fallback: the library alone, split so that an artist stays in a single mix. */
    fun buildOffline(day: Long): List<DailyMix> {
        val groups = songs.values.filter { it.score > 0 }.sortedWith(byScore).groupBy { artistKey(it.track) }.values
            .sortedByDescending { g -> g.sumOf { it.score } }
            .map { it.take(6) }
        val count = minOf(groups.sumOf { it.size } / MIX_MIN, groups.size, MAX_ARTIST_MIXES)
        if (count == 0) return emptyList()
        val bins = List(count) { mutableListOf<ApiTrack>() }
        groups.forEach { g -> bins.minBy { it.size } += g.map { it.track } }
        val random = Random(day)
        val used = mutableSetOf<String>()
        val mixes = mutableListOf<DailyMix>()
        for (bin in bins) {
            val tracks = weave(listOf(bin.first()) + bin.shuffled(random), emptyList(), 6, used)
            if (tracks.size < 4) continue
            mixes += DailyMix(mixes.size + 1, nameOf(bin.first()), blurb(tracks, artistKey(bin.first())), tracks)
        }
        return mixes
    }

    /**
     * Songs for right now: new finds, what is on repeat and forgotten favourites, each with the
     * reason it is there. Another [seed] gives another set.
     */
    fun quickPicks(fresh: List<FreshTrack>, suggestions: List<ApiTrack>, seed: Long, n: Int): List<QuickPick> {
        val random = Random(seed)
        fun ok(key: String) = key !in lastPlayed && !log.disliked(key)
        val found = fresh.filter { ok(songKey(it.track)) && !knows(it.track) }.withIndex().toList()
        val known = songs.filter { (key, s) -> s.score > 0 && ok(key) }.values.sortedWith(byScore)
        val lanes = listOf(
            random.shuffleBy(found) { 2.0 - it.index.toDouble() / found.size }.map { (_, f) ->
                val own = artistKey(f.track) == norm(firstName(f.because))
                QuickPick(f.track, if (own) "More from ${f.because}" else "New, close to ${f.because}")
            },
            random.shuffleBy(known.filter { it.plays >= 3 }) { it.score }.map { QuickPick(it.track, "On repeat") },
            random.shuffleBy(known.filter { it.plays < 3 && !it.recent }) { it.score + if (it.liked) 0.5 else 0.0 }
                .map { QuickPick(it.track, if (it.liked) "Liked, not played lately" else "From your playlists") },
        ).map { ArrayDeque(it) }

        val out = mutableListOf<QuickPick>()
        val seen = mutableSetOf<String>()
        val perArtist = mutableMapOf<String, Int>()
        fun take(p: QuickPick): Boolean {
            val artist = artistKey(p.track)
            if ((perArtist[artist] ?: 0) >= 2 || !seen.add(songKey(p.track))) return false
            perArtist.merge(artist, 1, Int::plus)
            out += p
            return true
        }
        val pattern = listOf(0, 1, 2, 0, 2, 0, 1, 2)
        var step = 0
        while (out.size < n && lanes.any { it.isNotEmpty() }) {
            val lane = lanes[pattern[step++ % pattern.size]]
            while (lane.isNotEmpty() && !take(lane.removeFirst())) Unit
        }
        for (t in suggestions) {
            if (out.size >= n) break
            if (ok(songKey(t)) && !isFiller(t)) take(QuickPick(t, "Suggested for you"))
        }
        return out
    }
}

private fun blurb(tracks: List<ApiTrack>, anchor: String): String {
    val names = tracks.filter { artistKey(it) != anchor && it.artists.isNotEmpty() }.distinctBy(::artistKey).take(3)
    return if (names.isEmpty()) "Your favourites" else "With " + names.joinToString(", ", transform = ::mainName)
}

/** One known song, then two discoveries, never the same artist twice in a row. */
private fun weave(
    familiar: List<ApiTrack>,
    fresh: List<ApiTrack>,
    perArtist: Int,
    used: MutableSet<String>,
): List<ApiTrack> {
    val lanes = listOf(familiar.toMutableList(), fresh.toMutableList())
    val out = mutableListOf<ApiTrack>()
    val counts = mutableMapOf<String, Int>()
    fun next(first: Int): ApiTrack? {
        val last = out.lastOrNull()?.let(::artistKey)
        // Relax the "not twice in a row" rule only when nothing else is left.
        for (strict in listOf(true, false)) {
            for (lane in listOf(lanes[first], lanes[1 - first])) {
                val i = lane.indexOfFirst { t ->
                    val artist = artistKey(t)
                    (counts[artist] ?: 0) < perArtist && songKey(t) !in used && !(strict && last == artist)
                }
                if (i >= 0) return lane.removeAt(i)
            }
        }
        return null
    }
    while (out.size < MIX_LEN) {
        val t = next(if (out.size % 3 == 0) 0 else 1) ?: break
        used += songKey(t)
        counts.merge(artistKey(t), 1, Int::plus)
        out += t
    }
    return out
}

/** "Play mix" on the home page: every mix in turn. */
fun blendMixes(mixes: List<DailyMix>, len: Int): List<ApiTrack> =
    (0 until (mixes.maxOfOrNull { it.tracks.size } ?: 0))
        .flatMap { i -> mixes.mapNotNull { it.tracks.getOrNull(i) } }
        .take(len)

/** One line under the greeting. */
fun homeSubtitle(mixes: List<DailyMix>, recent: ApiTrack?): String {
    val names = mixes.filter { it.title != DISCOVERY }.map { it.title }.take(3)
    val lately = recent?.artists?.firstOrNull()
    return when {
        names.size > 1 -> "Built today around ${names.dropLast(1).joinToString(", ")} and ${names.last()}."
        names.size == 1 -> "Built today around ${names[0]}."
        lately != null -> "Tuned around $lately and your recent sessions."
        else -> "Search for a few songs you love and your mix takes shape here."
    }
}

/** What continues a queue: the radio of its last song without anything already queued. */
fun queueContinuation(radio: List<ApiTrack>, queue: List<ApiTrack>, log: TasteLog): List<ApiTrack> {
    val have = queue.map(::songKey).toMutableSet()
    return radio.filter { !isFiller(it) && !log.disliked(songKey(it)) && have.add(songKey(it)) }.take(15)
}
