package tech.nordicproject.loom.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** The server answered, and refused. Anything else is a connection problem. */
class ApiException(val code: Int, message: String) : IllegalStateException(message)

class LoomApiClient(
    private val sessionStore: SessionStore,
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .writeTimeout(18, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun extractError(body: String, fallback: String): String {
        return runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            val err = obj["error"] ?: return fallback
            if (err is JsonPrimitive && err.isString) return err.content
            if (err is JsonObject) {
                val fields = err["fieldErrors"] as? JsonObject
                if (fields != null) {
                    for ((k, v) in fields) {
                        val first = (v as? JsonArray)?.firstOrNull()?.jsonPrimitive?.content
                        if (!first.isNullOrBlank()) return "$k: $first"
                    }
                }
            }
            fallback
        }.getOrDefault(fallback)
    }

    private suspend fun exec(request: Request, fallbackErr: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                http.newCall(request).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        throw ApiException(res.code, extractError(text, fallbackErr))
                    }
                    text
                }
            }
        }

    private fun reqBuilder(path: String, token: String? = null): Request.Builder {
        val b = Request.Builder().url("$DEFAULT_API_URL$path")
        if (!token.isNullOrBlank()) {
            b.header("Authorization", "Bearer $token")
        }
        return b
    }

    suspend fun loginWithPassword(
        identifier: String,
        password: String,
    ): Result<Pair<String, UserProfile>> {
        val payload = buildJsonObject {
            put("identifier", identifier.trim())
            put("password", password)
        }.toString()
        val req = reqBuilder("/auth/login")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Invalid email, username, or password.").mapCatching { text ->
            val parsed = json.decodeFromString<AuthResponse>(text)
            sessionStore.saveToken(parsed.token)
            parsed.token to parsed.user
        }
    }

    suspend fun registerWithPassword(
        email: String,
        username: String,
        password: String,
    ): Result<Pair<String, UserProfile>> {
        val payload = buildJsonObject {
            put("email", email.trim())
            put("username", username.trim())
            put("password", password)
        }.toString()
        val req = reqBuilder("/auth/register")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Unable to create account.").mapCatching { text ->
            val parsed = json.decodeFromString<AuthResponse>(text)
            sessionStore.saveToken(parsed.token)
            parsed.token to parsed.user
        }
    }

    suspend fun fetchMe(token: String): Result<UserProfile> {
        val req = reqBuilder("/me", token).get().build()
        return exec(req, "Session expired.").mapCatching { text ->
            json.decodeFromString<MeResponse>(text).user
        }
    }

    suspend fun logoutRemote(token: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                val req = reqBuilder("/auth/logout", token)
                    .post("{}".toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().close()
            }
            sessionStore.clearToken()
        }
    }

    suspend fun searchTracks(token: String, query: String): Result<List<ApiTrack>> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val req = reqBuilder("/search?q=$q&limit=20", token).get().build()
        return exec(req, "Search failed.").mapCatching { text ->
            json.decodeFromString<SearchResponse>(text).tracks
        }
    }

    suspend fun fetchPlaylists(token: String): Result<List<ApiPlaylist>> {
        val req = reqBuilder("/playlists", token).get().build()
        return exec(req, "Failed to load playlists.").mapCatching { text ->
            json.decodeFromString<PlaylistsResponse>(text).playlists
        }
    }

    suspend fun createPlaylist(token: String, name: String): Result<ApiPlaylist> {
        val payload = buildJsonObject {
            put("name", name.trim())
            put("isPublic", true)
        }.toString()
        val req = reqBuilder("/playlists", token)
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Failed to create playlist.").mapCatching { text ->
            json.decodeFromString<PlaylistCreateResponse>(text).playlist
        }
    }

    suspend fun fetchPlaylistDetail(
        token: String,
        playlistId: String,
    ): Result<Pair<ApiPlaylist, List<ApiPlaylistItem>>> {
        val req = reqBuilder("/playlists/$playlistId", token).get().build()
        return exec(req, "Failed to load playlist.").mapCatching { text ->
            val parsed = json.decodeFromString<PlaylistDetailResponse>(text)
            parsed.playlist to parsed.items
        }
    }

    suspend fun addTrackToPlaylist(
        token: String,
        playlistId: String,
        trackId: String,
    ): Result<Unit> {
        val payload = buildJsonObject {
            put("trackIds", buildJsonArray { add(JsonPrimitive(trackId)) })
        }.toString()
        val req = reqBuilder("/playlists/$playlistId/tracks", token)
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Failed to add track.").map { }
    }

    suspend fun removeTrackFromPlaylist(
        token: String,
        playlistId: String,
        itemId: String,
    ): Result<Unit> {
        val req = reqBuilder("/playlists/$playlistId/tracks/$itemId", token)
            .delete()
            .build()
        return exec(req, "Failed to remove track.").map { }
    }

    /** Moves one item of a playlist. */
    suspend fun moveInPlaylist(token: String, playlistId: String, from: Int, to: Int): Result<Unit> {
        val payload = buildJsonObject {
            put("fromIndex", from)
            put("toIndex", to)
        }.toString()
        val req = reqBuilder("/playlists/$playlistId/reorder", token).patch(payload.toRequestBody(jsonMedia)).build()
        return exec(req, "The new order could not be saved.").map { }
    }

    /** Saves the whole order at once. False when the server does not know how to do it yet. */
    suspend fun orderPlaylist(token: String, playlistId: String, itemIds: List<String>): Result<Boolean> {
        val payload = buildJsonObject {
            put("itemIds", buildJsonArray { itemIds.forEach { add(JsonPrimitive(it)) } })
        }.toString()
        val req = reqBuilder("/playlists/$playlistId/order", token).patch(payload.toRequestBody(jsonMedia)).build()
        val result = exec(req, "The new order could not be saved.")
        val error = result.exceptionOrNull()
        if (error is ApiException && error.code == 404 && error.message == "Not Found") return Result.success(false)
        return result.map { true }
    }

    suspend fun deletePlaylist(token: String, playlistId: String): Result<Unit> {
        val req = reqBuilder("/playlists/$playlistId", token).delete().build()
        return exec(req, "Failed to delete playlist.").map { }
    }

    suspend fun togglePlaylistPublic(
        token: String,
        playlistId: String,
        isPublic: Boolean,
    ): Result<ApiPlaylist> {
        val payload = buildJsonObject { put("isPublic", isPublic) }.toString()
        val req = reqBuilder("/playlists/$playlistId", token)
            .patch(payload.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Failed to update playlist.").mapCatching { text ->
            json.decodeFromString<PlaylistCreateResponse>(text).playlist
        }
    }

    suspend fun fetchLikes(token: String): Result<List<ApiLike>> {
        val req = reqBuilder("/me/likes?type=track", token).get().build()
        return exec(req, "Failed to load likes.").mapCatching { text ->
            json.decodeFromString<LikesResponse>(text).likes
        }
    }

    suspend fun likeTrack(token: String, track: ApiTrack): Result<Unit> {
        val payload = buildJsonObject {
            put("type", "track")
            put("targetId", track.id)
            put("metadata", buildJsonObject {
                put("title", track.title)
                put("artists", buildJsonArray { track.artists.forEach { add(JsonPrimitive(it)) } })
                if (track.album != null) put("album", track.album)
                put("durationMs", track.durationMs)
                if (track.coverUrl != null) put("coverUrl", track.coverUrl)
            })
        }.toString()
        val req = reqBuilder("/me/likes", token)
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Failed to like track.").map { }
    }

    suspend fun unlikeTrack(token: String, trackId: String): Result<Unit> {
        val req = reqBuilder("/me/likes/track/$trackId", token).delete().build()
        return exec(req, "Failed to unlike track.").map { }
    }

    /** Newest first, repeats kept: they show what is on repeat. */
    suspend fun fetchHistory(token: String): Result<List<ApiTrack>> {
        val req = reqBuilder("/me/history?limit=100", token).get().build()
        return exec(req, "Failed to load history.").mapCatching { text ->
            json.decodeFromString<HistoryResponse>(text).history.map { it.track }
        }
    }

    suspend fun recordHistory(token: String, track: ApiTrack, playedMs: Long) {
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = buildJsonObject {
                    put("trackId", track.id)
                    put("playedMs", playedMs)
                    put("trackDurationMs", track.durationMs)
                    put("skipped", false)
                    put("artists", buildJsonArray { track.artists.forEach { add(JsonPrimitive(it)) } })
                    put("deviceType", "android")
                }.toString()
                val req = reqBuilder("/me/history", token)
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().close()
            }
        }
    }

    suspend fun fetchLyrics(token: String, trackId: String): Result<ApiLyrics> {
        val req = reqBuilder("/lyrics/$trackId", token).get().build()
        return exec(req, "Lyrics unavailable.").mapCatching { text ->
            json.decodeFromString<LyricsResponse>(text).lyrics
        }
    }

    suspend fun fetchRecommendations(token: String): Result<List<ApiTrack>> {
        val req = reqBuilder("/me/recommendations", token).get().build()
        return exec(req, "Failed to load recommendations.").mapCatching { text ->
            json.decodeFromString<SearchResponse>(text).tracks
        }
    }

    suspend fun fetchWrapped(token: String, period: String): Result<ApiWrapped> {
        val req = reqBuilder("/me/wrapped?period=$period", token).get().build()
        return exec(req, "Failed to load Wrapped.").mapCatching { text ->
            json.decodeFromString<WrappedResponse>(text).wrapped
        }
    }

    suspend fun updateMe(
        token: String,
        displayName: String,
        username: String,
        bio: String,
        isPublic: Boolean,
        audioQuality: String,
    ): Result<UserProfile> {
        val payload = buildJsonObject {
            if (displayName.trim().isNotEmpty()) put("displayName", displayName.trim())
            if (username.trim().isNotEmpty()) put("username", username.trim())
            put("bio", bio.trim())
            put("isPublic", isPublic)
            put("preferences", buildJsonObject { put("audioQuality", audioQuality) })
        }.toString()
        val req = reqBuilder("/me", token)
            .patch(payload.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Failed to update profile.").mapCatching { text ->
            json.decodeFromString<MeResponse>(text).user
        }
    }

    suspend fun uploadAvatar(token: String, rawBytes: ByteArray): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    ?: throw IllegalArgumentException("Unsupported image format.")
                val side = minOf(decoded.width, decoded.height)
                val x = (decoded.width - side) / 2
                val y = (decoded.height - side) / 2
                val cropped = Bitmap.createBitmap(decoded, x, y, side, side)
                val scaled = Bitmap.createScaledBitmap(cropped, 256, 256, true)
                val bos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, bos)
                val jpegBytes = bos.toByteArray()

                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart(
                        "file",
                        "avatar.jpg",
                        jpegBytes.toRequestBody("image/jpeg".toMediaType()),
                    )
                    .build()

                val req = reqBuilder("/me/avatar", token)
                    .post(multipart)
                    .build()
                http.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        throw IllegalStateException(extractError(text, "Failed to upload avatar."))
                    }
                    json.decodeFromString<AvatarUploadResponse>(text).avatarUrl
                }
            }
        }

    suspend fun importPlaylist(
        token: String,
        sourceUrl: String,
        customName: String?,
    ): Result<ApiImportJob> {
        val payload = buildJsonObject {
            put("url", sourceUrl.trim())
            if (!customName.isNullOrBlank()) put("name", customName.trim())
        }.toString()
        val req = reqBuilder("/import/playlist", token)
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Import failed.").mapCatching { text ->
            json.decodeFromString<ImportJobResponse>(text).job
        }
    }

    suspend fun fetchImportJob(token: String, jobId: String): Result<ApiImportJob> {
        val req = reqBuilder("/import/jobs/$jobId", token).get().build()
        return exec(req, "Failed to check import job.").mapCatching { text ->
            json.decodeFromString<ImportJobResponse>(text).job
        }
    }

    suspend fun fetchOAuthAccounts(token: String): Result<List<ApiOAuthAccount>> {
        val req = reqBuilder("/auth/accounts", token).get().build()
        return exec(req, "Failed to load accounts.").mapCatching { text ->
            json.decodeFromString<OAuthAccountsResponse>(text).accounts
        }
    }

    suspend fun fetchConnectDevices(token: String): Result<List<ApiConnectDevice>> {
        val req = reqBuilder("/connect/devices", token).get().build()
        return exec(req, "Failed to load devices.").mapCatching { text ->
            json.decodeFromString<ConnectDevicesResponse>(text).devices
        }
    }

    suspend fun transferConnectPlayback(
        token: String,
        targetDeviceId: String,
        play: Boolean = true,
    ): Result<Unit> {
        val payload = buildJsonObject {
            put("targetDeviceId", targetDeviceId)
            put("play", play)
        }.toString()
        val req = reqBuilder("/connect/transfer", token)
            .post(payload.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Transfer failed.").map { }
    }

    suspend fun sendConnectCommand(
        token: String,
        targetDeviceId: String,
        command: String,
        payload: kotlinx.serialization.json.JsonObject = buildJsonObject {},
    ): Result<Unit> {
        val body = buildJsonObject {
            put("targetDeviceId", targetDeviceId)
            put("command", command)
            put("payload", payload)
        }.toString()
        val req = reqBuilder("/connect/command", token)
            .post(body.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Command failed.").map { }
    }

    suspend fun resolveTrackStream(
        token: String,
        trackId: String,
        quality: String,
    ): Result<ApiResolvedStream> {
        val req = reqBuilder("/tracks/$trackId/resolve?quality=$quality", token).get().build()
        return exec(req, "No server stream available.").mapCatching { text ->
            json.decodeFromString<ResolveStreamResponse>(text).stream
        }
    }

    suspend fun reportWrongAudio(
        token: String,
        track: ApiTrack,
    ): Result<Unit> {
        val encodedId = URLEncoder.encode(track.id, "UTF-8")
        val body = buildJsonObject {
            put("title", track.title)
            put("artists", kotlinx.serialization.json.JsonArray(track.artists.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            if (track.album != null) put("album", track.album)
            put("durationMs", track.durationMs)
            if (track.coverUrl != null) put("coverUrl", track.coverUrl)
            put("reason", "Wrong audio playing")
        }.toString()
        val req = reqBuilder("/tracks/$encodedId/report", token)
            .post(body.toRequestBody(jsonMedia))
            .build()
        return exec(req, "Failed to report track.").map { }
    }

    suspend fun downloadAudioOverrideToFile(
        context: android.content.Context,
        token: String,
        track: ApiTrack,
        onFound: () -> Unit = {},
    ): java.io.File? = withContext(Dispatchers.IO) {
        runCatching {
            val tid = URLEncoder.encode(track.id, "UTF-8")
            val title = URLEncoder.encode(track.title, "UTF-8")
            val artist = URLEncoder.encode(track.artists.firstOrNull().orEmpty(), "UTF-8")
            val req = reqBuilder("/tracks/override?trackId=$tid&title=$title&artist=$artist", token)
                .get()
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                onFound()
                val bytes = res.body?.bytes() ?: return@use null
                if (bytes.size < 4096) return@use null
                val mime = res.header("Content-Type").orEmpty().lowercase()
                val ext = when {
                    mime.contains("mp4") || mime.contains("m4a") -> "m4a"
                    mime.contains("ogg") -> "ogg"
                    mime.contains("flac") -> "flac"
                    else -> "mp3"
                }
                val dir = java.io.File(context.cacheDir, "loom_audio").apply { mkdirs() }
                val file = java.io.File(dir, "ovr_${track.id.hashCode()}.$ext")
                java.io.FileOutputStream(file).use { it.write(bytes) }
                file
            }
        }.getOrNull()
    }
}
