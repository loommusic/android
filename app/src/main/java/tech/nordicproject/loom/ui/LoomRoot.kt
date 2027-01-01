package tech.nordicproject.loom.ui

import tech.nordicproject.loom.ui.screens.CachedSongsScreen
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.remember
import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.data.MixSettings
import tech.nordicproject.loom.state.LibraryTab
import tech.nordicproject.loom.state.LoomViewModel
import tech.nordicproject.loom.ui.components.AddToPlaylistDialog
import tech.nordicproject.loom.ui.components.AppUpdateBanner
import tech.nordicproject.loom.ui.components.ConnectDeviceSheet
import tech.nordicproject.loom.ui.components.EarlySkipYouTubeBanner
import tech.nordicproject.loom.ui.components.FloatingMiniPlayer
import tech.nordicproject.loom.ui.components.LoomBottomNavBar
import tech.nordicproject.loom.ui.components.LoomToastOverlay
import tech.nordicproject.loom.ui.components.MixActions
import tech.nordicproject.loom.ui.components.MixEditorSheet
import tech.nordicproject.loom.ui.components.QueueBottomSheet
import tech.nordicproject.loom.ui.components.TrackActionSheet
import tech.nordicproject.loom.ui.screens.ArtistScreen
import tech.nordicproject.loom.ui.screens.AuthScreen
import tech.nordicproject.loom.ui.screens.CollectionDetailScreen
import tech.nordicproject.loom.ui.screens.CreatePlaylistDialog
import tech.nordicproject.loom.ui.screens.HomeScreen
import tech.nordicproject.loom.ui.screens.ImportPlaylistScreen
import tech.nordicproject.loom.ui.screens.LibraryScreen
import tech.nordicproject.loom.ui.screens.LikedSongsScreen
import tech.nordicproject.loom.ui.screens.MixScreen
import tech.nordicproject.loom.ui.screens.NowPlayingLyricsScreen
import tech.nordicproject.loom.ui.screens.PlaylistDetailScreen
import tech.nordicproject.loom.ui.screens.SearchScreen
import tech.nordicproject.loom.ui.screens.SettingsScreen
import tech.nordicproject.loom.ui.screens.SplashScreen
import tech.nordicproject.loom.ui.screens.StudioToolsSheet
import tech.nordicproject.loom.ui.screens.VisualLyricsScreen
import tech.nordicproject.loom.ui.screens.WrappedScreen
import tech.nordicproject.loom.ui.theme.LoomColors

