package tech.nordicproject.loom.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

const val DEFAULT_API_URL = "https://api.nordicproject.tech/api/v1"

@Serializable
data class UserPreferences(
    val language: String? = null,
    val audioQuality: String? = null,
)

@Serializable
data class UserProfile(
    val id: String,
    val username: String,
    val email: String? = null,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val bio: String? = null,
    val isPublic: Boolean = false,
    val preferences: UserPreferences? = null,
)

@Serializable
data class ApiTrack(
    val id: String,
    val title: String,
    val artists: List<String> = emptyList(),
    val album: String? = null,
    val durationMs: Long = 0L,
    val coverUrl: String? = null,
) {
    fun artistLine(): String =
        if (artists.isEmpty()) "Unknown artist" else artists.joinToString(", ")

    fun formattedDuration(): String = formatMs(durationMs)
}

fun formatMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L)) / 1000L
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}

@Serializable
data class ApiPlaylist(
    val id: String,
    val name: String,
    val description: String? = null,
    val coverUrl: String? = null,
    val isPublic: Boolean = false,
    val shareSlug: String = "",
)

/** Saved when the app leaves the screen: the next launch starts from it, online or not. */
@Serializable
data class HomeSnapshot(
    val user: UserProfile,
    val playlists: List<ApiPlaylist> = emptyList(),
    val playlistCovers: Map<String, List<String>> = emptyMap(),
    val likedTracks: List<ApiTrack> = emptyList(),
    val recentTracks: List<ApiTrack> = emptyList(),
    val recommendations: List<ApiTrack> = emptyList(),
    val currentTrack: ApiTrack? = null,
    val queue: List<ApiTrack> = emptyList(),
    val positionMs: Long = 0L,
    val mixSource: String? = null,
)

@Serializable
data class ApiPlaylistItem(
    val id: String = "",
    val itemId: String? = null,
    val track: ApiTrack,
) {
    val effectiveId: String get() = id.ifEmpty { itemId.orEmpty() }
}

@Serializable
data class ApiLike(
    val targetId: String,
    val metadata: JsonObject? = null,
)

@Serializable
data class ApiLyricSyllable(
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 0L,
)

@Serializable
data class ApiLyricWord(
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val syllables: List<ApiLyricSyllable> = emptyList(),
)

@Serializable
data class ApiLyricLine(
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long? = null,
    val isInstrumental: Boolean = false,
    val words: List<ApiLyricWord> = emptyList(),
)

@Serializable
data class ApiLyrics(
    val syncType: String = "",
    val offsetMs: Long = 0L,
    val plainText: String? = null,
    val syncedLines: List<ApiLyricLine> = emptyList(),
)

@Serializable
data class ApiWrappedTopTrack(
    val trackId: String,
    val title: String,
    val coverUrl: String? = null,
    val plays: Long = 0L,
    val ms: Long = 0L,
)

@Serializable
data class ApiWrappedTopArtist(
    val name: String,
    val plays: Long = 0L,
    val ms: Long = 0L,
)

@Serializable
data class ApiWrappedTopGenre(
    val genre: String,
    val plays: Long = 0L,
    val ms: Long = 0L,
)

@Serializable
data class ApiWrapped(
    val period: String = "30d",
    val totalPlays: Long = 0L,
    val totalMinutes: Long = 0L,
    val totalHours: Double = 0.0,
    val skipRate: Double = 0.0,
    val activeDaysCount: Long = 0L,
    val peakListeningHour: Int? = null,
    val topTracks: List<ApiWrappedTopTrack> = emptyList(),
    val topArtists: List<ApiWrappedTopArtist> = emptyList(),
    val topGenres: List<ApiWrappedTopGenre> = emptyList(),
)

@Serializable
data class ApiImportJob(
    val id: String,
    val platform: String = "",
    val status: String = "",
    val totalTracks: Int = 0,
    val matchedTracks: Int = 0,
    val failedTracks: JsonElement? = null,
    val error: String? = null,
    val targetPlaylistId: String? = null,
) {
    val failedCount: Int
        get() {
            val el = failedTracks ?: return 0
            return try {
                if (el is kotlinx.serialization.json.JsonArray) el.size
                else el.toString().toIntOrNull() ?: 0
            } catch (_: Exception) {
                0
            }
        }
}

@Serializable
data class ApiOAuthAccount(
    val provider: String,
    val email: String? = null,
)

@Serializable
data class ApiConnectDevice(
    val deviceId: String,
    val deviceName: String,
    val deviceType: String,
    val isActive: Boolean = false,
)

@Serializable
data class ApiResolvedStream(
    val url: String,
    val headers: Map<String, String>? = null,
)

// ─── YouTube Music Discovery Models ─────────────────────────────────────────

data class YtmArtistSummary(
    val browseId: String,
    val name: String,
    val subtitle: String = "",
    val avatarUrl: String? = null,
)

data class YtmAlbumSummary(
    val browseId: String,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String? = null,
    val isSingle: Boolean = false,
)

