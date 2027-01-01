package tech.nordicproject.loom.data

import android.content.Context
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import tech.nordicproject.loom.audio.EARS
import tech.nordicproject.loom.audio.ListedSong
import tech.nordicproject.loom.audio.LowSound
import tech.nordicproject.loom.audio.MixChoice
import tech.nordicproject.loom.audio.MixPlan
import tech.nordicproject.loom.audio.Passage
import tech.nordicproject.loom.audio.SongAnalysis
import tech.nordicproject.loom.audio.SongReader
import tech.nordicproject.loom.audio.Voices
import tech.nordicproject.loom.audio.analyze
import tech.nordicproject.loom.audio.mixOrder
import tech.nordicproject.loom.audio.planMix
import tech.nordicproject.loom.audio.renderMix
import tech.nordicproject.loom.audio.tighten
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.max

@Serializable
data class MixSource(
    val on: Boolean = false,
    /** For every pair without a choice of its own. */
    val choice: MixChoice = MixChoice(),
)

/** Which lists are mixed, and the transitions chosen by hand. Kept per account on this phone. */
@Serializable
data class MixSettings(
    /** By "liked", or the id of a playlist. */
    private val sources: Map<String, MixSource> = emptyMap(),
    private val pairs: Map<String, MixChoice> = emptyMap(),
    /** Order chosen for Liked Songs, by track id: the server only knows when each was liked. */
    val likedOrder: List<String> = emptyList(),
) {
    fun source(source: String): MixSource = sources[source] ?: MixSource()

    fun with(source: String, value: MixSource) = copy(sources = sources + (source to value))

    fun ownChoice(source: String, a: String, b: String): MixChoice? = pairs[pair(source, a, b)]

    fun choice(source: String, a: String, b: String): MixChoice = ownChoice(source, a, b) ?: source(source).choice

    fun with(source: String, a: String, b: String, choice: MixChoice?): MixSettings {
        val key = pair(source, a, b)
        return copy(pairs = if (choice == null) pairs - key else pairs + (key to choice))
    }

    private fun pair(source: String, a: String, b: String) = "$source\n$a\n$b"

    companion object {
        const val LIKED = "liked"
    }
}

/** This list in the order of [keys]. What is not in it comes first when [newFirst], or last, as it was. */
fun <T> List<T>.arranged(keys: List<String>, newFirst: Boolean, key: (T) -> String): List<T> {
    if (keys.isEmpty()) return this
    val spots = HashMap<String, Int>()
    keys.forEachIndexed { i, k -> spots[k] = i }
    return sortedBy { spots[key(it)] ?: if (newFirst) -1 else Int.MAX_VALUE }
}

/** The fewest moves (from, to) that turn one order into the other. Both hold the same keys. */
fun orderMoves(from: List<String>, to: List<String>): List<Pair<Int, Int>> {
    val spots = HashMap<String, Int>()
    to.forEachIndexed { i, k -> spots[k] = i }
    val now = from.mapNotNullTo(ArrayList()) { spots[it] }
    // The longest run already in the right order stays where it is.
    val length = IntArray(now.size) { 1 }
    val before = IntArray(now.size) { -1 }
    for (i in now.indices) for (j in 0 until i) {
        if (now[j] < now[i] && length[j] + 1 > length[i]) {
            length[i] = length[j] + 1
            before[i] = j
        }
    }
    val stays = HashSet<Int>()
    var at = now.indices.maxByOrNull { length[it] } ?: -1
    while (at >= 0) {
        stays += now[at]
        at = before[at]
    }
    val moves = ArrayList<Pair<Int, Int>>()
    for (song in to.indices) {
        if (song in stays) continue
        val a = now.indexOf(song)
        if (a < 0) continue
        now.removeAt(a)
        val b = if (song == 0) 0 else now.indexOf(song - 1) + 1
        now.add(b, song)
        moves += a to b
    }
    return moves
}

/** A line of the lyrics next to a transition: where the first one starts, where the last one ends. */
@Serializable
data class SungLine(val at: Double, val text: String)

/** What Loom heard in a song. */
@Serializable
data class HeardSong(
    val analysis: SongAnalysis,
    /** Size of the audio file. Another version is listened to again. */
    val size: Long,
    /** False until the lyrics have been asked for. */
    val lyricsKnown: Boolean = false,
    val firstLine: SungLine? = null,
    val lastLine: SungLine? = null,
) {
    /** False for a song heard by an older version, or whose lyrics are still to be asked for. */
    val complete: Boolean get() = lyricsKnown && analysis.ears == EARS
}

