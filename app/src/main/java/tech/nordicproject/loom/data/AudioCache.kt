package tech.nordicproject.loom.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class CachedTrack(
    val track: ApiTrack,
    val fileName: String,
    val videoId: String = "",
    val durationMs: Long = 0L,
    val bytes: Long = 0L,
    val addedAt: Long = 0L,
    val lastUsedAt: Long = 0L,
    /** False for songs saved ahead and never played: they leave first. */
    val played: Boolean = false,
    /** Last time the server was asked for a corrected version of this song. */
    val checkedAt: Long = 0L,
)

/** Least useful songs to delete so that the total fits in [limit]. [keep] is never chosen. */
internal fun songsToEvict(songs: List<CachedTrack>, limit: Long, keep: Set<String>): List<CachedTrack> {
    var total = songs.sumOf { it.bytes }
    return songs.filterNot { it.track.id in keep }
        .sortedWith(compareBy({ it.played }, { it.lastUsedAt }))
        .takeWhile { song -> (total > limit).also { if (it) total -= song.bytes } }
}

/**
 * Complete songs kept on the phone, playable at once and offline. The least recently played ones
 * make room for new ones.
 */
class AudioCache(context: Context) {
    private val dir = File(context.noBackupFilesDir, "audio")
    private val indexFile = File(dir, "index.json")
    private val prefs = context.getSharedPreferences("loom_audio_cache", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val songs = LinkedHashMap<String, CachedTrack>()
    private var loaded = false
    private var playingId: String? = null

    private val _tracks = MutableStateFlow<List<CachedTrack>>(emptyList())
    /** Most recently added first. */
    val tracks: StateFlow<List<CachedTrack>> = _tracks

    var limitBytes: Long = prefs.getLong("limit", DEFAULT_LIMIT)
        private set
    var saveAhead: Boolean = prefs.getBoolean("save_ahead", true)
        private set

    val usedBytes: Long get() = _tracks.value.sumOf { it.bytes }

    /** Reads the index. Call it off the main thread; every other method waits for it. */
    @Synchronized
    fun load() {
        if (loaded) return
        loaded = true
        dir.mkdirs()
        runCatching { json.decodeFromString<List<CachedTrack>>(indexFile.readText()) }
            .getOrDefault(emptyList())
            .filter { File(dir, it.fileName).length() == it.bytes && it.bytes > 0 }
            .forEach { songs[it.track.id] = it }
        // Files left by a write that never finished.
        val known = songs.values.mapTo(mutableSetOf("index.json")) { it.fileName }
        dir.listFiles()?.filterNot { it.name in known }?.forEach { it.delete() }
        publish()
    }

    fun contains(trackId: String): Boolean = _tracks.value.any { it.track.id == trackId }

    @Synchronized
    fun find(trackId: String): Pair<CachedTrack, File>? {
        load()
        val song = songs[trackId] ?: return null
        val file = File(dir, song.fileName)
        if (file.length() != song.bytes) {
            remove(trackId)
            return null
        }
        return song to file
    }

    /** Moves [source] into the cache and returns its new place. */
    @Synchronized
    fun store(track: ApiTrack, source: File, videoId: String, durationMs: Long): File {
        load()
        dir.mkdirs()
        val now = System.currentTimeMillis()
        val target = File(dir, "${track.id.hashCode().toUInt().toString(16)}-$now.${source.extension.ifEmpty { "m4a" }}")
        if (!source.renameTo(target)) {
            source.copyTo(target, overwrite = true)
            source.delete()
        }
        val old = songs.remove(track.id)
        songs[track.id] = CachedTrack(
            track = track,
            fileName = target.name,
            videoId = videoId,
            durationMs = durationMs,
            bytes = target.length(),
            addedAt = old?.addedAt ?: now,
            lastUsedAt = now,
            played = old?.played ?: false,
            checkedAt = now,
        )
        old?.let { File(dir, it.fileName).delete() }
        evict(setOfNotNull(track.id, playingId))
        save()
        return target
    }

    @Synchronized
    fun markPlaying(trackId: String) {
        playingId = trackId
        val song = songs[trackId] ?: return
        songs[trackId] = song.copy(played = true, lastUsedAt = System.currentTimeMillis())
        save()
    }

    @Synchronized
    fun markChecked(trackId: String) {
        val song = songs[trackId] ?: return
        songs[trackId] = song.copy(checkedAt = System.currentTimeMillis())
        save()
    }

    @Synchronized
    fun remove(trackId: String) {
        load()
        val song = songs.remove(trackId) ?: return
        File(dir, song.fileName).delete()
        save()
    }

    @Synchronized
    fun clear() {
        load()
        songs.values.forEach { File(dir, it.fileName).delete() }
        songs.clear()
        save()
    }

    @Synchronized
    fun setLimit(bytes: Long) {
        load()
        limitBytes = bytes
        prefs.edit().putLong("limit", bytes).apply()
        evict(setOfNotNull(playingId))
        save()
    }

    fun setSaveAhead(on: Boolean) {
        saveAhead = on
        prefs.edit().putBoolean("save_ahead", on).apply()
    }

    private fun evict(keep: Set<String>) {
        songsToEvict(songs.values.toList(), limitBytes, keep).forEach {
            songs.remove(it.track.id)
            File(dir, it.fileName).delete()
        }
    }

    private fun save() {
        runCatching {
            val tmp = File(dir, "index.tmp")
            tmp.writeText(json.encodeToString(songs.values.toList()))
            if (!tmp.renameTo(indexFile)) tmp.copyTo(indexFile, overwrite = true)
        }
        publish()
    }

    private fun publish() {
        _tracks.value = songs.values.sortedByDescending { it.addedAt }
    }

    companion object {
        const val GB = 1024L * 1024L * 1024L
        const val DEFAULT_LIMIT = GB
        val LIMITS = listOf(GB / 2, GB, 2 * GB, 4 * GB)
    }
}