data class YtmPlaylistSummary(
    val browseId: String,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String? = null,
)

data class YtmSearchBundle(
    val artists: List<YtmArtistSummary> = emptyList(),
    val albums: List<YtmAlbumSummary> = emptyList(),
    val playlists: List<YtmPlaylistSummary> = emptyList(),
)

data class YtmArtistDetail(
    val browseId: String,
    val name: String,
    val description: String? = null,
    val subscribers: String? = null,
    val monthlyListeners: String? = null,
    val bannerUrl: String? = null,
    val avatarUrl: String? = null,
    val topSongs: List<ApiTrack> = emptyList(),
    val albums: List<YtmAlbumSummary> = emptyList(),
    val singles: List<YtmAlbumSummary> = emptyList(),
    val playlists: List<YtmPlaylistSummary> = emptyList(),
    val relatedArtists: List<YtmArtistSummary> = emptyList(),
)

data class YtmCollectionDetail(
    val browseId: String,
    val title: String,
    val subtitle: String = "",
    val artistName: String? = null,
    val artistBrowseId: String? = null,
    val coverUrl: String? = null,
    val description: String? = null,
    val tracks: List<ApiTrack> = emptyList(),
)

// ─── YouTube Auth & Audio Models ────────────────────────────────────────────

@Serializable
data class YouTubeAuthState(
    val refreshToken: String,
    val accessToken: String? = null,
    val expiresAtUnix: Long = 0L,
)

data class DeviceAuthChallenge(
    val deviceCode: String,
    val userCode: String,
    val verificationUrl: String,
    val intervalSecs: Long,
    val expiresInSecs: Long,
)

data class ResolvedAudio(
    val videoId: String,
    val url: String,
    val userAgent: String,
    val durationMs: Long,
    val contentLength: Long?,
    val clientUsed: String,
    val isPartialPreview: Boolean = false,
)

// ─── Visual Lyrics & Studio FX Models ───────────────────────────────────────

enum class VisualLyricsMode(val label: String, val tag: String) {
    Tunnel("Tunnel", "3D Camera"),
    Book("Book", "Novel Page");

    val isLightCanvas: Boolean get() = this == Book
}

data class VisualWord(
    val text: String,
    val startMs: Double,
    val endMs: Double,
    val lineIdx: Int,
    val syllables: List<Triple<String, Double, Double>>,
)

data class AudioFxState(
    val speed: Float = 1.0f,
    val pitchSemitones: Float = 0.0f,
    val linkSpeedPitch: Boolean = true,
    val keepAcrossTracks: Boolean = false,
    val reverbEnabled: Boolean = false,
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    val eqBandsDb: List<Float> = List(10) { 0f },
) {
    val hasActiveSpeedFx: Boolean
        get() = kotlin.math.abs(speed - 1.0f) > 0.01f ||
            kotlin.math.abs(pitchSemitones) > 0.05f ||
            reverbEnabled

    val hasAnyActiveFx: Boolean
        get() = hasActiveSpeedFx || (eqEnabled && eqBandsDb.any { kotlin.math.abs(it) > 0.05f })
}

// ─── API Response Wrappers ──────────────────────────────────────────────────

@Serializable
internal data class AuthResponse(val token: String, val user: UserProfile)

@Serializable
internal data class MeResponse(val user: UserProfile)

@Serializable
internal data class SearchResponse(val tracks: List<ApiTrack> = emptyList())

@Serializable
internal data class PlaylistsResponse(val playlists: List<ApiPlaylist> = emptyList())

@Serializable
internal data class PlaylistCreateResponse(val playlist: ApiPlaylist)

@Serializable
internal data class PlaylistDetailResponse(
    val playlist: ApiPlaylist,
    val items: List<ApiPlaylistItem> = emptyList(),
)

@Serializable
internal data class LikesResponse(val likes: List<ApiLike> = emptyList())

@Serializable
internal data class HistoryItemWrapper(val track: ApiTrack)

@Serializable
internal data class HistoryResponse(val history: List<HistoryItemWrapper> = emptyList())

@Serializable
internal data class LyricsResponse(val lyrics: ApiLyrics)

@Serializable
internal data class WrappedResponse(val wrapped: ApiWrapped)

@Serializable
internal data class ImportJobResponse(val job: ApiImportJob)

@Serializable
internal data class OAuthAccountsResponse(val accounts: List<ApiOAuthAccount> = emptyList())

@Serializable
internal data class ConnectDevicesResponse(val devices: List<ApiConnectDevice> = emptyList())

@Serializable
internal data class AvatarUploadResponse(val avatarUrl: String)

@Serializable
internal data class ResolveStreamResponse(val stream: ApiResolvedStream)

/** The same picture big enough for a full-width cover, when its host serves several sizes. */
fun largeCoverUrl(url: String?): String? = url
    ?.replace(Regex("=w\\d+-h\\d+"), "=w1080-h1080")
    ?.replace(Regex("/\\d+x\\d+-"), "/1000x1000-")