@Composable
fun LoomRoot(
    viewModel: LoomViewModel,
    onLaunchOAuth: (String) -> Unit,
    onPickAvatar: () -> Unit,
) {
    val live by viewModel.state.collectAsState()
    // The position moves many times a second: only the players follow it, pages stay untouched.
    val calm by remember(viewModel) { viewModel.state.map { it.copy(positionMs = 0L) }.distinctUntilChanged() }
        .collectAsState(live.copy(positionMs = 0L))
    val state = calm
    val view = LocalView.current
    val darkSystemBars = when {
        state.visualOpen -> !state.visualMode.isLightCanvas
        state.nowPlayingOpen -> true
        else -> state.darkMode
    }
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !darkSystemBars
            ctrl.isAppearanceLightNavigationBars = !darkSystemBars
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite),
    ) {
        when {
            state.splashActive -> {
                SplashScreen(statusText = state.splashStatus)
            }

            state.token == null || state.user == null -> {
                AuthScreen(
                    loading = state.authLoading,
                    error = state.authError,
                    onLogin = viewModel::loginWithPassword,
                    onRegister = viewModel::registerWithPassword,
                    onOAuth = onLaunchOAuth,
                )
            }

            else -> {
                val hasMiniPlayer = state.currentTrack != null
                val mixActions = remember(viewModel) {
                    MixActions(
                        setOn = viewModel::setMixOn,
                        setStyle = viewModel::setMixStyle,
                        edit = viewModel::openMixEditor,
                        sort = viewModel::sortForMixing,
                        stopSorting = viewModel::stopSorting,
                        undoSort = viewModel::undoSort,
                        keepSort = viewModel::keepSort,
                        move = viewModel::moveSong,
                        newestFirst = viewModel::newestLikedFirst,
                    )
                }
                val contentBottomPad = if (hasMiniPlayer) 186.dp else 104.dp

                // Main Page Content Shell with smooth transitions
                AnimatedContent(
                    targetState = state.currentPage,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "page-nav",
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    when (page) {
                        AppPage.Home -> HomeScreen(
                            state = state,
                            onPlayTrack = viewModel::playTrack,
                            onPlayMix = { viewModel.playInOrder(viewModel.homeQueue()) },
                            onShuffleMix = { viewModel.playShuffled(viewModel.homeQueue()) },
                            onNewPicks = viewModel::newQuickPicks,
                            onOpenPage = { viewModel.navigate(it) },
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            bottomPadding = contentBottomPad,
                        )

                        AppPage.Search -> SearchScreen(
                            state = state,
                            onQueryChange = viewModel::updateSearchQuery,
                            onSubmitSearch = viewModel::runSearch,
                            onSelectTab = viewModel::setSearchTab,
                            onBrowseGenre = viewModel::browseGenre,
                            onClearGenre = viewModel::clearActiveGenre,
                            onPlaySearchSong = viewModel::playTrackWithSimilarQueue,
                            onPlayGenreTrack = viewModel::playTrack,
                            onOpenPage = { viewModel.navigate(it) },
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            bottomPadding = contentBottomPad,
                        )

                        is AppPage.Artist -> ArtistScreen(
                            state = state,
                            onBack = { viewModel.goBack() },
                            onPlayTrack = viewModel::playTrack,
                            onPlayShuffled = viewModel::playShuffled,
                            onStartRadio = viewModel::startTrackRadio,
                            onOpenPage = { viewModel.navigate(it) },
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            bottomPadding = contentBottomPad,
                        )

                        is AppPage.Album -> CollectionDetailScreen(
                            isAlbum = true,
                            state = state,
                            onBack = { viewModel.goBack() },
                            onPlayTrack = viewModel::playTrack,
                            onPlayShuffled = viewModel::playShuffled,
                            onOpenArtist = { viewModel.navigate(AppPage.Artist(it)) },
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            bottomPadding = contentBottomPad,
                        )

                        is AppPage.ExternalPlaylist -> CollectionDetailScreen(
                            isAlbum = false,
                            state = state,
                            onBack = { viewModel.goBack() },
                            onPlayTrack = viewModel::playTrack,
                            onPlayShuffled = viewModel::playShuffled,
                            onOpenArtist = { viewModel.navigate(AppPage.Artist(it)) },
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            bottomPadding = contentBottomPad,
                        )

                        AppPage.Library -> LibraryScreen(
                            state = state,
                            onSelectTab = viewModel::setLibraryTab,
                            onOpenPage = { viewModel.navigate(it) },
                            onCreatePlaylistClick = { viewModel.setCreatePlaylistDialogOpen(true) },
                            onPlayTrack = { track, queue -> viewModel.playTrack(track, queue, MixSettings.LIKED.takeIf { state.libraryTab == LibraryTab.Liked }) },
                            onPlayShuffled = { viewModel.playShuffled(it, MixSettings.LIKED) },
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            mixActions = mixActions,
                            bottomPadding = contentBottomPad,
                        )

                        is AppPage.Mix -> MixScreen(
                            mix = state.mixes.firstOrNull { it.number == page.number },
                            state = state,
                            onBack = { viewModel.goBack() },
                            onPlayTrack = viewModel::playTrack,
                            onPlayAll = viewModel::playInOrder,
                            onPlayShuffled = viewModel::playShuffled,
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            bottomPadding = contentBottomPad,
                        )

                        AppPage.LikedSongs -> LikedSongsScreen(
                            state = state,
                            onBack = { viewModel.goBack() },
                            onPlayTrack = { track, queue -> viewModel.playTrack(track, queue, MixSettings.LIKED) },
                            onPlayShuffled = { viewModel.playShuffled(it, MixSettings.LIKED) },
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            mixActions = mixActions,
                            bottomPadding = contentBottomPad,
                        )

                        AppPage.CachedSongs -> CachedSongsScreen(
                            state = state,
                            onBack = { viewModel.goBack() },
                            onPlayTrack = viewModel::playTrack,
                            onPlayShuffled = viewModel::playShuffled,
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            onOpenSettings = { viewModel.navigate(AppPage.Settings) },
                            bottomPadding = contentBottomPad,
                        )

                        is AppPage.Playlist -> PlaylistDetailScreen(
                            state = state,
                            onBack = { viewModel.goBack() },
                            onPlayTrack = { track, queue -> viewModel.playTrack(track, queue, page.playlistId) },
                            onPlayShuffled = { viewModel.playShuffled(it, page.playlistId) },
                            onTogglePublic = viewModel::toggleActivePlaylistPublic,
                            onDeletePlaylist = viewModel::deleteActivePlaylist,
                            onArtistClick = viewModel::openArtistByName,
                            onTrackMore = viewModel::setTrackActionTarget,
                            mixActions = mixActions,
                            bottomPadding = contentBottomPad,
                        )

                        AppPage.Import -> ImportPlaylistScreen(
                            state = state,
                            onBack = { viewModel.goBack() },
                            onStartImport = viewModel::startImportPlaylist,
                            onOpenPlaylist = { viewModel.navigate(AppPage.Playlist(it)) },
                        )

                        AppPage.Wrapped -> WrappedScreen(
                            state = state,
                            onSelectPeriod = viewModel::loadWrapped,
                            onArtistClick = viewModel::openArtistByName,
                            bottomPadding = contentBottomPad,
                        )

                        AppPage.Settings -> SettingsScreen(
                            state = state,
                            onBack = { viewModel.goBack() },
                            onPickAvatar = onPickAvatar,
                            onSaveSettings = viewModel::saveSettings,
                            onSetDarkMode = viewModel::setDarkMode,
                            onSetAccentHex = viewModel::setAccentHex,
                            onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                            onStartYouTubeConnect = viewModel::startYouTubeConnect,
                            onDisconnectYouTube = viewModel::disconnectYouTube,
                            onSignOut = viewModel::signOut,
                            onSetCacheLimit = viewModel::setCacheLimit,
                            onSetSaveAhead = viewModel::setSaveAhead,
                            onClearCache = viewModel::clearCache,
                            onShowToast = { viewModel.showToast(it) },
                            bottomPadding = contentBottomPad,
                        )
                    }
                }

                // Bottom Persistent Stack: Soft white fade shield + Floating Mini-Player + Bottom Nav Bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(0f to LoomColors.BgWhite.copy(alpha = 0f), 0.4f to LoomColors.BgWhite.copy(alpha = 0.97f), 1f to LoomColors.BgWhite)
                        )
                        .padding(top = 18.dp),
                ) {
                    EarlySkipYouTubeBanner(
                        visible = state.ytSkipPromptOpen && !state.ytConnected && !state.nowPlayingOpen && !state.visualOpen,
                        onConnect = {
                            viewModel.dismissYtSkipPrompt()
                            viewModel.navigate(AppPage.Settings)
                            viewModel.startYouTubeConnect()
                        },
                        onDismiss = viewModel::dismissYtSkipPrompt,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    state.currentTrack?.let { cur ->
                        FloatingMiniPlayer(
                            track = cur,
                            isPlaying = state.isPlaying,
                            audioLoading = state.audioLoading,
                            isLiked = cur.id in state.likedIds,
                            progress = { if (live.durationMs > 0L) (live.positionMs.toFloat() / live.durationMs).coerceIn(0f, 1f) else 0f },
                            remoteDeviceName = state.remoteTargetDeviceName,
                            onOpenNowPlaying = { viewModel.openNowPlaying(showLyrics = false) },
                            onToggleLike = { viewModel.toggleLike(cur) },
                            onTogglePlay = viewModel::togglePlayPause,
                            onNext = viewModel::playNext,
                            onPrev = viewModel::playPrev,
                            onOpenConnect = { viewModel.setConnectSheetOpen(true) },
                        )
                    }
                    LoomBottomNavBar(
                        currentPage = state.currentPage,
                        onSelect = { target -> viewModel.navigate(target, clearStack = true) },
                    )
                }

                // Full-Screen Now Playing + Classic Lyrics Theater Overlay
                AnimatedVisibility(
                    visible = state.nowPlayingOpen && !state.visualOpen,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                ) {
                    NowPlayingLyricsScreen(
                        state = live,
                        onClose = viewModel::closeNowPlaying,
                        onToggleShowLyrics = viewModel::setNowPlayingShowLyrics,
                        onTogglePlay = viewModel::togglePlayPause,
                        onNext = viewModel::playNext,
                        onPrev = viewModel::playPrev,
                        onSeek = viewModel::seekTo,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onToggleRepeat = viewModel::toggleRepeat,
                        onToggleLike = { state.currentTrack?.let(viewModel::toggleLike) },
                        onArtistClick = viewModel::openArtistByName,
                        onOpenConnect = { viewModel.setConnectSheetOpen(true) },
                        onOpenQueue = { viewModel.setQueueSheetOpen(true) },
                        onOpenStudioTools = { viewModel.openStudioSheet() },
                        onMore = { viewModel.setTrackActionTarget(state.currentTrack) },
                        onAddToPlaylist = { viewModel.setPlaylistPickerTarget(state.currentTrack) },
                    )
                }

                // Dedicated Full-Screen Visual Lyrics Stage (Completely Separate — Tunnel & Book ONLY!)
                AnimatedVisibility(
                    visible = state.visualOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    VisualLyricsScreen(
                        state = live,
                        onClose = viewModel::closeVisualLyrics,
                        onTogglePlay = viewModel::togglePlayPause,
                        onSelectMode = viewModel::openVisualLyricsMode,
                    )
                }

                // Bottom Sheets & Dialogs
                if (state.studioSheetOpen) {
                    StudioToolsSheet(
                        state = state,
                        hasSyllableLyrics = viewModel.hasSyllableLyrics(),
                        onDismiss = viewModel::closeStudioSheet,
                        onSelectView = viewModel::setStudioSheetView,
                        onSetSpeed = viewModel::setFxSpeed,
                        onSetPitch = viewModel::setFxPitch,
                        onToggleLink = viewModel::toggleFxLink,
                        onToggleKeep = viewModel::toggleFxKeepAcrossTracks,
                        onToggleReverb = viewModel::toggleFxReverb,
                        onApplyVibe = viewModel::applyFxVibe,
                        onResetFx = viewModel::resetFx,
                        onToggleEq = viewModel::toggleEqEnabled,
                        onApplyEqPreset = viewModel::applyEqPreset,
                        onSetEqBand = viewModel::setEqBand,
                        onResetEq = viewModel::resetEq,
                        onOpenVisualMode = viewModel::openVisualLyricsMode,
                        onSetSleepMinutes = viewModel::setSleepTimerMinutes,
                        onAdjustSleepMinutes = viewModel::adjustSleepTimerMinutes,
                        onSetSleepEndOfTrack = viewModel::setSleepEndOfTrack,
                        onCancelSleepTimer = viewModel::cancelSleepTimer,
                    )
                }

                if (state.connectSheetOpen) {
                    ConnectDeviceSheet(
                        devices = state.connectDevices,
                        myDeviceId = state.myDeviceId,
                        remoteTargetDeviceId = state.remoteTargetDeviceId,
                        connectOnline = state.connectOnline,
                        onSelectDevice = viewModel::selectConnectDevice,
                        onDismiss = { viewModel.setConnectSheetOpen(false) },
                    )
                }

                if (state.queueSheetOpen) {
                    QueueBottomSheet(
                        queue = state.queue,
                        currentTrackId = state.currentTrack?.id,
                        onSelectTrack = { tr ->
                            viewModel.playTrack(tr)
                            viewModel.setQueueSheetOpen(false)
                        },
                        onRemoveIndex = viewModel::removeFromQueue,
                        onClearUpcoming = viewModel::clearUpcomingQueue,
                        onDismiss = { viewModel.setQueueSheetOpen(false) },
                    )
                }

                state.trackActionTarget?.let { target ->
                    val removableItemId = if (state.currentPage is AppPage.Playlist) {
                        state.activePlaylistItems.firstOrNull { it.track.id == target.id }?.effectiveId
                    } else null
                    TrackActionSheet(
                        track = target,
                        isLiked = target.id in state.likedIds,
                        removablePlaylistItemId = removableItemId,
                        onDismiss = { viewModel.setTrackActionTarget(null) },
                        onPlayNext = { viewModel.queuePlayNext(target) },
                        onAddToQueue = { viewModel.queueAddEnd(target) },
                        onStartRadio = { viewModel.startTrackRadio(target) },
                        onToggleLike = { viewModel.toggleLike(target) },
                        onAddToPlaylist = { viewModel.setPlaylistPickerTarget(target) },
                        onGoToArtist = { target.artists.firstOrNull()?.let(viewModel::openArtistByName) },
                        onReportWrongAudio = { viewModel.reportWrongAudio(target) },
                        onRemoveFromCache = if (state.cachedTracks.any { it.id == target.id }) {
                            { viewModel.removeFromCache(target) }
                        } else null,
                        onRemoveFromPlaylist = removableItemId?.let { id ->
                            { viewModel.removeItemFromActivePlaylist(id) }
                        },
                    )
                }

                state.playlistPickerTarget?.let { target ->
                    AddToPlaylistDialog(
                        track = target,
                        playlists = state.playlists,
                        playlistCovers = state.playlistCovers,
                        onSelect = { pl -> viewModel.addTrackToPlaylist(target, pl) },
                        onCreateNew = { viewModel.createPlaylistFor(target) },
                        onDismiss = { viewModel.setPlaylistPickerTarget(null) },
                    )
                }

                state.mixEditor?.let { editor ->
                    MixEditorSheet(
                        editor = editor,
                        settings = state.mixSettings,
                        heard = state.heardSongs,
                        onChoose = viewModel::setMixChoice,
                        onHear = viewModel::hearTransition,
                        onDismiss = viewModel::closeMixEditor,
                    )
                }

                if (state.createPlaylistDialogOpen) {
                    CreatePlaylistDialog(
                        onCreate = viewModel::createPlaylist,
                        onDismiss = { viewModel.setCreatePlaylistDialogOpen(false) },
                    )
                }
            }
        }

        // Auto-Update Banner (GitHub Releases APK auto-download & install)
        AppUpdateBanner(
            info = state.updateInfo,
            downloading = state.updateDownloading,
            progress = state.updateProgress,
            apkReady = state.updateApkPath != null,
            needsPermission = state.updateNeedsPermission,
            dismissed = state.updateDismissed,
            onInstallOrAllow = viewModel::installDownloadedUpdate,
            onDismiss = viewModel::dismissUpdateBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp),
        )

        // Floating Toast Notification
        LoomToastOverlay(
            toast = state.toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 148.dp, start = 20.dp, end = 20.dp),
        )
    }
}