fun planBetween(a: HeardSong, b: HeardSong, choice: MixChoice): MixPlan? =
    planMix(a.analysis, b.analysis, Voices(a.lastLine?.at, b.firstLine?.at), choice)

/** A transition ready to be played. */
class PreparedMix(val passage: Passage, /** Where the player starts the next song. */ val startMs: Long)

/** First and last line really sung, with their time in the audio. */
internal fun sungLines(lyrics: ApiLyrics): Pair<SungLine?, SungLine?> {
    val timed = lyrics.syncedLines.count { it.startMs > 0 }
    if (lyrics.syncType == "none" || timed < 2 || timed * 2 < lyrics.syncedLines.size) return null to null
    val sung = lyrics.syncedLines.filter { !it.isInstrumental && it.text.isNotBlank() && !isLyricsCreditLine(it.text) }
    fun line(ms: Long, text: String) = SungLine((ms - lyrics.offsetMs).coerceAtLeast(0) / 1000.0, text.trim())
    val first = sung.minByOrNull { it.startMs }?.let { line(it.startMs, it.text) }
    val last = sung.maxByOrNull { it.startMs }?.let { l ->
        val end = l.endMs?.takeIf { it > l.startMs } ?: (l.startMs + 4_000)
        line(end.coerceAtMost(l.startMs + 12_000), l.text)
    }
    return first to last
}

internal fun isLyricsCreditLine(text: String): Boolean {
    val t = text.trim()
    return CREDITS.any { p ->
        t.startsWith(p, ignoreCase = true) && (t.contains(':') || t.contains('：') || p.contains(' '))
    }
}

private val CREDITS = listOf(
    "作词", "作曲", "编曲", "制作人", "混音", "母带", "录音", "监制", "出品",
    "统筹", "策划", "发行", "吉他", "贝斯", "鼓", "和声", "弦乐", "键盘", "钢琴",
    "词 :", "词:", "曲 :", "曲:", "词：", "曲：", "制作:", "制作：",
    "Lyricist", "Composer", "Producer", "Arranger", "Mixed by", "Mastered by",
    "Written by", "Produced by",
)

