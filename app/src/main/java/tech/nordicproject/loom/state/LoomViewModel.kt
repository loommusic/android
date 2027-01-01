package tech.nordicproject.loom.state

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.PowerManager
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import tech.nordicproject.loom.BuildConfig
import tech.nordicproject.loom.LoomApp
import tech.nordicproject.loom.audio.EARS
import tech.nordicproject.loom.audio.EqPreset
import tech.nordicproject.loom.audio.MixChoice
import tech.nordicproject.loom.audio.MixStyle
import tech.nordicproject.loom.data.*
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLEncoder

sealed class AppPage {
    data object Home : AppPage()
    data object Search : AppPage()
    data object Library : AppPage()
    data object Wrapped : AppPage()
    data object Settings : AppPage()
    data object LikedSongs : AppPage()
    data object CachedSongs : AppPage()
    data class Mix(val number: Int) : AppPage()
    data class Playlist(val playlistId: String) : AppPage()
    data object Import : AppPage()
    data class Artist(val browseId: String) : AppPage()
    data class Album(val browseId: String) : AppPage()
    data class ExternalPlaylist(val browseId: String) : AppPage()
}

enum class SearchTab(val label: String) {
    All("All"),
    Songs("Songs"),
    Artists("Artists"),
    Albums("Albums"),
    Playlists("Playlists"),
}

enum class LibraryTab(val label: String) {
    Playlists("All Playlists"),
    Liked("Liked Songs"),
    Recent("Recently Played"),
}

enum class StudioSheetView {
    Menu,
    AudioFx,
    Equalizer,
    VisualLyrics,
    Sleeper,
}

data class ToastMessage(
    val text: String,
    val isError: Boolean = false,
    val id: Long = System.nanoTime(),
)

/** The transition being edited, between two songs of a mixed list. */
data class MixEditor(
    val source: String,
    val from: ApiTrack,
    val to: ApiTrack,
    val error: String? = null,
)

/** A list being sorted, and the songs that have to be listened to first. */
data class MixSorting(val source: String, val heard: Int = 0, val toHear: Int = 0)

/** Order of a list before it was sorted. */
data class SortUndo(val source: String, val keys: List<String>)

/** What the server has, and what it should have. */
private class OrderSave(var saved: List<String>, var wanted: List<String>)

data class LoomUiState(
    // App lifecycle
    val splashActive: Boolean = true,
    val splashStatus: String = "Restoring your session...",
    val token: String? = null,
    val user: UserProfile? = null,

    // Auth form
    val authLoading: Boolean = false,
    val authError: String? = null,

    // Navigation
    val navStack: List<AppPage> = listOf(AppPage.Home),

    // Home & Library Data
    val playlists: List<ApiPlaylist> = emptyList(),
    val playlistCovers: Map<String, List<String>> = emptyMap(),
    val likedIds: Set<String> = emptySet(),
    val likedTracks: List<ApiTrack> = emptyList(),
    val recentTracks: List<ApiTrack> = emptyList(),
    val recommendations: List<ApiTrack> = emptyList(),
    val mixes: List<DailyMix> = emptyList(),
    val mixesLoading: Boolean = false,
    val quickPicks: List<QuickPick> = emptyList(),

    // Songs kept on the phone
    val cachedTracks: List<ApiTrack> = emptyList(),
    val cacheBytes: Long = 0L,
    /** Part of [cacheBytes] taken by songs saved ahead and not played yet. */
    val cacheAheadBytes: Long = 0L,
    val cacheLimitBytes: Long = AudioCache.DEFAULT_LIMIT,
    val saveAhead: Boolean = true,

    // Active Playlist detail
    val activePlaylist: ApiPlaylist? = null,
    val activePlaylistItems: List<ApiPlaylistItem> = emptyList(),
    val activePlaylistLoading: Boolean = false,

    // Search & Discovery
    val searchQuery: String = "",
    val searchTab: SearchTab = SearchTab.All,
    val searchLoading: Boolean = false,
    val searchError: String? = null,
    val searchResults: List<ApiTrack> = emptyList(),
    val searchBundle: YtmSearchBundle = YtmSearchBundle(),
    val recentSearches: List<String> = emptyList(),
    val activeGenre: String? = null,
    val genreTracks: List<ApiTrack> = emptyList(),
    val genreLoading: Boolean = false,

    // Artist & Collection Pages
    val activeArtist: YtmArtistDetail? = null,
    val artistLoading: Boolean = false,
    val artistError: String? = null,
    val activeCollection: YtmCollectionDetail? = null,
    val collectionLoading: Boolean = false,
    val collectionError: String? = null,

    // Library Filter
    val libraryTab: LibraryTab = LibraryTab.Playlists,

    // Import Playlist
    val importJob: ApiImportJob? = null,
    val importLoading: Boolean = false,
    val importError: String? = null,

    // Wrapped
    val wrappedPeriod: String = "30d",
    val wrapped: ApiWrapped? = null,
    val wrappedLoading: Boolean = false,

    // Settings, Appearance & Loom Connect
    val darkMode: Boolean = false,
    val accentHex: Long = SessionStore.DEFAULT_ACCENT_HEX,
    val oauthAccounts: List<ApiOAuthAccount> = emptyList(),
    val connectDevices: List<ApiConnectDevice> = emptyList(),
    val connectOnline: Boolean = false,
    val myDeviceId: String = "",
    val remoteTargetDeviceId: String? = null,
    val connectSheetOpen: Boolean = false,
    val remotePlayback: ConnectPlaybackState? = null,
    val settingsSaving: Boolean = false,
    val avatarUploading: Boolean = false,
    val ytConnected: Boolean = false,
    val ytChallenge: DeviceAuthChallenge? = null,
    val ytConnecting: Boolean = false,
    val ytSkipPromptOpen: Boolean = false,
    val ytSkipPromptDismissed: Boolean = false,

    // Playback
    val currentTrack: ApiTrack? = null,
    val queue: List<ApiTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val audioLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeat: Boolean = false,

    // Mixed playlists
    val mixSettings: MixSettings = MixSettings(),
    /** Where the queue comes from: "liked", the id of a playlist, or nothing that can be mixed. */
    val mixSource: String? = null,
    /** Next song, once its transition is ready. */
    val mixReadyId: String? = null,
    val heardSongs: Map<String, HeardSong> = emptyMap(),
    val mixEditor: MixEditor? = null,
    val mixSorting: MixSorting? = null,
    val sortUndo: SortUndo? = null,

    // Lyrics & Visual Lyrics (Completely Separate!)
    val nowPlayingOpen: Boolean = false,
    val nowPlayingShowLyrics: Boolean = false,
    val visualOpen: Boolean = false,
    val visualMode: VisualLyricsMode = VisualLyricsMode.Tunnel,
    val currentLyrics: ApiLyrics? = null,
    val lyricsLoading: Boolean = false,
    val lyricsError: String? = null,

    // Studio Tools & Sheets
    val fx: AudioFxState = AudioFxState(),
    val sleepTimerEndMs: Long? = null,
    val sleepEndOfTrack: Boolean = false,
    val sleepRemainingSecs: Long = 0L,
    val studioSheetOpen: Boolean = false,
    val studioSheetView: StudioSheetView = StudioSheetView.Menu,
    val queueSheetOpen: Boolean = false,
    val trackActionTarget: ApiTrack? = null,
    val playlistPickerTarget: ApiTrack? = null,
    val createPlaylistDialogOpen: Boolean = false,

    // Auto-Updater (GitHub Releases)
    val updateInfo: AppUpdateInfo? = null,
    val updateChecking: Boolean = false,
    val updateDownloading: Boolean = false,
    val updateProgress: Float = 0f,
    val updateApkPath: String? = null,
    val updateNeedsPermission: Boolean = false,
    val updateDismissed: Boolean = false,

    // Toast
    val toast: ToastMessage? = null,
) {
    val currentPage: AppPage get() = navStack.lastOrNull() ?: AppPage.Home
    val canGoBack: Boolean get() = navStack.size > 1
    val hasActiveSleepTimer: Boolean get() = sleepTimerEndMs != null || sleepEndOfTrack
    val remoteTargetDeviceName: String?
        get() {
            val tid = remoteTargetDeviceId ?: return null
            return connectDevices.firstOrNull { it.deviceId == tid }?.deviceName ?: "Another device"
        }
}

class LoomViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LoomApp
    private val api = app.apiClient
    private val yt = app.ytClient
    private val store = app.sessionStore
    private val audio = app.audioController
    private val loader = app.trackLoader
    private val cache = loader.cache
    private val mixer = app.songMixer

    private val myDeviceId: String = store.loadOrCreateDeviceId()

    private val _state = MutableStateFlow(
        LoomUiState(
            ytConnected = store.isYouTubeConnected(),
            darkMode = store.loadDarkMode(),
            accentHex = store.loadAccentHex(),
            myDeviceId = myDeviceId,
            cacheLimitBytes = cache.limitBytes,
            saveAhead = cache.saveAhead,
        )
    )
    val state: StateFlow<LoomUiState> = _state.asStateFlow()

    private val connectJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val resolvedArtistsCache = mutableMapOf<String, List<String>>()
    private var playRequestId = 0L
    private var playJob: Job? = null
    private var failedInARow = 0
    private var retriedId: String? = null
    private var unavailableId: String? = null
    private var plannedNext: ApiTrack? = null
    private var plannedAfter: String? = null
    private var plannedShuffle = false
    private var plannedQueue: List<ApiTrack> = emptyList()
    /** Raised when the next song has to be given to the player again. */
    private val nextLost = MutableStateFlow(0)
    private var hearJob: Job? = null
    private var sortJob: Job? = null
    /** Orders on their way to the server, by playlist. */
    private val orderSaves = HashMap<String, OrderSave>()
    private var editorJob: Job? = null
    private var trackForNewPlaylist: ApiTrack? = null
    private var saveAheadJob: Job? = null
    private var uiVisible = false
    private var lyricsRequestId = 0L
    private var pendingVisualMode: VisualLyricsMode? = null
    private var pendingSeekAfterLoadMs: Long? = null
    private var toastJob: Job? = null
    private var ytPollJob: Job? = null
    private var importPollJob: Job? = null
    private var connectClient: LoomConnectClient? = null
    private var connectCollectJob: Job? = null
    private var lastConnectSyncMs: Long = 0L

    private companion object {
        const val SAVE_AHEAD_COUNT = 24
        const val HEAR_BEFORE_MS = 14_000L
    }

    // Mixes, quick picks and what they learn from
    private var tasteUserId = ""
    private var tasteLog = TasteLog()
    private var daily = DailyMusic()
    private var playHistory: List<ApiTrack> = emptyList()
    private var playlistTracks: List<ApiTrack> = emptyList()
    private var picksSeed = System.currentTimeMillis() / 1000
    private var picksJob: Job? = null
    private var mixesJob: Job? = null
    private var mixesTriedAt = 0L
    private var extendJob: Job? = null
    private var listenedMs = 0L
    private var listenNoted = false

    init {
        audio.onTrackEnded = { handleTrackEnded() }
        audio.onAdvanced = { handleAdvanced(it) }
        audio.onNextLost = { nextLost.update { it + 1 } }
        audio.onPlaybackError = { handlePlaybackError(it) }
        audio.onExternalNext = { playNext() }
        audio.onExternalPrev = { playPrev() }

        // Collect ExoPlayer playing state & duration
        viewModelScope.launch {
            audio.isPlaying.collect { playing ->
                _state.update { it.copy(isPlaying = playing) }
            }
        }
        viewModelScope.launch {
            audio.durationMs.collect { dur ->
                if (dur > 0) _state.update { it.copy(durationMs = dur) }
            }
        }

        viewModelScope.launch {
            cache.tracks.collect { songs ->
                val ahead = songs.filter { !it.played }.sumOf { it.bytes }
                _state.update { it.copy(cachedTracks = songs.map { s -> s.track }, cacheBytes = songs.sumOf { s -> s.bytes }, cacheAheadBytes = ahead) }
            }
        }
        viewModelScope.launch(Dispatchers.IO) { cache.load() }
        viewModelScope.launch { mixer.heard.collect { songs -> _state.update { it.copy(heardSongs = songs) } } }
        viewModelScope.launch {
            combine(_state, nextLost) { st, lost ->
                NextKey(
                    queue = st.queue,
                    currentId = st.currentTrack?.id,
                    shuffle = st.shuffle,
                    stopAfter = st.repeat || st.sleepEndOfTrack || st.remoteTargetDeviceId != null,
                    loading = st.audioLoading,
                    mixSource = st.mixSource?.takeIf { st.mixSettings.source(it).on },
                    mixSettings = st.mixSettings,
                    lost = lost,
                )
            }.distinctUntilChanged().collectLatest { planNext(it) }
        }

        // Smooth 60fps position ticker (16ms when lyrics/visual open, 120ms otherwise)
        viewModelScope.launch {
            var lastTickMs = System.currentTimeMillis()
            while (isActive) {
                val st = _state.value
                val fast = uiVisible && (st.nowPlayingOpen || st.visualOpen)
                val tickMs = System.currentTimeMillis()
                // A long gap means the phone was asleep, not that music played.
                countListening((tickMs - lastTickMs).coerceIn(0L, 2_000L))
                val previousTickMs = lastTickMs
                lastTickMs = tickMs
                if (st.isPlaying && st.remoteTargetDeviceId != null) {
                    val step = (tickMs - previousTickMs).coerceIn(0L, 1_000L)
                    val nextPos = (st.positionMs + step).let { p ->
                        if (st.durationMs > 0L) p.coerceAtMost(st.durationMs) else p
                    }
                    if (nextPos != st.positionMs) {
                        _state.update { it.copy(positionMs = nextPos) }
                    }
                } else if (st.isPlaying && audio.hasLoadedMedia()) {
                    val pos = audio.currentPositionMs()
                    if (pos != st.positionMs) {
                        _state.update { it.copy(positionMs = pos) }
                    }
                    val nowMs = System.currentTimeMillis()
                    if (st.connectOnline && nowMs - lastConnectSyncMs >= 2_000L) {
                        broadcastConnectState()
                    }
                }
                // Sleep Timer (Sleeper) countdown, gentle 5s fade-out & auto-pause
                val sleepEnd = _state.value.sleepTimerEndMs
                if (sleepEnd != null) {
                    val remMs = sleepEnd - System.currentTimeMillis()
                    if (remMs <= 0L) {
                        val remoteTarget = _state.value.remoteTargetDeviceId
                        _state.update {
                            it.copy(
                                sleepTimerEndMs = null,
                                sleepRemainingSecs = 0L,
                                isPlaying = false,
                            )
                        }
                        if (remoteTarget != null) {
                            sendConnectCommand(remoteTarget, "pause")
                        } else {
                            audio.pause()
                            audio.setVolume(1.0f)
                            broadcastConnectState()
                        }
                        showToast("Sleep timer ended — playback paused")
                    } else {
                        if (remMs <= 5_000L && _state.value.isPlaying && _state.value.remoteTargetDeviceId == null) {
                            audio.setVolume((remMs.toFloat() / 5_000f).coerceIn(0f, 1f))
                        }
                        val remSecs = (remMs + 999L) / 1000L
                        if (remSecs != _state.value.sleepRemainingSecs) {
                            _state.update { it.copy(sleepRemainingSecs = remSecs) }
                        }
                    }
                }
                delay(
                    when {
                        fast && st.isPlaying -> 16L
                        uiVisible -> 120L
                        // Screen off: only the sleep timer and listening time still matter.
                        else -> 500L
                    }
                )
            }
        }

        restoreSessionOnStartup()
        viewModelScope.launch {
            delay(5_000L)
            checkForUpdates(manual = false)
        }
    }

    // ─── Startup & Auth ─────────────────────────────────────────────────────

    private fun restoreSessionOnStartup() {
        val savedToken = store.loadToken()
        if (savedToken == null) {
            _state.update { it.copy(splashActive = false) }
            return
        }
        viewModelScope.launch {
            // Opens on what was there last time, then refreshes: no waiting for the network.
            val home = withContext(Dispatchers.IO) { store.loadLastUserId()?.let(store::loadHome) }
            if (home != null) {
                _state.update {
                    it.copy(
                        token = savedToken,
                        user = home.user,
                        playlists = home.playlists,
                        playlistCovers = home.playlistCovers,
                        likedTracks = home.likedTracks,
                        likedIds = home.likedTracks.mapTo(mutableSetOf()) { t -> t.id },
                        recentTracks = home.recentTracks,
                        recommendations = home.recommendations,
                        currentTrack = home.currentTrack,
                        queue = home.queue,
                        mixSource = home.mixSource,
                        positionMs = home.positionMs,
                        durationMs = home.currentTrack?.durationMs ?: 0L,
                        splashActive = false,
                    )
                }
                playHistory = home.recentTracks
                loadTaste()
            }
            var wait = 2_000L
            while (true) {
                val me = api.fetchMe(savedToken)
                val user = me.getOrNull()
                if (user != null) {
                    _state.update { it.copy(token = savedToken, user = user, splashStatus = "Loading your library...") }
                    hydrateInitialData(savedToken, revealAfter = true)
                    return@launch
                }
                val refused = (me.exceptionOrNull() as? ApiException)?.code
                if (refused == 401 || refused == 403) {
                    store.clearToken()
                    store.saveLastUserId(null)
                    audio.stop()
                    _state.update { it.copy(splashActive = false, token = null, user = null) }
                    return@launch
                }
                // Offline, or server down: the session is still good, so keep trying.
                _state.update { it.copy(splashStatus = "No connection. Trying again...") }
                delay(wait)
                wait = (wait * 2).coerceAtMost(30_000L)
                while (!uiVisible) delay(1_000L)
            }
        }
    }

    private fun saveHome() {
        val st = _state.value
        val user = st.user ?: return
        if (st.token == null || st.splashActive) return
        store.saveLastUserId(user.id)
        val home = HomeSnapshot(
            user = user,
            playlists = st.playlists,
            playlistCovers = st.playlistCovers,
            likedTracks = st.likedTracks,
            recentTracks = st.recentTracks,
            recommendations = st.recommendations,
            currentTrack = st.currentTrack,
            queue = st.queue.take(200),
            mixSource = st.mixSource,
            positionMs = if (st.remoteTargetDeviceId == null) st.positionMs else 0L,
        )
        viewModelScope.launch(Dispatchers.IO) { store.saveHome(home) }
    }

    fun loginWithPassword(identifier: String, password: String) {
        if (identifier.isBlank() || password.isBlank()) {
            _state.update { it.copy(authError = "Please enter your email/username and password.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authLoading = true, authError = null) }
            api.loginWithPassword(identifier, password).fold(
                onSuccess = { (tok, user) ->
                    _state.update {
                        it.copy(
                            authLoading = false,
                            token = tok,
                            user = user,
                            splashActive = true,
                            splashStatus = "Loading your library...",
                        )
                    }
                    hydrateInitialData(tok, revealAfter = true)
                },
                onFailure = { e ->
                    _state.update { it.copy(authLoading = false, authError = e.message ?: "Sign in failed.") }
                },
            )
        }
    }

    fun registerWithPassword(email: String, username: String, password: String) {
        if (email.isBlank() || username.isBlank() || password.length < 6) {
            _state.update { it.copy(authError = "Fill all fields (password min. 6 characters).") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authLoading = true, authError = null) }
            api.registerWithPassword(email, username, password).fold(
                onSuccess = { (tok, user) ->
                    _state.update {
                        it.copy(
                            authLoading = false,
                            token = tok,
                            user = user,
                            splashActive = true,
                            splashStatus = "Setting up your studio...",
                        )
                    }
                    hydrateInitialData(tok, revealAfter = true)
                },
                onFailure = { e ->
                    _state.update { it.copy(authLoading = false, authError = e.message ?: "Registration failed.") }
                },
            )
        }
    }

    /**
     * Runs OAuth (Google / Discord) using a temporary loopback HTTP server + Chrome Custom Tab
     * so it works 100% identically to Desktop with zero backend changes!
     */
    fun loginWithOAuth(activityContext: Context, provider: String) {
        viewModelScope.launch {
            _state.update { it.copy(authLoading = true, authError = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
                    server.soTimeout = 90_000
                    val port = server.localPort
                    val redirectUri = "http://127.0.0.1:$port/callback"
                    val encoded = URLEncoder.encode(redirectUri, "UTF-8")
                    val authUrl = "$DEFAULT_API_URL/auth/oauth/$provider?redirect_uri=$encoded"

                    withContext(Dispatchers.Main) {
                        runCatching {
                            CustomTabsIntent.Builder().build()
                                .launchUrl(activityContext, Uri.parse(authUrl))
                        }.onFailure {
                            activityContext.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(authUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }

                    server.use { ss ->
                        ss.accept().use { socket ->
                            socket.soTimeout = 5_000
                            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                            val reqLine = reader.readLine().orEmpty()
                            val target = reqLine.split(" ").getOrNull(1).orEmpty()
                            val rawToken = Uri.parse("http://localhost$target").getQueryParameter("token")

                            val out = socket.getOutputStream()
                            if (!rawToken.isNullOrBlank()) {
                                val html = "<!DOCTYPE html><html><head><meta charset='utf-8'><meta http-equiv='refresh' content='0;url=loom://auth/done'><title>Loom</title><style>body{font-family:sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;background:#fff;color:#111}h2{color:#EE7D52}</style></head><body><div><h2>Signed in to Loom</h2><p>Returning to app...</p></div></body></html>"
                                val resp = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.toByteArray().size}\r\nConnection: close\r\n\r\n$html"
                                out.write(resp.toByteArray())
                                out.flush()
                                rawToken
                            } else {
                                val html = "<html><body><h2>Sign-in cancelled</h2></body></html>"
                                val resp = "HTTP/1.1 400 Bad Request\r\nContent-Type: text/html\r\nContent-Length: ${html.length}\r\nConnection: close\r\n\r\n$html"
                                out.write(resp.toByteArray())
                                out.flush()
                                error("Sign-in cancelled or missing token.")
                            }
                        }
                    }
                }
            }

            result.fold(
                onSuccess = { tok ->
                    completeOAuthToken(tok)
                },
                onFailure = { e ->
                    _state.update { it.copy(authLoading = false, authError = e.message ?: "OAuth failed.") }
                },
            )
        }
    }

    fun handleDeepLinkToken(token: String) {
        if (token.isBlank()) return
        viewModelScope.launch { completeOAuthToken(token) }
    }

    private suspend fun completeOAuthToken(tok: String) {
        api.fetchMe(tok).fold(
            onSuccess = { user ->
                store.saveToken(tok)
                _state.update {
                    it.copy(
                        authLoading = false,
                        token = tok,
                        user = user,
                        splashActive = true,
                        splashStatus = "Loading your library...",
                    )
                }
                hydrateInitialData(tok, revealAfter = true)
            },
            onFailure = { e ->
                _state.update { it.copy(authLoading = false, authError = e.message ?: "Failed to verify session.") }
            },
        )
    }

    fun signOut() {
        val tok = _state.value.token
        playJob?.cancel()
        playRequestId++
        stopConnectClient()
        audio.stop()
        saveAheadJob?.cancel()
        resetTaste()
        store.saveLastUserId(null)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { cache.clear() }
            if (tok != null) api.logoutRemote(tok) else store.clearToken()
            _state.value = LoomUiState(
                splashActive = false,
                ytConnected = store.isYouTubeConnected(),
                darkMode = store.loadDarkMode(),
                accentHex = store.loadAccentHex(),
                myDeviceId = myDeviceId,
                cacheLimitBytes = cache.limitBytes,
                saveAhead = cache.saveAhead,
            )
        }
    }

    // ─── Appearance & Loom Connect ──────────────────────────────────────────

    fun setDarkMode(dark: Boolean) {
        store.saveDarkMode(dark)
        _state.update { it.copy(darkMode = dark) }
    }

    fun setAccentHex(argb: Long) {
        store.saveAccentHex(argb)
        _state.update { it.copy(accentHex = argb) }
    }

    // ─── Auto-Updater (GitHub Releases + FileProvider) ──────────────────────

    fun checkForUpdates(manual: Boolean = false) {
        val st = _state.value
        if (st.updateChecking || st.updateDownloading) return
        _state.update {
            it.copy(
                updateChecking = true,
                updateDismissed = if (manual) false else it.updateDismissed,
            )
        }
        viewModelScope.launch {
            val res = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
            res.fold(
                onSuccess = { info ->
                    _state.update { it.copy(updateChecking = false) }
                    if (info != null) {
                        _state.update {
                            it.copy(
                                updateInfo = info,
                                updateDismissed = false,
                                updateNeedsPermission = false,
                            )
                        }
                        downloadAndInstallUpdate(info)
                    } else if (manual) {
                        showToast("You're up to date (v${BuildConfig.VERSION_NAME})")
                    }
                },
                onFailure = { err ->
                    _state.update { it.copy(updateChecking = false) }
                    if (manual) {
                        showToast(err.message ?: "Could not check for updates.", isError = true)
                    }
                },
            )
        }
    }

    private fun downloadAndInstallUpdate(info: AppUpdateInfo) {
        if (_state.value.updateDownloading) return
        _state.update {
            it.copy(
                updateDownloading = true,
                updateProgress = 0f,
                updateApkPath = null,
                updateNeedsPermission = false,
            )
        }
        viewModelScope.launch {
            val res = AppUpdater.downloadApk(
                context = app,
                info = info,
                currentVersion = BuildConfig.VERSION_NAME,
                onProgress = { p ->
                    _state.update { it.copy(updateProgress = p) }
                },
            )
            res.fold(
                onSuccess = { apkFile ->
                    _state.update {
                        it.copy(
                            updateDownloading = false,
                            updateProgress = 1f,
                            updateApkPath = apkFile.absolutePath,
                        )
                    }
                    triggerApkInstall(apkFile)
                },
                onFailure = { err ->
                    _state.update { it.copy(updateDownloading = false) }
                    showToast(err.message ?: "Update download failed.", isError = true)
                },
            )
        }
    }

    fun installDownloadedUpdate() {
        val path = _state.value.updateApkPath ?: return
        val file = File(path)
        if (!file.exists()) {
            _state.value.updateInfo?.let { downloadAndInstallUpdate(it) }
            return
        }
        if (!AppUpdater.canInstallPackages(app)) {
            _state.update { it.copy(updateNeedsPermission = true) }
            AppUpdater.openInstallPermissionSettings(app)
            return
        }
        _state.update { it.copy(updateNeedsPermission = false) }
        runCatching { AppUpdater.installApk(app, file) }.onFailure { err ->
            showToast(err.message ?: "Failed to open installer.", isError = true)
        }
    }

    private fun triggerApkInstall(file: File) {
        if (AppUpdater.canInstallPackages(app)) {
            _state.update { it.copy(updateNeedsPermission = false) }
            runCatching { AppUpdater.installApk(app, file) }.onFailure { err ->
                showToast(err.message ?: "Failed to open installer.", isError = true)
            }
        } else {
            _state.update { it.copy(updateNeedsPermission = true, updateDismissed = false) }
        }
    }

    fun resumePendingUpdateInstall() {
        val st = _state.value
        val path = st.updateApkPath ?: return
        if (st.updateNeedsPermission && AppUpdater.canInstallPackages(app)) {
            val file = File(path)
            if (file.exists()) {
                _state.update { it.copy(updateNeedsPermission = false) }
                runCatching { AppUpdater.installApk(app, file) }
            }
        }
    }

    fun dismissUpdateBanner() {
        _state.update { it.copy(updateDismissed = true) }
    }

    private fun startConnectClient(token: String) {
        stopConnectClient()
        val client = LoomConnectClient(token = token, deviceId = myDeviceId)
        connectClient = client
        connectCollectJob = viewModelScope.launch {
            client.events.collect { ev ->
                handleConnectEvent(ev)
            }
        }
        client.start()
    }

    private fun stopConnectClient() {
        connectCollectJob?.cancel()
        connectCollectJob = null
        connectClient?.shutdown()
        connectClient = null
        _state.update { it.copy(connectOnline = false, remotePlayback = null) }
    }

    fun setConnectSheetOpen(open: Boolean) {
        _state.update { it.copy(connectSheetOpen = open) }
        if (open) {
            refreshConnectDevices()
        }
    }

    fun broadcastConnectState() {
        val st = _state.value
        if (st.remoteTargetDeviceId != null) return
        val client = connectClient ?: return
        val dur = st.durationMs.takeIf { it > 0L } ?: st.currentTrack?.durationMs ?: 0L
        client.sendStateSync(
            ConnectPlaybackState(
                track = st.currentTrack,
                isPlaying = st.isPlaying,
                positionMs = st.positionMs,
                durationMs = dur,
                volume = 1.0f,
                shuffle = st.shuffle,
                repeat = st.repeat,
            )
        )
        lastConnectSyncMs = System.currentTimeMillis()
    }

    fun refreshConnectDevices() {
        val tok = _state.value.token ?: return
        viewModelScope.launch {
            api.fetchConnectDevices(tok).onSuccess { devs ->
                _state.update { it.copy(connectDevices = devs) }
            }
        }
    }

    fun selectConnectDevice(targetDeviceId: String) {
        val tok = _state.value.token ?: return
        _state.update { it.copy(connectSheetOpen = false) }

        if (targetDeviceId == myDeviceId) {
            val wasRemote = _state.value.remoteTargetDeviceId != null
            _state.update { it.copy(remoteTargetDeviceId = null) }
            viewModelScope.launch {
                api.transferConnectPlayback(tok, myDeviceId, play = true)
            }
            if (wasRemote) {
                val rp = _state.value.remotePlayback
                val resumeTrack = rp?.track ?: _state.value.currentTrack
                val resumePos = rp?.positionMs ?: _state.value.positionMs
                if (resumeTrack != null) {
                    val sameLoaded = audio.hasLoadedMedia() && _state.value.currentTrack?.id == resumeTrack.id
                    if (sameLoaded) {
                        audio.seekTo(resumePos)
                        _state.update { it.copy(positionMs = resumePos, isPlaying = true) }
                        audio.play()
                        broadcastConnectState()
                    } else {
                        pendingSeekAfterLoadMs = resumePos
                        playTrackLocal(resumeTrack)
                    }
                    showToast("Listening on this phone")
                }
            }
            return
        }

        // Switching playback TO another device (e.g. Loom Desktop PC)!
        val st = _state.value
        val outgoingTrack = st.currentTrack
        val outgoingPos = st.positionMs
        val outgoingQueue = st.queue.take(25)
        val targetName = st.connectDevices.firstOrNull { it.deviceId == targetDeviceId }?.deviceName ?: "device"

        // 1. Pause local audio immediately
        if (st.isPlaying || audio.hasLoadedMedia()) {
            audio.pause()
        }

        // 2. Enter Remote Controller Mode for targetDeviceId
        _state.update {
            it.copy(
                remoteTargetDeviceId = targetDeviceId,
                isPlaying = outgoingTrack != null,
            )
        }

        // 3. Push current track + exact position + queue directly via WS so target starts streaming immediately!
        if (outgoingTrack != null) {
            val payload = buildJsonObject {
                put("track", connectJson.encodeToJsonElement(outgoingTrack))
                put("queue", connectJson.encodeToJsonElement(outgoingQueue))
                put("positionMs", outgoingPos)
                put("play", true)
            }
            sendConnectCommand(targetDeviceId, "play_track", payload)
        }

        // 4. Notify server to mark target as active device
        viewModelScope.launch {
            api.transferConnectPlayback(tok, targetDeviceId, play = true)
        }
        showToast("Listening on $targetName")
    }

    fun sendConnectCommand(
        targetDeviceId: String,
        command: String,
        payload: JsonObject = buildJsonObject {},
    ) {
        val client = connectClient
        if (client != null && _state.value.connectOnline) {
            client.sendCommand(targetDeviceId, command, payload)
        } else {
            val tok = _state.value.token ?: return
            viewModelScope.launch {
                api.sendConnectCommand(tok, targetDeviceId, command, payload)
            }
        }
    }

    private fun handleConnectEvent(ev: ConnectEvent) {
        when (ev) {
            ConnectEvent.Connected -> {
                _state.update { it.copy(connectOnline = true) }
                if (_state.value.currentTrack != null) {
                    broadcastConnectState()
                }
            }

            ConnectEvent.Disconnected -> {
                _state.update { it.copy(connectOnline = false) }
            }

            is ConnectEvent.DevicesUpdated -> {
                val activeRemote = _state.value.remoteTargetDeviceId
                if (activeRemote != null && ev.devices.none { it.deviceId == activeRemote }) {
                    _state.update {
                        it.copy(
                            connectDevices = ev.devices,
                            remoteTargetDeviceId = null,
                            isPlaying = false,
                        )
                    }
                    showToast("Remote device disconnected")
                } else {
                    _state.update { it.copy(connectDevices = ev.devices) }
                }
            }

            is ConnectEvent.StateSync -> {
                val st = _state.value
                if (st.remoteTargetDeviceId == ev.fromDeviceId) {
                    val remTrack = ev.state.track
                    _state.update { cur ->
                        cur.copy(
                            remotePlayback = ev.state,
                            currentTrack = remTrack ?: cur.currentTrack,
                            isPlaying = ev.state.isPlaying,
                            positionMs = ev.state.positionMs,
                            durationMs = ev.state.durationMs.takeIf { it > 0L }
                                ?: remTrack?.durationMs ?: cur.durationMs,
                            shuffle = ev.state.shuffle,
                            repeat = ev.state.repeat,
                        )
                    }
                    if (remTrack != null && st.currentTrack?.id != remTrack.id) {
                        fetchLyricsFor(remTrack)
                    }
                } else {
                    _state.update { it.copy(remotePlayback = ev.state) }
                }
            }

            is ConnectEvent.TransferPlayback -> {
                if (ev.devices.isNotEmpty()) {
                    _state.update { it.copy(connectDevices = ev.devices) }
                }
                if (ev.targetDeviceId == myDeviceId) {
                    _state.update { it.copy(remoteTargetDeviceId = null) }
                    if (!_state.value.audioLoading) {
                        val rp = _state.value.remotePlayback
                        val remoteTrack = rp?.track
                        if (remoteTrack != null) {
                            val sameTrack = _state.value.currentTrack?.id == remoteTrack.id
                            if (sameTrack && audio.hasLoadedMedia()) {
                                audio.seekTo(rp.positionMs)
                                _state.update { it.copy(positionMs = rp.positionMs) }
                                if (ev.play && !_state.value.isPlaying) {
                                    audio.play()
                                }
                                broadcastConnectState()
                            } else {
                                pendingSeekAfterLoadMs = rp.positionMs
                                playTrackLocal(remoteTrack)
                            }
                            showToast("Playback transferred here")
                        } else if (ev.play && !_state.value.isPlaying) {
                            togglePlayPause()
                        }
                    }
                } else {
                    if (_state.value.isPlaying) {
                        audio.pause()
                    }
                    _state.update {
                        it.copy(
                            remoteTargetDeviceId = ev.targetDeviceId,
                            isPlaying = ev.play,
                        )
                    }
                }
            }

            is ConnectEvent.Command -> {
                when (ev.command) {
                    "play_track" -> {
                        _state.update { it.copy(remoteTargetDeviceId = null) }
                        val trackEl = ev.payload["track"] ?: return
                        val track = runCatching {
                            connectJson.decodeFromJsonElement<ApiTrack>(trackEl)
                        }.getOrNull() ?: return
                        val queue = ev.payload["queue"]?.let { qEl ->
                            runCatching { connectJson.decodeFromJsonElement<List<ApiTrack>>(qEl) }.getOrNull()
                        }
                        val posMs = ev.payload["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L
                        pendingSeekAfterLoadMs = if (posMs > 1200L) posMs else null
                        playTrackLocal(track, queue)
                    }
                    "play" -> {
                        _state.update { it.copy(remoteTargetDeviceId = null) }
                        if (!_state.value.isPlaying) togglePlayPause()
                    }
                    "pause" -> {
                        if (_state.value.isPlaying) {
                            audio.pause()
                            _state.update { it.copy(isPlaying = false) }
                            broadcastConnectState()
                        }
                    }
                    "next" -> {
                        _state.update { it.copy(remoteTargetDeviceId = null) }
                        playNext()
                    }
                    "prev" -> {
                        _state.update { it.copy(remoteTargetDeviceId = null) }
                        playPrev()
                    }
                    "seek" -> {
                        val ms = ev.payload["positionMs"]?.jsonPrimitive?.longOrNull ?: return
                        seekTo(ms)
                    }
                    "volume" -> {
                        val vol = ev.payload["volume"]?.jsonPrimitive?.doubleOrNull?.toFloat() ?: return
                        audio.setVolume(vol)
                        broadcastConnectState()
                    }
                    "shuffle" -> {
                        val enabled = ev.payload["enabled"]?.jsonPrimitive?.booleanOrNull ?: !_state.value.shuffle
                        _state.update { it.copy(shuffle = enabled) }
                        broadcastConnectState()
                    }
                    "repeat" -> {
                        val enabled = ev.payload["enabled"]?.jsonPrimitive?.booleanOrNull ?: !_state.value.repeat
                        _state.update { it.copy(repeat = enabled) }
                        broadcastConnectState()
                    }
                }
            }
        }
    }

    override fun onCleared() {
        stopConnectClient()
        super.onCleared()
    }

    // ─── Initial Hydration (Home, Playlists, Likes, History, Recommendations) ─

    private fun dedupTracks(tracks: List<ApiTrack>): List<ApiTrack> {
        val seen = mutableSetOf<String>()
        return tracks.filter { seen.add(it.id) }
    }

    private fun hydrateInitialData(token: String, revealAfter: Boolean) {
        if (connectClient == null) {
            startConnectClient(token)
        }
        viewModelScope.launch {
            coroutineScope {
                val plDef = async { api.fetchPlaylists(token).getOrNull() }
                val likesDef = async { api.fetchLikes(token).getOrNull() }
                val histDef = async { api.fetchHistory(token).getOrNull() }
                val recDef = async { api.fetchRecommendations(token).getOrNull() }
                val accDef = async { api.fetchOAuthAccounts(token).getOrDefault(emptyList()) }
                val devDef = async { api.fetchConnectDevices(token).getOrDefault(emptyList()) }

                val playlists = plDef.await() ?: _state.value.playlists
                val rawLikes = likesDef.await()
                playHistory = histDef.await() ?: playHistory
                val recent = dedupTracks(listOfNotNull(_state.value.currentTrack?.takeIf { _state.value.isPlaying }) + playHistory).take(20)
                var recs = dedupTracks(recDef.await() ?: _state.value.recommendations)
                val accounts = accDef.await()
                val devices = devDef.await()

                val likedIds = rawLikes?.map { it.targetId }?.toSet() ?: _state.value.likedIds
                val likedTracks = rawLikes?.map { like ->
                    val m = like.metadata
                    val title = m?.get("title")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: "Liked track"
                    val artists = m?.get("artists")?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        ?: emptyList()
                    ApiTrack(
                        id = like.targetId,
                        title = title,
                        artists = artists,
                        album = m?.get("album")?.jsonPrimitive?.contentOrNull,
                        durationMs = m?.get("durationMs")?.jsonPrimitive?.longOrNull ?: 0L,
                        coverUrl = m?.get("coverUrl")?.jsonPrimitive?.contentOrNull,
                    )
                } ?: _state.value.likedTracks

                // If API recommendations are sparse, enrich with real YouTube Music Radio from top seed!
                if (recs.size < 6) {
                    val seed = recent.firstOrNull() ?: likedTracks.firstOrNull()
                    if (seed != null) {
                        val radio = yt.fetchRadioTracks(seed, 16)
                        radio.forEach { (vid, tr) -> loader.rememberVideo(tr.id, vid) }
                        recs = dedupTracks(recs + radio.map { it.second })
                    }
                }

                val restoredTrack = _state.value.currentTrack ?: recent.firstOrNull() ?: likedTracks.firstOrNull()
                _state.update { st ->
                    st.copy(
                        playlists = playlists,
                        likedIds = likedIds,
                        likedTracks = likedTracks.arranged(st.mixSettings.likedOrder, newFirst = true) { it.id },
                        recentTracks = recent,
                        recommendations = recs,
                        oauthAccounts = accounts,
                        connectDevices = devices,
                        currentTrack = restoredTrack,
                        durationMs = if (st.durationMs > 0L) st.durationMs else restoredTrack?.durationMs ?: 0L,
                        splashActive = if (revealAfter) false else st.splashActive,
                    )
                }

                loadTaste()

                // Preload lyrics for the restored track automatically so Visual Lyrics is ready immediately!
                if (restoredTrack != null && _state.value.currentLyrics == null) {
                    fetchLyricsFor(restoredTrack)
                }

                // Playlists give their mosaic covers, and their songs sharpen the mixes
                val inPlaylists = playlists.take(12).map { pl ->
                    async {
                        val tracks = api.fetchPlaylistDetail(token, pl.id).getOrNull()?.second.orEmpty().map { it.track }
                        val covers = tracks.mapNotNull { it.coverUrl }.distinct().take(4)
                        if (covers.isNotEmpty()) {
                            _state.update { st -> st.copy(playlistCovers = st.playlistCovers + (pl.id to covers)) }
                        }
                        tracks
                    }
                }
                playlistTracks = inPlaylists.awaitAll().flatten()
                refreshPicks()
                refreshMixes()
                saveHome()
                saveAhead()
            }
        }
    }

    // ─── Daily Mixes, Quick Picks & Endless Queue ───────────────────────────

    /** The saved mixes of this listener show at once, yesterday's included. */
    private suspend fun loadTaste() {
        val userId = _state.value.user?.id ?: return
        if (userId != tasteUserId) {
            val (log, saved) = withContext(Dispatchers.IO) { store.loadTasteLog(userId) to store.loadDailyMusic(userId) }
            tasteUserId = userId
            tasteLog = log
            daily = saved
            val mixing = withContext(Dispatchers.IO) { store.loadMixing(userId) }
            _state.update { st ->
                st.copy(
                    mixes = saved.mixes,
                    mixSettings = mixing,
                    likedTracks = st.likedTracks.arranged(mixing.likedOrder, newFirst = true) { it.id },
                )
            }
        }
        refreshPicks()
    }

    private fun resetTaste() {
        picksJob?.cancel()
        mixesJob?.cancel()
        extendJob?.cancel()
        tasteUserId = ""
        tasteLog = TasteLog()
        daily = DailyMusic()
        playHistory = emptyList()
        playlistTracks = emptyList()
        mixesTriedAt = 0L
        listenedMs = 0L
        listenNoted = false
    }

    private fun taste(topArtists: List<ApiWrappedTopArtist>, topTracks: List<ApiWrappedTopTrack>) =
        Taste(playHistory, _state.value.likedTracks, playlistTracks, topArtists, topTracks, tasteLog)

    private fun refreshPicks() {
        picksJob?.cancel()
        picksJob = viewModelScope.launch {
            val source = daily
            val recs = _state.value.recommendations
            val picks = withContext(Dispatchers.Default) {
                taste(source.topArtists, source.topTracks).quickPicks(source.fresh, recs, picksSeed, 12)
            }
            _state.update { it.copy(quickPicks = picks) }
        }
    }

    fun newQuickPicks() {
        picksSeed++
        refreshPicks()
    }

    /** Builds today's mixes once a day. Yesterday's stay on screen until the new ones are ready. */
    fun refreshMixes() {
        val token = _state.value.token ?: return
        val userId = tasteUserId
        val day = mixDay()
        val now = System.currentTimeMillis()
        val done = daily.day == day && daily.mixes.isNotEmpty()
        val nothing = playHistory.isEmpty() && playlistTracks.isEmpty() && _state.value.likedTracks.isEmpty()
        if (userId.isEmpty() || done || nothing || mixesJob?.isActive == true || now - mixesTriedAt < 300_000L) return
        mixesTriedAt = now
        mixesJob = viewModelScope.launch {
            _state.update { it.copy(mixesLoading = true) }
            try {
                val month = api.fetchWrapped(token, "30d").getOrNull() ?: ApiWrapped()
                val taste = withContext(Dispatchers.Default) { taste(month.topArtists, month.topTracks) }
                val radios = coroutineScope {
                    taste.seeds(day).map { seed ->
                        async { Radio(seed, fetchRadio(seed, 40)) }
                    }.awaitAll()
                }
                val built = withContext(Dispatchers.Default) {
                    taste.build(radios, day, month.topArtists, month.topTracks)
                }
                if (built.mixes.isNotEmpty()) {
                    daily = built
                    _state.update { it.copy(mixes = built.mixes) }
                    refreshPicks()
                    withContext(Dispatchers.IO) { store.saveDailyMusic(userId, built) }
                } else if (_state.value.mixes.isEmpty()) {
                    // No radio reachable: not saved, so the next visit to Home tries again.
                    val offline = withContext(Dispatchers.Default) { taste.buildOffline(day) }
                    _state.update { it.copy(mixes = offline) }
                }
            } finally {
                _state.update { it.copy(mixesLoading = false) }
            }
        }
    }

    private suspend fun fetchRadio(seed: ApiTrack, limit: Int): List<ApiTrack> {
        val radio = runCatching { yt.fetchRadioTracks(seed, limit) }.getOrDefault(emptyList())
        return radio.map { it.second }
    }

    private fun noteListen(track: ApiTrack, skipped: Boolean) {
        val userId = tasteUserId.ifEmpty { return }
        tasteLog = tasteLog.note(track, skipped)
        val log = tasteLog
        viewModelScope.launch(Dispatchers.IO) { store.saveTasteLog(userId, log) }
    }

    /** Thirty seconds heard, or half of a short song, count as a play. */
    private fun countListening(elapsedMs: Long) {
        val st = _state.value
        val track = st.currentTrack ?: return
        if (!st.isPlaying || st.audioLoading || st.remoteTargetDeviceId != null || listenNoted) return
        listenedMs += elapsedMs
        val half = st.durationMs / 2
        if (listenedMs < if (half > 1_000L) minOf(half, 30_000L) else 30_000L) return
        listenNoted = true
        noteListen(track, skipped = false)
        extendQueue()
    }

    /** Called right before [next] replaces the current track: leaving early is a skip. */
    private fun closeListening(next: ApiTrack) {
        val cur = _state.value.currentTrack
        if (cur != null && cur.id != next.id && !listenNoted && listenedMs > 2_000L) noteListen(cur, skipped = true)
        listenedMs = 0L
        listenNoted = false
    }

    /** Near the end of the queue, adds songs close to the last one so the music never loops. */
    private fun extendQueue() {
        val st = _state.value
        val at = st.queue.indexOfFirst { it.id == st.currentTrack?.id }
        if (st.shuffle || st.repeat || at < 0 || st.queue.lastIndex - at > 2 || extendJob?.isActive == true) return
        val last = st.queue.last()
        extendJob = viewModelScope.launch {
            val more = queueContinuation(fetchRadio(last, 30), st.queue, tasteLog)
            // Another queue may have started meanwhile.
            _state.update { if (it.queue.lastOrNull()?.id == last.id) it.copy(queue = it.queue + more) else it }
        }
    }

    /** Main button of the home page: all of today's mixes, blended. */
    fun homeQueue(): List<ApiTrack> {
        val st = _state.value
        return blendMixes(st.mixes, 40)
            .ifEmpty { st.quickPicks.map { it.track } }
            .ifEmpty { st.recentTracks }
    }

    /** Mixes are ordered on purpose: they start unshuffled. */
    fun playInOrder(tracks: List<ApiTrack>) {
        val first = tracks.firstOrNull() ?: return
        _state.update { it.copy(shuffle = false) }
        playTrack(first, tracks)
    }

    // ─── Mixed Playlists ────────────────────────────────────────────────────

    private fun mixList(source: String): List<ApiTrack> {
        val st = _state.value
        return when (source) {
            MixSettings.LIKED -> st.likedTracks
            st.activePlaylist?.id -> st.activePlaylistItems.map { it.track }
            else -> emptyList()
        }
    }

    private fun saveMixing(change: (MixSettings) -> MixSettings) {
        _state.update { it.copy(mixSettings = change(it.mixSettings)) }
        val st = _state.value
        val userId = st.user?.id ?: return
        viewModelScope.launch(Dispatchers.IO) { store.saveMixing(userId, st.mixSettings) }
    }

    fun setMixOn(source: String, on: Boolean) {
        saveMixing { it.with(source, it.source(source).copy(on = on)) }
        if (!on) return
        // The list may be playing already, started before mixing was turned on.
        val st = _state.value
        if (st.mixSource == null && st.queue.isNotEmpty()) {
            val ids = mixList(source).mapTo(HashSet()) { it.id }
            if (st.queue.take(50).all { it.id in ids }) _state.update { it.copy(mixSource = source) }
        }
        hearSource(source)
    }

    fun setMixStyle(source: String, style: MixStyle) =
        saveMixing { it.with(source, it.source(source).let { s -> s.copy(choice = s.choice.copy(style = style)) }) }

    /** Finds the tempo and key of the songs of a mixed list that are on this phone, one at a time. */
    private fun hearSource(source: String) {
        hearJob?.cancel()
        if (!_state.value.mixSettings.source(source).on) return
        hearJob = viewModelScope.launch {
            val list = mixList(source)
            mixer.recall(list.map { it.id })
            val power = app.getSystemService(PowerManager::class.java)
            for (track in list) {
                if (_state.value.heardSongs[track.id]?.complete == true || !cache.contains(track.id)) continue
                while (_state.value.audioLoading) delay(1_000L)
                if (!uiVisible || power?.isPowerSaveMode == true) return@launch
                mixer.hear(track)
                delay(500L)
            }
        }
    }

    // ─── Order of a list ────────────────────────────────────────────────────

    /** Songs of a list with what identifies each row. */
    private fun keyedList(source: String): List<Pair<String, ApiTrack>> {
        val st = _state.value
        return when (source) {
            MixSettings.LIKED -> st.likedTracks.map { it.id to it }
            st.activePlaylist?.id -> st.activePlaylistItems.map { it.effectiveId to it.track }
            else -> emptyList()
        }
    }

    /** Puts a list that had the order [old] in the order [new], on screen, in the queue and for good. */
    private fun setOrder(source: String, old: List<String>, new: List<String>) {
        val before = mixList(source).map { it.id }
        if (source == MixSettings.LIKED) {
            _state.update { st -> st.copy(likedTracks = st.likedTracks.arranged(new, newFirst = true) { it.id }) }
            saveMixing { it.copy(likedOrder = _state.value.likedTracks.map { t -> t.id }) }
        } else {
            var wanted = new
            if (_state.value.activePlaylist?.id == source) {
                _state.update { st -> st.copy(activePlaylistItems = st.activePlaylistItems.arranged(new, newFirst = false) { it.effectiveId }) }
                wanted = _state.value.activePlaylistItems.map { it.effectiveId }
            }
            val save = orderSaves[source]
            if (save != null) {
                save.wanted = wanted
            } else {
                orderSaves[source] = OrderSave(old, wanted)
                saveOrder(source)
            }
        }
        // What plays next follows the list, when it is the one being played as it was.
        val after = mixList(source)
        _state.update { st -> if (before.isNotEmpty() && st.queue.map { it.id } == before) st.copy(queue = after) else st }
    }

    /** Brings the server to the wanted order, one change after the other. */
    private fun saveOrder(playlist: String) {
        val token = _state.value.token ?: return
        viewModelScope.launch {
            while (true) {
                val save = orderSaves[playlist] ?: return@launch
                if (save.saved == save.wanted) break
                val goal = save.wanted
                val error = sendOrder(token, playlist, save.saved, goal).exceptionOrNull()
                if (error == null) {
                    // Songs may have been taken out meanwhile.
                    save.saved = goal.filter { it in save.wanted }
                    continue
                }
                orderSaves -= playlist
                showToast(error.message ?: "The new order could not be saved.", isError = true)
                // Shows what the server really has.
                if (_state.value.activePlaylist?.id == playlist) {
                    _state.update { it.copy(sortUndo = null) }
                    fetchPlaylistDetail(playlist)
                }
                return@launch
            }
            orderSaves -= playlist
        }
    }

    private suspend fun sendOrder(token: String, playlist: String, saved: List<String>, wanted: List<String>): Result<Unit> {
        val moves = withContext(Dispatchers.Default) { orderMoves(saved, wanted) }
        if (moves.size > 2) {
            val done = api.orderPlaylist(token, playlist, wanted).getOrElse { return Result.failure(it) }
            if (done) return Result.success(Unit)
        }
        moves.forEachIndexed { i, (from, to) ->
            // The server takes two requests per second.
            if (i > 1) delay(900L)
            api.moveInPlaylist(token, playlist, from, to).onFailure { return Result.failure(it) }
        }
        return Result.success(Unit)
    }

    fun moveSong(source: String, from: Int, to: Int) {
        val old = keyedList(source).map { it.first }
        if (from == to || from !in old.indices || to !in old.indices) return
        _state.update { it.copy(sortUndo = null) }
        setOrder(source, old, old.toMutableList().apply { add(to, removeAt(from)) })
    }

    /** Listens to the songs Loom does not know yet, then puts each one before the one it mixes best into. */
    fun sortForMixing(source: String) {
        val list = keyedList(source)
        if (list.size < 3) return showToast("Sorting takes at least three songs.")
        sortJob?.cancel()
        // One listener at a time.
        hearJob?.cancel()
        _state.update { it.copy(mixSorting = MixSorting(source), sortUndo = null) }
        sortJob = viewModelScope.launch {
            val tracks = list.map { it.second }
            mixer.recall(tracks.map { it.id })
            val missing = tracks.distinctBy { it.id }.filter { mixer.heard.value[it.id]?.analysis?.ears != EARS }
            _state.update { it.copy(mixSorting = MixSorting(source, 0, missing.size)) }
            for (two in missing.chunked(2)) {
                two.map { track ->
                    launch {
                        mixer.hear(track)
                        ensureActive()
                        _state.update { st -> st.copy(mixSorting = st.mixSorting?.let { it.copy(heard = it.heard + 1) }) }
                    }
                }.joinAll()
            }
            val unknown = tracks.count { it.id !in mixer.heard.value }
            if (tracks.size - unknown < 3) {
                _state.update { it.copy(mixSorting = null) }
                return@launch showToast("Loom could not listen to these songs. Try again in a moment.", isError = true)
            }
            val order = mixer.bestOrder(tracks, _state.value.mixSettings.source(source).choice)
            val old = list.map { it.first }
            _state.update { it.copy(mixSorting = null, sortUndo = SortUndo(source, old)) }
            setOrder(source, old, order.map { old[it] })
            if (unknown > 0) showToast("${if (unknown == 1) "1 song" else "$unknown songs"} could not be read and went to the end.")
        }
    }

    fun stopSorting() {
        sortJob?.cancel()
        _state.update { it.copy(mixSorting = null) }
    }

    fun undoSort() {
        val undo = _state.value.sortUndo ?: return
        _state.update { it.copy(sortUndo = null) }
        setOrder(undo.source, keyedList(undo.source).map { it.first }, undo.keys)
    }

    fun keepSort() = _state.update { it.copy(sortUndo = null) }

    /** Liked Songs as the server gives them: the last one liked first. */
    fun newestLikedFirst() {
        saveMixing { it.copy(likedOrder = emptyList()) }
        _state.update { it.copy(sortUndo = null) }
        _state.value.token?.let { hydrateInitialData(it, revealAfter = false) }
    }

    fun openMixEditor(source: String, from: ApiTrack, to: ApiTrack) {
        _state.update { it.copy(mixEditor = MixEditor(source, from, to)) }
        editorJob?.cancel()
        editorJob = viewModelScope.launch {
            for (track in listOf(from, to)) {
                mixer.hear(track).onFailure { e ->
                    _state.update { it.copy(mixEditor = it.mixEditor?.copy(error = e.message ?: "Could not read this song.")) }
                    return@launch
                }
            }
        }
    }

    fun closeMixEditor() {
        editorJob?.cancel()
        _state.update { it.copy(mixEditor = null) }
    }

    /** Null goes back to what the whole list does. */
    fun setMixChoice(choice: MixChoice?) {
        val ed = _state.value.mixEditor ?: return
        saveMixing { it.with(ed.source, ed.from.id, ed.to.id, choice) }
    }

    /** Plays the list from a few seconds before the transition, at [outMs] in the first song. */
    fun hearTransition(outMs: Long) {
        val ed = _state.value.mixEditor ?: return
        if (_state.value.remoteTargetDeviceId != null) {
            showToast("Transitions are played on this phone only.", isError = true)
            return
        }
        closeMixEditor()
        _state.update { it.copy(shuffle = false) }
        // Time for the transition to be built, unless the song is short.
        pendingSeekAfterLoadMs = (outMs - HEAR_BEFORE_MS).coerceAtLeast(0L)
        playTrack(ed.from, mixList(ed.source).ifEmpty { listOf(ed.from, ed.to) }, ed.source)
    }

    // ─── Navigation ─────────────────────────────────────────────────────────

    fun navigate(page: AppPage, clearStack: Boolean = false) {
        _state.update { st ->
            val nextStack = if (clearStack) listOf(page)
            else if (st.currentPage == page) st.navStack
            else (st.navStack + page).takeLast(24)
            st.copy(navStack = nextStack, nowPlayingOpen = false, visualOpen = false)
        }
        when (page) {
            is AppPage.Home -> refreshMixes()
            is AppPage.Playlist -> fetchPlaylistDetail(page.playlistId)
            is AppPage.Artist -> fetchArtistDetail(page.browseId)
            is AppPage.Album -> fetchCollectionDetail(page.browseId)
            is AppPage.ExternalPlaylist -> fetchCollectionDetail(page.browseId)
            is AppPage.Wrapped -> if (_state.value.wrapped == null) loadWrapped(_state.value.wrappedPeriod)
            is AppPage.Settings -> refreshSettingsMeta()
            is AppPage.LikedSongs -> hearSource(MixSettings.LIKED)
            else -> {}
        }
    }

    fun goBack(): Boolean {
        val st = _state.value
        if (st.studioSheetOpen) {
            _state.update { it.copy(studioSheetOpen = false) }
            return true
        }
        if (st.queueSheetOpen) {
            _state.update { it.copy(queueSheetOpen = false) }
            return true
        }
        if (st.visualOpen) {
            _state.update { it.copy(visualOpen = false) }
            return true
        }
        if (st.nowPlayingOpen) {
            _state.update { it.copy(nowPlayingOpen = false) }
            return true
        }
        if (st.navStack.size > 1) {
            _state.update { it.copy(navStack = it.navStack.dropLast(1)) }
            return true
        }
        return false
    }

    // ─── Search, Discovery, Artist, Album, Genres ───────────────────────────

    fun updateSearchQuery(q: String) {
        _state.update { it.copy(searchQuery = q) }
    }

    fun setSearchTab(tab: SearchTab) {
        _state.update { it.copy(searchTab = tab) }
    }

    fun runSearch(query: String = _state.value.searchQuery) {
        val q = query.trim()
        val token = _state.value.token ?: return
        if (q.isEmpty()) return
        _state.update { st ->
            val recent = (listOf(q) + st.recentSearches.filterNot { it.equals(q, true) }).take(8)
            st.copy(
                searchQuery = q,
                recentSearches = recent,
                searchLoading = true,
                searchError = null,
                activeGenre = null,
            )
        }
        viewModelScope.launch {
            coroutineScope {
                val songsDef = async { api.searchTracks(token, q) }
                val richDef = async { yt.searchRichEntities(q) }
                val ytmSongsDef = async { yt.searchYtmSongsMeta(q) }
                val songsRes = songsDef.await()
                val bundle = richDef.await()
                val ytmSongs = ytmSongsDef.await()
                val enrichedSongs = yt.enrichTracksFromYtm(
                    songsRes.getOrDefault(emptyList()),
                    ytmSongs,
                ).map { t ->
                    if (t.artists.size > 1) {
                        resolvedArtistsCache[t.id] = t.artists
                        t
                    } else {
                        val cached = resolvedArtistsCache[t.id]
                        if (cached != null && cached.size > t.artists.size) t.copy(artists = cached) else t
                    }
                }
                _state.update { st ->
                    st.copy(
                        searchLoading = false,
                        searchBundle = bundle,
                        searchResults = enrichedSongs,
                        searchError = songsRes.exceptionOrNull()?.message,
                    )
                }
            }
        }
    }

    fun browseGenre(genre: String) {
        _state.update { it.copy(activeGenre = genre, genreLoading = true, genreTracks = emptyList()) }
        viewModelScope.launch {
            val items = yt.fetchGenreTracks(genre, 20)
            items.forEach { (vid, tr) -> loader.rememberVideo(tr.id, vid) }
            _state.update {
                it.copy(genreLoading = false, genreTracks = items.map { p -> p.second })
            }
        }
    }

    fun clearActiveGenre() {
        _state.update { it.copy(activeGenre = null, genreTracks = emptyList()) }
    }

    private suspend fun enrichArtistTopSongs(token: String?, detail: YtmArtistDetail): YtmArtistDetail {
        if (token.isNullOrBlank() || detail.name.isBlank()) return detail
        val catTracks = api.searchTracks(token, detail.name).getOrNull().orEmpty()
        if (catTracks.isEmpty()) return detail
        val artistLow = detail.name.lowercase()
        fun norm(s: String): String =
            s.lowercase().substringBefore("(").substringBefore("[").replace(Regex("[^\\p{L}\\p{N}]"), "")
        val seen = detail.topSongs.map { norm(it.title) }.toMutableSet()
        val extra = mutableListOf<ApiTrack>()
        for (ct in catTracks) {
            val matchesArtist = ct.artists.any { a ->
                val al = a.lowercase()
                al == artistLow || al.contains(artistLow) || artistLow.contains(al)
            }
            if (!matchesArtist) continue
            val nt = norm(ct.title)
            if (nt.isNotEmpty() && seen.add(nt)) {
                extra.add(ct)
            }
        }
        return if (extra.isEmpty()) detail else detail.copy(topSongs = detail.topSongs + extra)
    }

    fun openArtistByName(name: String) {
        val clean = name.trim()
        if (clean.isEmpty() || clean.equals("Unknown artist", true)) return
        val tok = _state.value.token
        _state.update {
            it.copy(
                artistLoading = true,
                artistError = null,
                activeArtist = null,
                nowPlayingOpen = false,
                visualOpen = false,
                navStack = (it.navStack + AppPage.Artist("name:$clean")).takeLast(24),
            )
        }
        viewModelScope.launch {
            yt.fetchArtistByName(clean).fold(
                onSuccess = { rawDetail ->
                    val detail = enrichArtistTopSongs(tok, rawDetail)
                    detail.topSongs.forEach { tr ->
                        if (tr.id.startsWith("yt:")) loader.rememberVideo(tr.id, tr.id.removePrefix("yt:"))
                    }
                    _state.update { it.copy(artistLoading = false, activeArtist = detail) }
                },
                onFailure = { e ->
                    _state.update { it.copy(artistLoading = false, artistError = e.message ?: "Artist not found.") }
                },
            )
        }
    }

    private fun fetchArtistDetail(browseId: String) {
        if (browseId.startsWith("name:")) return
        val tok = _state.value.token
        _state.update { it.copy(artistLoading = true, artistError = null, activeArtist = null) }
        viewModelScope.launch {
            yt.fetchArtistDetail(browseId).fold(
                onSuccess = { rawDetail ->
                    val detail = enrichArtistTopSongs(tok, rawDetail)
                    detail.topSongs.forEach { tr ->
                        if (tr.id.startsWith("yt:")) loader.rememberVideo(tr.id, tr.id.removePrefix("yt:"))
                    }
                    _state.update { it.copy(artistLoading = false, activeArtist = detail) }
                },
                onFailure = { e ->
                    _state.update { it.copy(artistLoading = false, artistError = e.message ?: "Failed to load artist.") }
                },
            )
        }
    }

    private fun fetchCollectionDetail(browseId: String) {
        _state.update { it.copy(collectionLoading = true, collectionError = null, activeCollection = null) }
        viewModelScope.launch {
            yt.fetchCollectionDetail(browseId).fold(
                onSuccess = { detail ->
                    detail.tracks.forEach { tr ->
                        if (tr.id.startsWith("yt:")) loader.rememberVideo(tr.id, tr.id.removePrefix("yt:"))
                    }
                    _state.update { it.copy(collectionLoading = false, activeCollection = detail) }
                },
                onFailure = { e ->
                    _state.update { it.copy(collectionLoading = false, collectionError = e.message ?: "Failed to load collection.") }
                },
            )
        }
    }

    // ─── Playback, Search Auto-Radio Queue & Transport ──────────────────────

    fun playTrackWithSimilarQueue(track: ApiTrack) {
        playTrack(track, newQueue = listOf(track))
        val targetId = track.id
        viewModelScope.launch {
            val similar = yt.fetchRadioTracks(track, 18)
            if (similar.isNotEmpty() && _state.value.currentTrack?.id == targetId) {
                similar.forEach { (vid, tr) -> loader.rememberVideo(tr.id, vid) }
                val tracks = similar.map { it.second }.filter { it.id != targetId }
                _state.update { st ->
                    st.copy(queue = listOf(track) + tracks)
                }
            }
        }
    }

    fun startTrackRadio(track: ApiTrack) {
        showToast("Starting ${track.title} Radio...")
        playTrackWithSimilarQueue(track)
    }

    fun playShuffled(tracks: List<ApiTrack>, source: String? = null) {
        if (tracks.isEmpty()) return
        val shuffled = tracks.shuffled()
        _state.update { it.copy(shuffle = true) }
        playTrack(shuffled.first(), newQueue = shuffled, source = source)
    }

    /** [source] says where [newQueue] comes from, for the lists that can be mixed. */
    fun playTrack(track: ApiTrack, newQueue: List<ApiTrack>? = null, source: String? = null) {
        if (newQueue != null) _state.update { it.copy(mixSource = source) }
        val remoteTarget = _state.value.remoteTargetDeviceId
        if (remoteTarget != null) {
            val sendQueue = (newQueue ?: _state.value.queue).take(25)
            _state.update { st ->
                st.copy(
                    currentTrack = track,
                    queue = newQueue ?: st.queue,
                    isPlaying = true,
                    positionMs = 0L,
                    durationMs = track.durationMs,
                    currentLyrics = null,
                    lyricsError = null,
                )
            }
            fetchLyricsFor(track)
            val payload = buildJsonObject {
                put("track", connectJson.encodeToJsonElement(track))
                put("queue", connectJson.encodeToJsonElement(sendQueue))
                put("positionMs", 0L)
                put("play", true)
            }
            sendConnectCommand(remoteTarget, "play_track", payload)
            return
        }
        playTrackLocal(track, newQueue)
    }

    private fun playTrackLocal(rawTrack: ApiTrack, newQueue: List<ApiTrack>? = null) {
        if (_state.value.token == null) return
        playRequestId++
        val reqId = playRequestId

        // Immediately split combined artist strings / extract "(feat. ...)" or cached YTM featuring artists
        val parsedArtists = yt.extractFeatArtists(rawTrack.title, rawTrack.artists)
        val cachedArtists = resolvedArtistsCache[rawTrack.id]
        val bestInitialArtists = listOfNotNull(rawTrack.artists, parsedArtists, cachedArtists)
            .maxByOrNull { it.size } ?: rawTrack.artists
        val track = if (bestInitialArtists.size > rawTrack.artists.size) {
            rawTrack.copy(artists = bestInitialArtists)
        } else {
            rawTrack
        }

        resetTemporaryFx()
        enterTrack(track, newQueue)
        val resumePos = pendingSeekAfterLoadMs?.takeIf { it > 1_200L } ?: 0L
        pendingSeekAfterLoadMs = null
        if (resumePos > 0L) _state.update { it.copy(positionMs = resumePos) }
        // Handed over before the download: the player waits for it and the service stays alive.
        audio.playTrack(track, resumePos)
        awaitAudio(track, reqId)
    }

    /** Shows [track] as the current one. Its audio may still be on the way. */
    private fun enterTrack(track: ApiTrack, newQueue: List<ApiTrack>?) {
        closeListening(track)
        _state.update { st ->
            val recent = (listOf(track) + st.recentTracks.filterNot { it.id == track.id }).take(30)
            st.copy(
                currentTrack = track,
                queue = newQueue ?: st.queue,
                recentTracks = recent,
                audioLoading = !cache.contains(track.id),
                positionMs = 0L,
                durationMs = track.durationMs,
                currentLyrics = null,
                lyricsError = null,
            )
        }
        fetchLyricsFor(track)
    }

    /** Follows the download the player is waiting for, then updates what the screen shows. */
    private fun awaitAudio(track: ApiTrack, reqId: Long) {
        playJob?.cancel()
        playJob = viewModelScope.launch {
            loader.quality = _state.value.user?.preferences?.audioQuality ?: "high"
            val result = loader.load(track)
            if (playRequestId != reqId) return@launch
            result.fold(
                onSuccess = { loaded ->
                    failedInARow = 0
                    unavailableId = null
                    withContext(Dispatchers.IO) { cache.markPlaying(track.id) }
                    if (playRequestId != reqId) return@launch
                    if (loaded.isPartialPreview) {
                        if (!_state.value.ytConnected && !_state.value.ytSkipPromptDismissed) {
                            _state.update { it.copy(ytSkipPromptOpen = true) }
                        } else {
                            showToast("Stream was throttled by YouTube (partial audio).", isError = true)
                        }
                    }
                    val artists = loaded.resolvedArtists
                    if (artists.size > track.artists.size) resolvedArtistsCache[track.id] = artists
                    _state.update { st ->
                        val upd: (ApiTrack) -> ApiTrack = { t ->
                            if (t.id == track.id && artists.size > t.artists.size) t.copy(artists = artists) else t
                        }
                        st.copy(
                            audioLoading = false,
                            currentTrack = st.currentTrack?.let(upd),
                            recentTracks = st.recentTracks.map(upd),
                            queue = st.queue.map(upd),
                            searchResults = st.searchResults.map(upd),
                            likedTracks = st.likedTracks.map(upd),
                            recommendations = st.recommendations.map(upd),
                            durationMs = if (st.durationMs <= 0L && loaded.durationMs > 0L) loaded.durationMs else st.durationMs,
                        )
                    }
                    broadcastConnectState()
                    val token = _state.value.token
                    if (token != null && !track.id.startsWith("yt:")) {
                        launch { api.recordHistory(token, track, 15_000L) }
                    }
                },
                onFailure = { e ->
                    failedInARow++
                    unavailableId = track.id
                    val st = _state.value
                    _state.update {
                        it.copy(
                            audioLoading = false,
                            isPlaying = false,
                            ytSkipPromptOpen = if (!it.ytConnected && !it.ytSkipPromptDismissed) true else it.ytSkipPromptOpen,
                        )
                    }
                    showToast(e.message ?: "Could not play track.", isError = true)
                    // One missing song must not stop the music, least of all with the screen off.
                    if (st.queue.size > 1 && !st.repeat && failedInARow <= 3) {
                        // Time to read the message, when someone is looking.
                        if (uiVisible) delay(1_200L)
                        if (playRequestId == reqId) playNext()
                    }
                },
            )
        }
    }

    /** The player went on by itself to the song prepared by [planNext]. */
    private fun handleAdvanced(trackId: String) {
        val st = _state.value
        val track = plannedNext?.takeIf { it.id == trackId }
            ?: st.queue.firstOrNull { it.id == trackId }
            ?: loader.track(trackId)
            ?: return
        playRequestId++
        resetTemporaryFx()
        enterTrack(track, null)
        // A mixed song is already well under way.
        _state.update { it.copy(positionMs = audio.currentPositionMs()) }
        awaitAudio(track, playRequestId)
    }

    /** A damaged file is thrown away and fetched once more. */
    private fun handlePlaybackError(trackId: String) {
        val cur = _state.value.currentTrack?.takeIf { it.id == trackId } ?: return
        // A song that could not be downloaded is already dealt with where it was asked for.
        if (_state.value.audioLoading || unavailableId == trackId) return
        if (!cache.contains(trackId) || retriedId == trackId) {
            showToast("Could not play \"${cur.title}\".", isError = true)
            if (_state.value.queue.size > 1) playNext()
            return
        }
        retriedId = trackId
        viewModelScope.launch {
            withContext(Dispatchers.IO) { loader.forget(trackId) }
            playTrackLocal(cur)
        }
    }

    private fun resetTemporaryFx() {
        var fx = _state.value.fx
        if (!fx.keepAcrossTracks && fx.hasActiveSpeedFx) {
            fx = fx.copy(speed = 1f, pitchSemitones = 0f, reverbEnabled = false)
            audio.applyFx(fx)
            _state.update { it.copy(fx = fx) }
        }
    }

    // ─── Songs Loaded Ahead ─────────────────────────────────────────────────

    private data class NextKey(
        val queue: List<ApiTrack>,
        val currentId: String?,
        val shuffle: Boolean,
        val stopAfter: Boolean,
        val loading: Boolean,
        val mixSource: String?,
        val mixSettings: MixSettings,
        val lost: Int,
    )

    private fun nextIndex(st: LoomUiState): Int {
        val at = st.queue.indexOfFirst { it.id == st.currentTrack?.id }
        return if (st.shuffle && st.queue.size > 1) (st.queue.indices - at).random() else (at + 1) % st.queue.size
    }

    /** Chooses the next song, downloads it while the current one plays and gives it to the player. */
    private suspend fun planNext(key: NextKey) {
        val st = _state.value
        val stale = plannedAfter != key.currentId || plannedShuffle != key.shuffle || plannedQueue != key.queue
        if (stale) {
            plannedNext = if (key.queue.size > 1) key.queue[nextIndex(st)] else null
            plannedAfter = key.currentId
            plannedShuffle = key.shuffle
            plannedQueue = key.queue
        }
        val next = plannedNext?.takeIf { it.id != key.currentId && !key.stopAfter }
        if (next == null || stale) audio.setNext(null)
        _state.update { it.copy(mixReadyId = null) }
        if (next == null || key.loading || !audio.hasLoadedMedia()) return
        val loaded = loader.load(next).getOrNull()
        if (loaded != null && !loaded.isPartialPreview) {
            audio.setNext(next)
            prepareMix(key, next)
        }
        // One more on Wi-Fi, so that skipping twice stays instant.
        if (!key.shuffle && isOnFreeNetwork()) {
            val after = key.queue.getOrNull(key.queue.indexOfFirst { it.id == next.id } + 1)
            if (after != null && after.id != key.currentId) loader.load(after)
        }
    }

    /** In a mixed list, builds the transition to [next]. Without one, [next] simply follows. */
    private suspend fun prepareMix(key: NextKey, next: ApiTrack) {
        val source = key.mixSource ?: return
        val current = key.queue.firstOrNull { it.id == key.currentId } ?: return
        val choice = key.mixSettings.choice(source, current.id, next.id)
        if (choice.style == MixStyle.Off) return
        val prepared = mixer.prepare(current, next, choice) ?: return
        audio.setMix(current.id, next, prepared)
        _state.update { it.copy(mixReadyId = next.id) }
    }

    private fun isOnFreeNetwork(): Boolean =
        !(app.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered ?: true)

    /**
     * On Wi-Fi, quietly saves the songs most likely to be played next: quick picks, the start of
     * each mix, the latest likes. One at a time, and never while a song is being waited for.
     */
    private fun saveAhead() {
        if (saveAheadJob?.isActive == true) return
        saveAheadJob = viewModelScope.launch {
            delay(6_000L)
            val st = _state.value
            val wanted = (st.quickPicks.map { it.track } + st.mixes.flatMap { it.tracks.take(4) } + st.likedTracks.take(15))
                .distinctBy { it.id }
                .filterNot { cache.contains(it.id) }
                .take(SAVE_AHEAD_COUNT)
            val power = app.getSystemService(PowerManager::class.java)
            for (track in wanted) {
                while (_state.value.audioLoading) delay(1_000L)
                // Songs saved ahead never push out the ones already listened to.
                val full = cache.usedBytes > cache.limitBytes * 7 / 10
                if (!cache.saveAhead || full || !uiVisible || !isOnFreeNetwork() || power?.isPowerSaveMode == true) return@launch
                loader.load(track)
                delay(2_500L)
            }
        }
    }

    fun setCacheLimit(bytes: Long) {
        _state.update { it.copy(cacheLimitBytes = bytes) }
        viewModelScope.launch(Dispatchers.IO) { cache.setLimit(bytes) }
    }

    fun setSaveAhead(on: Boolean) {
        cache.setSaveAhead(on)
        _state.update { it.copy(saveAhead = on) }
        if (on) saveAhead()
    }

    fun clearCache() {
        saveAheadJob?.cancel()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { cache.clear() }
            showToast("Saved songs cleared")
        }
    }

    fun removeFromCache(track: ApiTrack) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { cache.remove(track.id) }
            showToast("Removed \"${track.title}\" from this phone")
        }
    }

    /** The screen follows the music at 60 fps when it is on, and nearly not at all when it is off. */
    fun setUiVisible(visible: Boolean) {
        uiVisible = visible
        if (visible) saveAhead() else saveHome()
    }

    private fun handleTrackEnded() {
        val st = _state.value
        val cur = st.currentTrack
        val expectedDur = cur?.durationMs ?: st.durationMs
        val stoppedEarly = expectedDur > 25_000L && st.positionMs > 2_000L && st.positionMs + 12_000L < expectedDur
        if (stoppedEarly && !st.ytConnected && !st.ytSkipPromptDismissed) {
            _state.update { it.copy(ytSkipPromptOpen = true) }
        }
        if (st.sleepEndOfTrack) {
            _state.update { it.copy(sleepEndOfTrack = false, isPlaying = false, positionMs = 0L) }
            audio.setVolume(1.0f)
            broadcastConnectState()
            showToast("Sleep timer ended — playback paused")
            return
        }
        if (st.repeat && cur != null) {
            playTrack(cur)
        } else {
            playNext()
        }
    }

    fun togglePlayPause() {
        val remoteTarget = _state.value.remoteTargetDeviceId
        if (remoteTarget != null) {
            val nextPlaying = !_state.value.isPlaying
            _state.update { it.copy(isPlaying = nextPlaying) }
            sendConnectCommand(remoteTarget, if (nextPlaying) "play" else "pause")
            return
        }
        if (!audio.hasLoadedMedia()) {
            _state.value.currentTrack?.let {
                // Goes on from where the last session stopped.
                if (pendingSeekAfterLoadMs == null) pendingSeekAfterLoadMs = _state.value.positionMs
                playTrackLocal(it)
            }
            return
        }
        val playing = audio.togglePlayPause()
        _state.update { it.copy(isPlaying = playing) }
        broadcastConnectState()
    }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceAtLeast(0L)
        val remoteTarget = _state.value.remoteTargetDeviceId
        if (remoteTarget != null) {
            _state.update { it.copy(positionMs = clamped) }
            sendConnectCommand(remoteTarget, "seek", buildJsonObject { put("positionMs", clamped) })
            return
        }
        audio.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
        broadcastConnectState()
    }

    fun playNext() {
        val remoteTarget = _state.value.remoteTargetDeviceId
        if (remoteTarget != null) {
            sendConnectCommand(remoteTarget, "next")
            return
        }
        val st = _state.value
        if (st.queue.isEmpty()) return
        val planned = plannedNext?.takeIf { plannedAfter == st.currentTrack?.id && plannedQueue == st.queue && plannedShuffle == st.shuffle }
        playTrackLocal(planned ?: st.queue[nextIndex(st)])
    }

    fun playPrev() {
        val remoteTarget = _state.value.remoteTargetDeviceId
        if (remoteTarget != null) {
            sendConnectCommand(remoteTarget, "prev")
            return
        }
        if (_state.value.positionMs > 3_500L) {
            seekTo(0L)
            return
        }
        val st = _state.value
        if (st.queue.isEmpty()) return
        val curIdx = st.currentTrack?.let { c -> st.queue.indexOfFirst { it.id == c.id } } ?: 0
        val prevIdx = if (curIdx <= 0) st.queue.lastIndex else curIdx - 1
        playTrackLocal(st.queue[prevIdx])
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffle
        _state.update { it.copy(shuffle = next) }
        val remoteTarget = _state.value.remoteTargetDeviceId
        if (remoteTarget != null) {
            sendConnectCommand(remoteTarget, "shuffle", buildJsonObject { put("enabled", next) })
        } else {
            broadcastConnectState()
        }
    }

    fun toggleRepeat() {
        val next = !_state.value.repeat
        _state.update { it.copy(repeat = next) }
        val remoteTarget = _state.value.remoteTargetDeviceId
        if (remoteTarget != null) {
            sendConnectCommand(remoteTarget, "repeat", buildJsonObject { put("enabled", next) })
        } else {
            broadcastConnectState()
        }
    }

    fun reportWrongAudio(track: ApiTrack) {
        val token = _state.value.token ?: return
        showToast("Reporting \"${track.title}\"...")
        viewModelScope.launch {
            withContext(Dispatchers.IO) { loader.forget(track.id) }
            api.reportWrongAudio(token, track).fold(
                onSuccess = { showToast("Reported wrong audio — thank you!") },
                onFailure = { e -> showToast(e.message ?: "Failed to report track.", isError = true) },
            )
        }
    }

    fun queuePlayNext(track: ApiTrack) {
        _state.update { st ->
            val q = st.queue.toMutableList()
            val curIdx = st.currentTrack?.let { c -> q.indexOfFirst { it.id == c.id } } ?: -1
            val insertAt = (curIdx + 1).coerceIn(0, q.size)
            q.add(insertAt, track)
            st.copy(queue = q)
        }
        showToast("Playing \"${track.title}\" next")
    }

    fun queueAddEnd(track: ApiTrack) {
        _state.update { st -> st.copy(queue = st.queue + track) }
        showToast("Added \"${track.title}\" to queue")
    }

    fun removeFromQueue(index: Int) {
        _state.update { st ->
            if (index !in st.queue.indices) st
            else st.copy(queue = st.queue.toMutableList().apply { removeAt(index) })
        }
    }

    fun clearUpcomingQueue() {
        _state.update { st ->
            val cur = st.currentTrack
            st.copy(queue = if (cur != null) listOf(cur) else emptyList())
        }
    }

    // ─── Lyrics & Visual Lyrics (Completely Separate!) ──────────────────────

    fun hasSyllableLyrics(lyrics: ApiLyrics? = _state.value.currentLyrics): Boolean {
        val l = lyrics ?: return false
        val timedWords = l.syncedLines
            .filterNot { it.isInstrumental }
            .flatMap { it.words }
            .count { it.endMs > it.startMs || it.startMs > 0L }
        return timedWords >= 4
    }

    fun fetchLyricsFor(track: ApiTrack) {
        val token = _state.value.token ?: return
        lyricsRequestId++
        val reqId = lyricsRequestId
        _state.update { it.copy(lyricsLoading = true, lyricsError = null) }

        viewModelScope.launch {
            var resolvedId = track.id
            // If this is a YouTube-only track (yt:...), find the Loom catalog ID to get synced syllable lyrics!
            if (resolvedId.startsWith("yt:")) {
                val query = "${track.title} ${track.artists.firstOrNull().orEmpty()}".trim()
                val match = api.searchTracks(token, query).getOrNull()?.firstOrNull()
                if (match != null) resolvedId = match.id
            }

            if (resolvedId.startsWith("yt:")) {
                if (lyricsRequestId == reqId) {
                    _state.update { it.copy(lyricsLoading = false, lyricsError = "Lyrics unavailable for this track.") }
                    pendingVisualMode?.let {
                        pendingVisualMode = null
                        showToast("Syllable-synced lyrics required for Visual Lyrics.", isError = true)
                    }
                }
                return@launch
            }

            api.fetchLyrics(token, resolvedId).fold(
                onSuccess = { raw ->
                    if (lyricsRequestId != reqId) return@fold
                    val cleaned = raw.copy(
                        syncedLines = raw.syncedLines.filterNot { isLyricsCreditLine(it.text) }
                    )
                    val pending = pendingVisualMode
                    pendingVisualMode = null
                    val sylReady = hasSyllableLyrics(cleaned)
                    _state.update { st ->
                        st.copy(
                            currentLyrics = cleaned,
                            lyricsLoading = false,
                            lyricsError = null,
                            visualOpen = if (pending != null && sylReady) true else st.visualOpen,
                            visualMode = if (pending != null && sylReady) pending else st.visualMode,
                            nowPlayingOpen = if (pending != null && sylReady) false else st.nowPlayingOpen,
                            studioSheetOpen = if (pending != null && sylReady) false else st.studioSheetOpen,
                        )
                    }
                    if (pending != null && !sylReady) {
                        showToast("Syllable-synced lyrics required for Visual Lyrics.", isError = true)
                    }
                },
                onFailure = { e ->
                    if (lyricsRequestId != reqId) return@fold
                    val pending = pendingVisualMode
                    pendingVisualMode = null
                    _state.update { it.copy(lyricsLoading = false, lyricsError = e.message ?: "Lyrics unavailable.") }
                    if (pending != null) {
                        showToast("Syllable-synced lyrics required for Visual Lyrics.", isError = true)
                    }
                },
            )
        }
    }

    fun openNowPlaying(showLyrics: Boolean = false) {
        if (_state.value.currentTrack == null) return
        _state.update {
            it.copy(
                nowPlayingOpen = true,
                nowPlayingShowLyrics = showLyrics,
                visualOpen = false,
                studioSheetOpen = false,
            )
        }
        val cur = _state.value.currentTrack
        if (cur != null && _state.value.currentLyrics == null && !_state.value.lyricsLoading) {
            fetchLyricsFor(cur)
        }
    }

    fun closeNowPlaying() {
        _state.update { it.copy(nowPlayingOpen = false) }
    }

    fun setNowPlayingShowLyrics(show: Boolean) {
        _state.update { it.copy(nowPlayingShowLyrics = show) }
    }

    fun openVisualLyricsMode(mode: VisualLyricsMode) {
        val st = _state.value
        val cur = st.currentTrack
        if (cur == null) {
            showToast("Select a track first.", isError = true)
            return
        }
        if (hasSyllableLyrics(st.currentLyrics)) {
            _state.update {
                it.copy(
                    visualMode = mode,
                    visualOpen = true,
                    nowPlayingOpen = false,
                    studioSheetOpen = false,
                )
            }
            return
        }
        // Load lyrics on demand if they haven't loaded yet!
        if (st.currentLyrics == null) {
            pendingVisualMode = mode
            _state.update { it.copy(studioSheetOpen = false) }
            showToast("Loading syllable lyrics for ${mode.label}...")
            if (!st.lyricsLoading) {
                fetchLyricsFor(cur)
            }
            return
        }
        showToast("Syllable-synced lyrics required for Visual Lyrics.", isError = true)
    }

    fun closeVisualLyrics() {
        _state.update { it.copy(visualOpen = false) }
    }

    // ─── Studio Tools (Audio FX & 10-Band EQ) ───────────────────────────────

    fun openStudioSheet(view: StudioSheetView = StudioSheetView.Menu) {
        _state.update { it.copy(studioSheetOpen = true, studioSheetView = view) }
    }

    fun closeStudioSheet() {
        _state.update { it.copy(studioSheetOpen = false) }
    }

    fun setStudioSheetView(view: StudioSheetView) {
        _state.update { it.copy(studioSheetView = view) }
    }

    fun setFxSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.update { st ->
            val nextFx = st.fx.copy(speed = clamped)
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    fun setFxPitch(semitones: Float) {
        val clamped = semitones.coerceIn(-12f, 12f)
        _state.update { st ->
            val nextFx = st.fx.copy(pitchSemitones = clamped, linkSpeedPitch = false)
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    fun toggleFxLink() {
        _state.update { st ->
            val nextFx = st.fx.copy(linkSpeedPitch = !st.fx.linkSpeedPitch)
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    fun toggleFxKeepAcrossTracks() {
        _state.update { st ->
            st.copy(fx = st.fx.copy(keepAcrossTracks = !st.fx.keepAcrossTracks))
        }
    }

    fun toggleFxReverb() {
        _state.update { st ->
            val nextFx = st.fx.copy(reverbEnabled = !st.fx.reverbEnabled)
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    fun applyFxVibe(speed: Float, reverb: Boolean) {
        _state.update { st ->
            val nextFx = st.fx.copy(speed = speed, linkSpeedPitch = true, reverbEnabled = reverb)
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    fun resetFx() {
        _state.update { st ->
            val nextFx = st.fx.copy(speed = 1f, pitchSemitones = 0f, linkSpeedPitch = true, reverbEnabled = false)
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    fun toggleEqEnabled() {
        _state.update { st ->
            val nextFx = st.fx.copy(eqEnabled = !st.fx.eqEnabled)
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    fun applyEqPreset(preset: EqPreset) {
        _state.update { st ->
            val nextFx = st.fx.copy(
                eqEnabled = true,
                eqPresetName = preset.name,
                eqBandsDb = preset.bandsDb,
            )
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    fun setEqBand(idx: Int, db: Float) {
        if (idx !in 0..9) return
        _state.update { st ->
            val bands = st.fx.eqBandsDb.toMutableList()
            bands[idx] = db.coerceIn(-12f, 12f)
            val nextFx = st.fx.copy(eqEnabled = true, eqPresetName = "Custom", eqBandsDb = bands)
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    fun resetEq() {
        _state.update { st ->
            val nextFx = st.fx.copy(
                eqEnabled = false,
                eqPresetName = "Flat",
                eqBandsDb = List(10) { 0f },
            )
            audio.applyFx(nextFx)
            st.copy(fx = nextFx)
        }
    }

    // ─── Sleep Timer (Sleeper) ──────────────────────────────────────────────

    fun setSleepTimerMinutes(mins: Int) {
        val secs = (mins.coerceIn(1, 240) * 60L)
        val endMs = System.currentTimeMillis() + secs * 1000L
        audio.setVolume(1.0f)
        _state.update {
            it.copy(
                sleepTimerEndMs = endMs,
                sleepEndOfTrack = false,
                sleepRemainingSecs = secs,
            )
        }
        showToast("Sleeper set for $mins min")
    }

    fun adjustSleepTimerMinutes(deltaMins: Int) {
        val curSecs = _state.value.sleepRemainingSecs
        val nextSecs = (curSecs + deltaMins * 60L).coerceIn(60L, 4 * 3600L)
        val endMs = System.currentTimeMillis() + nextSecs * 1000L
        audio.setVolume(1.0f)
        _state.update {
            it.copy(
                sleepTimerEndMs = endMs,
                sleepEndOfTrack = false,
                sleepRemainingSecs = nextSecs,
            )
        }
    }

    fun setSleepEndOfTrack() {
        audio.setVolume(1.0f)
        _state.update {
            it.copy(
                sleepTimerEndMs = null,
                sleepEndOfTrack = true,
                sleepRemainingSecs = 0L,
            )
        }
        showToast("Sleeper: pausing after current track")
    }

    fun cancelSleepTimer() {
        audio.setVolume(1.0f)
        _state.update {
            it.copy(
                sleepTimerEndMs = null,
                sleepEndOfTrack = false,
                sleepRemainingSecs = 0L,
            )
        }
        showToast("Sleeper turned off")
    }

    // ─── Likes, Playlists, Import, Wrapped, Settings ────────────────────────

    fun setLibraryTab(tab: LibraryTab) {
        _state.update { it.copy(libraryTab = tab) }
        if (tab == LibraryTab.Liked) hearSource(MixSettings.LIKED)
    }

    fun toggleLike(track: ApiTrack) {
        val token = _state.value.token ?: return
        val currentlyLiked = track.id in _state.value.likedIds
        _state.update { st ->
            if (currentlyLiked) {
                st.copy(
                    likedIds = st.likedIds - track.id,
                    likedTracks = st.likedTracks.filterNot { it.id == track.id },
                )
            } else {
                st.copy(
                    likedIds = st.likedIds + track.id,
                    likedTracks = listOf(track) + st.likedTracks.filterNot { it.id == track.id },
                )
            }
        }
        // Liked again, it comes back at the top.
        if (track.id in _state.value.mixSettings.likedOrder) saveMixing { it.copy(likedOrder = it.likedOrder - track.id) }
        viewModelScope.launch {
            val res = if (currentlyLiked) api.unlikeTrack(token, track.id) else api.likeTrack(token, track)
            res.onFailure { e -> showToast(e.message ?: "Could not update like.", isError = true) }
        }
    }

    fun fetchPlaylistDetail(playlistId: String) {
        val token = _state.value.token ?: return
        _state.update { it.copy(activePlaylistLoading = true, activePlaylistItems = emptyList()) }
        viewModelScope.launch {
            api.fetchPlaylistDetail(token, playlistId).fold(
                onSuccess = { (pl, found) ->
                    // An order still on its way wins over what the server just answered.
                    val items = found.arranged(orderSaves[pl.id]?.wanted.orEmpty(), newFirst = false) { it.effectiveId }
                    val covers = items.mapNotNull { it.track.coverUrl }.distinct().take(4)
                    _state.update { st ->
                        st.copy(
                            activePlaylist = pl,
                            activePlaylistItems = items,
                            activePlaylistLoading = false,
                            playlistCovers = if (covers.isNotEmpty()) st.playlistCovers + (pl.id to covers) else st.playlistCovers,
                        )
                    }
                    hearSource(pl.id)
                },
                onFailure = { e ->
                    _state.update { it.copy(activePlaylistLoading = false) }
                    showToast(e.message ?: "Failed to load playlist.", isError = true)
                },
            )
        }
    }

    fun setCreatePlaylistDialogOpen(open: Boolean) {
        if (!open) trackForNewPlaylist = null
        _state.update { it.copy(createPlaylistDialogOpen = open) }
    }

    /** Asks for a name, then puts [track] in the new playlist. */
    fun createPlaylistFor(track: ApiTrack) {
        setPlaylistPickerTarget(null)
        setCreatePlaylistDialogOpen(true)
        trackForNewPlaylist = track
    }

    fun createPlaylist(name: String) {
        val token = _state.value.token ?: return
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            api.createPlaylist(token, clean).fold(
                onSuccess = { pl ->
                    _state.update { st ->
                        st.copy(
                            playlists = listOf(pl) + st.playlists,
                            createPlaylistDialogOpen = false,
                        )
                    }
                    val waiting = trackForNewPlaylist
                    trackForNewPlaylist = null
                    if (waiting != null) addTrackToPlaylist(waiting, pl) else showToast("Created playlist \"${pl.name}\"")
                },
                onFailure = { e -> showToast(e.message ?: "Failed to create playlist.", isError = true) },
            )
        }
    }

    fun deleteActivePlaylist(playlistId: String) {
        val token = _state.value.token ?: return
        viewModelScope.launch {
            api.deletePlaylist(token, playlistId).fold(
                onSuccess = {
                    _state.update { st ->
                        st.copy(
                            playlists = st.playlists.filterNot { it.id == playlistId },
                            activePlaylist = null,
                            activePlaylistItems = emptyList(),
                        )
                    }
                    navigate(AppPage.Library, clearStack = true)
                    showToast("Playlist deleted.")
                },
                onFailure = { e -> showToast(e.message ?: "Failed to delete playlist.", isError = true) },
            )
        }
    }

    fun toggleActivePlaylistPublic() {
        val token = _state.value.token ?: return
        val pl = _state.value.activePlaylist ?: return
        viewModelScope.launch {
            api.togglePlaylistPublic(token, pl.id, !pl.isPublic).fold(
                onSuccess = { updated ->
                    _state.update { st ->
                        st.copy(
                            activePlaylist = updated,
                            playlists = st.playlists.map { if (it.id == updated.id) updated else it },
                        )
                    }
                    showToast(if (updated.isPublic) "Playlist is now Public" else "Playlist is now Private")
                },
                onFailure = { e -> showToast(e.message ?: "Update failed.", isError = true) },
            )
        }
    }

    fun addTrackToPlaylist(track: ApiTrack, playlist: ApiPlaylist) {
        val token = _state.value.token ?: return
        _state.update { it.copy(playlistPickerTarget = null, trackActionTarget = null) }
        viewModelScope.launch {
            var trackId = track.id
            if (trackId.startsWith("yt:")) {
                val match = api.searchTracks(token, "${track.title} ${track.artists.firstOrNull().orEmpty()}")
                    .getOrNull()?.firstOrNull()
                if (match != null) trackId = match.id
            }
            api.addTrackToPlaylist(token, playlist.id, trackId).fold(
                onSuccess = {
                    showToast("Added to \"${playlist.name}\"")
                    if (_state.value.activePlaylist?.id == playlist.id) {
                        fetchPlaylistDetail(playlist.id)
                    }
                },
                onFailure = { e -> showToast(e.message ?: "Failed to add track.", isError = true) },
            )
        }
    }

    fun removeItemFromActivePlaylist(itemId: String) {
        val token = _state.value.token ?: return
        val pl = _state.value.activePlaylist ?: return
        viewModelScope.launch {
            api.removeTrackFromPlaylist(token, pl.id, itemId).fold(
                onSuccess = {
                    _state.update { st ->
                        st.copy(activePlaylistItems = st.activePlaylistItems.filterNot { it.effectiveId == itemId })
                    }
                    orderSaves.values.forEach {
                        it.saved -= itemId
                        it.wanted -= itemId
                    }
                    showToast("Removed from playlist")
                },
                onFailure = { e -> showToast(e.message ?: "Failed to remove track.", isError = true) },
            )
        }
    }

    fun startImportPlaylist(url: String, customName: String?) {
        val token = _state.value.token ?: return
        if (url.isBlank()) {
            _state.update { it.copy(importError = "Paste a Spotify or playlist link first.") }
            return
        }
        _state.update { it.copy(importLoading = true, importError = null) }
        viewModelScope.launch {
            api.importPlaylist(token, url, customName).fold(
                onSuccess = { job ->
                    _state.update { it.copy(importJob = job, importLoading = false) }
                    pollImportJob(job.id)
                },
                onFailure = { e ->
                    _state.update { it.copy(importLoading = false, importError = e.message ?: "Import failed.") }
                },
            )
        }
    }

    private fun pollImportJob(jobId: String) {
        val token = _state.value.token ?: return
        importPollJob?.cancel()
        importPollJob = viewModelScope.launch {
            // Large playlists take several minutes: follow the job for up to an hour.
            repeat(1800) {
                delay(2000L)
                api.fetchImportJob(token, jobId).onSuccess { job ->
                    _state.update { it.copy(importJob = job) }
                    val done = job.status.equals("completed", true) ||
                        job.status.equals("done", true) ||
                        job.status.equals("failed", true)
                    if (done) {
                        if (!job.status.equals("failed", true)) {
                            api.fetchPlaylists(token).onSuccess { pls ->
                                _state.update { it.copy(playlists = pls) }
                            }
                            showToast("Playlist imported!")
                        }
                        return@launch
                    }
                }
            }
        }
    }

    fun loadWrapped(period: String) {
        val token = _state.value.token ?: return
        _state.update { it.copy(wrappedPeriod = period, wrappedLoading = true) }
        viewModelScope.launch {
            api.fetchWrapped(token, period).fold(
                onSuccess = { w -> _state.update { it.copy(wrapped = w, wrappedLoading = false) } },
                onFailure = { e ->
                    _state.update { it.copy(wrappedLoading = false) }
                    showToast(e.message ?: "Failed to load Wrapped.", isError = true)
                },
            )
        }
    }

    private fun refreshSettingsMeta() {
        val token = _state.value.token ?: return
        viewModelScope.launch {
            val accs = api.fetchOAuthAccounts(token).getOrDefault(emptyList())
            val devs = api.fetchConnectDevices(token).getOrDefault(emptyList())
            _state.update {
                it.copy(
                    oauthAccounts = accs,
                    connectDevices = devs,
                    ytConnected = store.isYouTubeConnected(),
                )
            }
        }
    }

    fun saveSettings(
        displayName: String,
        username: String,
        bio: String,
        isPublic: Boolean,
        audioQuality: String,
    ) {
        val token = _state.value.token ?: return
        _state.update { it.copy(settingsSaving = true) }
        viewModelScope.launch {
            api.updateMe(token, displayName, username, bio, isPublic, audioQuality).fold(
                onSuccess = { updated ->
                    _state.update { it.copy(user = updated, settingsSaving = false) }
                    showToast("Settings saved.")
                },
                onFailure = { e ->
                    _state.update { it.copy(settingsSaving = false) }
                    showToast(e.message ?: "Failed to save settings.", isError = true)
                },
            )
        }
    }

    fun uploadAvatarBytes(bytes: ByteArray) {
        val token = _state.value.token ?: return
        _state.update { it.copy(avatarUploading = true) }
        viewModelScope.launch {
            api.uploadAvatar(token, bytes).fold(
                onSuccess = { newUrl ->
                    _state.update { st ->
                        st.copy(
                            avatarUploading = false,
                            user = st.user?.copy(avatarUrl = newUrl),
                        )
                    }
                    showToast("Profile picture updated!")
                },
                onFailure = { e ->
                    _state.update { it.copy(avatarUploading = false) }
                    showToast(e.message ?: "Avatar upload failed.", isError = true)
                },
            )
        }
    }

    // ─── YouTube Device Flow (Optional Reliability Boost) ───────────────────

    fun startYouTubeConnect() {
        _state.update { it.copy(ytConnecting = true, ytChallenge = null) }
        viewModelScope.launch {
            yt.startDeviceAuth().fold(
                onSuccess = { ch ->
                    _state.update { it.copy(ytChallenge = ch, ytConnecting = true) }
                    ytPollJob?.cancel()
                    ytPollJob = viewModelScope.launch {
                        val deadline = System.currentTimeMillis() + ch.expiresInSecs * 1000L
                        while (isActive && System.currentTimeMillis() < deadline) {
                            delay(ch.intervalSecs * 1000L)
                            val poll = yt.pollDeviceAuthOnce(ch.deviceCode)
                            poll.fold(
                                onSuccess = { auth ->
                                    if (auth != null) {
                                        _state.update {
                                            it.copy(
                                                ytConnected = true,
                                                ytConnecting = false,
                                                ytChallenge = null,
                                                ytSkipPromptOpen = false,
                                            )
                                        }
                                        showToast("YouTube account connected!")
                                        return@launch
                                    }
                                },
                                onFailure = { err ->
                                    _state.update { it.copy(ytConnecting = false, ytChallenge = null) }
                                    showToast(err.message ?: "YouTube sign-in failed.", isError = true)
                                    return@launch
                                },
                            )
                        }
                    }
                },
                onFailure = { e ->
                    _state.update { it.copy(ytConnecting = false) }
                    showToast(e.message ?: "Could not start YouTube connection.", isError = true)
                },
            )
        }
    }

    fun disconnectYouTube() {
        ytPollJob?.cancel()
        store.clearYouTubeAuth()
        _state.update { it.copy(ytConnected = false, ytConnecting = false, ytChallenge = null) }
        showToast("Disconnected YouTube account.")
    }

    fun dismissYtSkipPrompt() {
        _state.update { it.copy(ytSkipPromptOpen = false, ytSkipPromptDismissed = true) }
    }

    // ─── Sheets & Overlays Helpers ──────────────────────────────────────────

    fun setQueueSheetOpen(open: Boolean) {
        _state.update { it.copy(queueSheetOpen = open) }
    }

    fun setTrackActionTarget(track: ApiTrack?) {
        _state.update { it.copy(trackActionTarget = track) }
    }

    fun setPlaylistPickerTarget(track: ApiTrack?) {
        _state.update { it.copy(playlistPickerTarget = track, trackActionTarget = null) }
    }

    fun showToast(msg: String, isError: Boolean = false) {
        toastJob?.cancel()
        val toast = ToastMessage(msg, isError)
        _state.update { it.copy(toast = toast) }
        toastJob = viewModelScope.launch {
            delay(3200L)
            _state.update { if (it.toast?.id == toast.id) it.copy(toast = null) else it }
        }
    }
}
