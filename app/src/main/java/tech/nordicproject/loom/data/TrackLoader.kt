package tech.nordicproject.loom.data

import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class LoadedTrack(
    val file: File,
    val videoId: String = "",
    val durationMs: Long = 0L,
    val isPartialPreview: Boolean = false,
    val resolvedArtists: List<String> = emptyList(),
)

/**
 * Gives the audio file of a song: from the cache, else from the network. The screen, the player and
 * the songs loaded ahead share one download per song. A download nobody waits for is dropped.
 */
class TrackLoader(
    private val context: Context,
    private val api: LoomApiClient,
    private val yt: YouTubeClient,
    private val store: SessionStore,
    val cache: AudioCache,
) {
    private class Load(val job: Deferred<Result<LoadedTrack>>) {
        var waiters = 0
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loads = HashMap<String, Load>()
    private val tracks = ConcurrentHashMap<String, ApiTrack>()
    private val videoIds = ConcurrentHashMap<String, String>()

    @Volatile
    var quality: String = "high"

    /** The player only knows song ids: it finds the song itself here. */
    fun remember(track: ApiTrack) {
        if (tracks.size > 400) tracks.clear()
        tracks[track.id] = track
    }

    fun track(id: String): ApiTrack? = tracks[id]

    fun rememberVideo(trackId: String, videoId: String) {
        if (videoId.isNotBlank()) videoIds[trackId] = videoId
    }

    /** The saved audio of this song turned out to be wrong or broken. */
    fun forget(trackId: String) {
        videoIds.remove(trackId)
        cache.remove(trackId)
    }

    suspend fun load(track: ApiTrack): Result<LoadedTrack> {
        remember(track)
        val load = synchronized(loads) {
            val running = loads[track.id]?.takeIf { it.job.isActive }
                ?: Load(scope.async { runCatching { fetch(track) } }).also { loads[track.id] = it }
            running.waiters++
            running
        }
        try {
            return load.job.await()
        } finally {
            synchronized(loads) {
                load.waiters--
                if (load.waiters == 0) {
                    load.job.cancel()
                    if (loads[track.id] === load) loads.remove(track.id)
                }
            }
        }
    }

    private suspend fun fetch(track: ApiTrack): LoadedTrack {
        cache.find(track.id)?.let { (song, file) ->
            if (System.currentTimeMillis() - song.checkedAt > RECHECK_MS) recheck(track)
            return LoadedTrack(file, song.videoId, song.durationMs)
        }
        val token = store.loadToken() ?: error("Please sign in again.")

        // A version uploaded by hand on the server wins. Both are fetched at once, to save a wait.
        val found = CompletableDeferred<Boolean>()
        val override = scope.async {
            api.downloadAudioOverrideToFile(context, token, track) { found.complete(true) }
                .also { found.complete(false) }
        }
        val remote = scope.async {
            val known = videoIds[track.id]
                ?: track.id.removePrefix("yt:").takeIf { track.id.startsWith("yt:") }
            yt.resolveTrackAudioToFile(track, known)
        }
        try {
            val first = CompletableDeferred<Unit>()
            override.invokeOnCompletion { first.complete(Unit) }
            remote.invokeOnCompletion { first.complete(Unit) }
            first.await()
            if (withTimeoutOrNull(OVERRIDE_WAIT_MS) { found.await() } == true) {
                override.await()?.let { file ->
                    return LoadedTrack(cache.store(track, file, "", track.durationMs), durationMs = track.durationMs)
                }
            }
            val result = remote.await()
            result.getOrNull()?.let { audio ->
                if (audio.isPartialPreview) {
                    return LoadedTrack(audio.file, audio.videoId, audio.durationMs, true, audio.resolvedArtists)
                }
                rememberVideo(track.id, audio.videoId)
                val full = if (audio.resolvedArtists.size > track.artists.size) {
                    track.copy(artists = audio.resolvedArtists)
                } else {
                    track
                }
                val file = cache.store(full, audio.file, audio.videoId, audio.durationMs)
                return LoadedTrack(file, audio.videoId, audio.durationMs, false, audio.resolvedArtists)
            }
            serverStream(token, track)?.let { return it }
            throw result.exceptionOrNull() ?: IllegalStateException("Could not play track.")
        } finally {
            override.cancel()
            remote.cancel()
        }
    }

    private suspend fun serverStream(token: String, track: ApiTrack): LoadedTrack? {
        if (track.id.startsWith("yt:")) return null
        val stream = api.resolveTrackStream(token, track.id, quality).getOrNull() ?: return null
        val file = yt.downloadDirectUrlToFile(track.id, stream.url, stream.headers).getOrNull() ?: return null
        return LoadedTrack(cache.store(track, file, "", track.durationMs), durationMs = track.durationMs)
    }

    /** Once a day at most, looks for a corrected version. It is used from the next play on. */
    private fun recheck(track: ApiTrack) {
        val token = store.loadToken() ?: return
        cache.markChecked(track.id)
        scope.launch {
            val file = api.downloadAudioOverrideToFile(context, token, track) ?: return@launch
            withContext(Dispatchers.IO) { cache.store(track, file, "", track.durationMs) }
        }
    }

    private companion object {
        const val RECHECK_MS = 24 * 60 * 60 * 1000L
        const val OVERRIDE_WAIT_MS = 3_000L
    }
}