/** Listens to songs ahead of time and builds the transitions of mixed playlists. */
class SongMixer(
    private val context: Context,
    private val loader: TrackLoader,
    private val api: LoomApiClient,
    private val store: SessionStore,
) {
    private val dir = File(context.noBackupFilesDir, "heard")
    private val json = Json { ignoreUnknownKeys = true }

    /** Two songs at most at the same time, below the screen and the player in priority. */
    private val work = Executors.newFixedThreadPool(2) { job ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            job.run()
        }, "loom-mixer")
    }.asCoroutineDispatcher()

    private val _heard = MutableStateFlow<Map<String, HeardSong>>(emptyMap())
    /** Songs listened to so far, by id, as far as they have been asked for with [recall]. */
    val heard: StateFlow<Map<String, HeardSong>> = _heard

    private fun file(id: String) = File(dir, "${id.filter { it.isLetterOrDigit() || it in "-_" }}-${id.hashCode().toUInt().toString(16)}.json")

    /** Reads what is already known about these songs. */
    suspend fun recall(ids: List<String>) = withContext(Dispatchers.IO) {
        val found = ids.filter { it !in _heard.value }.mapNotNull { id ->
            runCatching { id to json.decodeFromString<HeardSong>(file(id).readText()) }.getOrNull()
        }
        if (found.isNotEmpty()) _heard.update { it + found }
    }

    private fun keep(id: String, song: HeardSong) {
        runCatching {
            dir.mkdirs()
            val tmp = File(dir, "${file(id).name}.${Thread.currentThread().id}.tmp")
            tmp.writeText(json.encodeToString(song))
            tmp.renameTo(file(id))
        }
        _heard.update { it + (id to song) }
    }

    /** Listens to a whole song, unless it is known already. */
    suspend fun hear(track: ApiTrack): Result<HeardSong> {
        recall(listOf(track.id))
        _heard.value[track.id]?.takeIf { it.complete }?.let { return Result.success(it) }
        val loaded = loader.load(track).getOrElse { return Result.failure(it) }
        if (loaded.isPartialPreview) return Result.failure(IllegalStateException("Only a part of “${track.title}” is available."))
        return hear(track, loaded.file)
    }

    private suspend fun hear(track: ApiTrack, audio: File): Result<HeardSong> {
        recall(listOf(track.id))
        val size = audio.length()
        val before = _heard.value[track.id]?.takeIf { it.size == size }
        if (before?.complete == true) return Result.success(before)
        val analysis = before?.analysis?.takeIf { it.ears == EARS } ?: caught { listen(audio) }.getOrElse { return Result.failure(it) }
        val song = if (before?.lyricsKnown == true) {
            before.copy(analysis = analysis)
        } else {
            val token = store.loadToken()
            val lyrics = when {
                track.id.startsWith("yt:") -> ApiLyrics()
                token == null -> null
                else -> api.fetchLyrics(token, track.id).getOrNull()
            }
            val (first, last) = lyrics?.let(::sungLines) ?: (null to null)
            HeardSong(analysis, size, lyrics != null, first, last)
        }
        keep(track.id, song)
        return Result.success(song)
    }

    private suspend fun listen(audio: File): SongAnalysis = withContext(work) {
        val ctx = currentCoroutineContext()
        var low: LowSound? = null
        SongReader.read(context, audio, 0.0) { pcm, frames, at, rate ->
            val sound = low ?: LowSound(rate).also { low = it }
            // Keeps time should the file not start at zero.
            if (at > 0 && sound.isEmpty) sound.silence(at)
            sound.add(pcm, frames)
            ctx.isActive
        }
        ctx.ensureActive()
        analyze(low?.toArray() ?: error("Could not read this song."))
    }

    /** Songs of [tracks] in the order that mixes best, those never listened to at the end. */
    suspend fun bestOrder(tracks: List<ApiTrack>, choice: MixChoice): List<Int> = withContext(work) {
        val ctx = currentCoroutineContext()
        val (known, rest) = tracks.indices.partition { tracks[it].id in _heard.value }
        val songs = known.map { i ->
            val song = _heard.value.getValue(tracks[i].id)
            ListedSong(song.analysis, Voices(song.lastLine?.at, song.firstLine?.at), tracks[i].artists.firstOrNull().orEmpty())
        }
        mixOrder(songs, choice) { ctx.ensureActive() }.map { known[it] } + rest
    }

    /** Builds the transition from [a] to [b], or null when they can only follow each other. */
    suspend fun prepare(a: ApiTrack, b: ApiTrack, choice: MixChoice): PreparedMix? {
        val fa = loader.load(a).getOrNull()?.takeUnless { it.isPartialPreview }?.file ?: return null
        val fb = loader.load(b).getOrNull()?.takeUnless { it.isPartialPreview }?.file ?: return null
        val (ha, hb) = coroutineScope {
            val first = async { hear(a, fa) }
            val second = hear(b, fb)
            first.await().getOrNull() to second.getOrNull()
        }
        val plan = planBetween(ha ?: return null, hb ?: return null, choice) ?: return null
        return caught { build(fa, fb, ha.analysis.seconds, plan) }.getOrNull()
    }

    internal suspend fun build(fa: File, fb: File, secondsA: Double, rough: MixPlan): PreparedMix? = withContext(work) {
        val ctx = currentCoroutineContext()
        // The player goes on reading the first song to its very end: the passage covers it all, and
        // a little of the next song while that one gets going.
        val rest = secondsA - rough.out
        val total = max(rest, rough.total) + MARGIN
        val pa = SongReader.part(context, fa, rough.out, rough.len, ctx::isActive)
        val pb = SongReader.part(context, fb, 0.0, rough.bSeconds(total) + 0.5, ctx::isActive)
        ctx.ensureActive()
        // Two formats cannot follow each other without a gap in the phone's audio output.
        if (pa.rate != pb.rate || pa.channels != 2 || pb.channels != 2) return@withContext null
        val plan = tighten(pa.pcm, pb.pcm, pa.rate, rough)
        ctx.ensureActive()
        val passage = renderMix(pa.pcm, pb.pcm, pa.rate, plan, (total * pa.rate).toInt())
        ctx.ensureActive()
        val after = passage.frames.toDouble() / pa.rate - rest
        // In hundredths of a second: always a whole number of frames, so the song starts on the exact one.
        val start = ((passage.resume.toDouble() / pa.rate - after - EARLY) * 100).toLong() * 10
        PreparedMix(passage, start.coerceAtLeast(0))
    }

    private companion object {
        const val MARGIN = 1.0
        /** The next song starts this much early and catches up by skipping: more would be a jump for the player. */
        const val EARLY = 0.12
    }
}

/** [runCatching] that lets a cancelled job stop. */
internal inline fun <T> caught(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Throwable) {
    Result.failure(e)
}
