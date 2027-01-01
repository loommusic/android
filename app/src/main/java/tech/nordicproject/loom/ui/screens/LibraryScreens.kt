package tech.nordicproject.loom.ui.screens

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import tech.nordicproject.loom.ui.components.DragHandle
import tech.nordicproject.loom.ui.components.DragList
import tech.nordicproject.loom.ui.components.RowKey
import tech.nordicproject.loom.ui.components.dragArea
import tech.nordicproject.loom.ui.components.OwnCollections
import java.util.Locale
import tech.nordicproject.loom.R
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.data.DailyMix
import tech.nordicproject.loom.data.MixSettings
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.state.LibraryTab
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.DAILY_MIX_ART
import tech.nordicproject.loom.ui.components.LoomIconButton
import tech.nordicproject.loom.ui.components.LoomLikedArt
import tech.nordicproject.loom.ui.components.LoomPlaylistArt
import tech.nordicproject.loom.ui.components.LoomPrimaryButton
import tech.nordicproject.loom.ui.components.LoomTrackRow
import tech.nordicproject.loom.ui.components.MixActions
import tech.nordicproject.loom.ui.components.MixCard
import tech.nordicproject.loom.ui.components.MixLink
import tech.nordicproject.loom.ui.components.PageTitle
import tech.nordicproject.loom.ui.components.ShelfCard
import tech.nordicproject.loom.ui.components.WovenArt
import tech.nordicproject.loom.ui.components.WovenHeader
import tech.nordicproject.loom.ui.components.rememberBandColors
import tech.nordicproject.loom.ui.components.tempoAndKey
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

@Composable
fun LibraryScreen(
    state: LoomUiState,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenPage: (AppPage) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    mixActions: MixActions,
    bottomPadding: Dp,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .statusBarsPadding(),
    ) {
        // Header + Actions (Import & New Playlist)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 14.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageTitle("Your", "library", size = 38.sp, modifier = Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(LoomColors.BgSubtle)
                        .clickable { onOpenPage(AppPage.Import) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Download, null, tint = LoomColors.TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Import", fontFamily = LoomUiFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
                LoomPrimaryButton(
                    onClick = onCreatePlaylistClick,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(42.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, null, tint = LoomColors.OnAccent, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New", fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = LoomColors.OnAccent)
                    }
                }
            }
        }

        // Animated Segmented Filter Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(CircleShape)
                .background(LoomColors.BgSubtle)
                .padding(4.dp),
        ) {
            LibraryTab.entries.forEach { tab ->
                val active = state.libraryTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (active) LoomColors.BgWhite else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        fontFamily = LoomUiFont,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp,
                        color = if (active) LoomColors.TextPrimary else LoomColors.TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        AnimatedContent(
            targetState = state.libraryTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "library-tab",
            modifier = Modifier.weight(1f),
        ) { tab ->
            when (tab) {
                LibraryTab.Playlists -> {
                    BoxWithConstraints {
                        val gap = 14.dp
                        val columns = if (maxWidth > 560.dp) 4 else 2
                        val card = (maxWidth - 36.dp - gap * (columns - 1)) / columns
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = bottomPadding + 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                OwnCollections(
                                    likedCount = state.likedTracks.size,
                                    savedCount = state.cachedTracks.size,
                                    onOpenLiked = { onOpenPage(AppPage.LikedSongs) },
                                    onOpenSaved = { onOpenPage(AppPage.CachedSongs) },
                                )
                            }
                            gridItems(state.playlists, key = { it.id }) { pl ->
                                ShelfCard(
                                    title = pl.name,
                                    subtitle = if (pl.isPublic) "Public playlist" else "Private playlist",
                                    width = card,
                                    onClick = { onOpenPage(AppPage.Playlist(pl.id)) },
                                ) {
                                    LoomPlaylistArt(
                                        playlist = pl,
                                        tileUrls = state.playlistCovers[pl.id].orEmpty(),
                                        size = card,
                                        radius = 24.dp,
                                    )
                                }
                            }
                        }
                    }
                }

                LibraryTab.Liked -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = bottomPadding + 20.dp),
                    ) {
                        if (state.likedTracks.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LoomPrimaryButton(
                                        onClick = { onPlayTrack(state.likedTracks.first(), state.likedTracks) },
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.PlayArrow, null, tint = LoomColors.OnAccent, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Play all", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = LoomColors.OnAccent)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .clip(CircleShape)
                                            .background(LoomColors.BgSubtle)
                                            .clickable { onPlayShuffled(state.likedTracks) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Shuffle, null, tint = LoomColors.TextPrimary, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Shuffle", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                                        }
                                    }
                                }
                            }
                            item {
                                MixCard(
                                    MixSettings.LIKED, state.mixSettings, mixActions, Modifier.padding(vertical = 6.dp),
                                    state.mixSorting, state.sortUndo, sortable = state.likedTracks.size > 2,
                                )
                            }
                        }
                        itemsIndexed(state.likedTracks, key = { _, t -> t.id }) { idx, tr ->
                            LoomTrackRow(
                                track = tr,
                                index = idx,
                                isCurrent = state.currentTrack?.id == tr.id,
                                isLiked = true,
                                onPlay = { onPlayTrack(tr, state.likedTracks) },
                                onArtistClick = onArtistClick,
                                onMoreClick = { onTrackMore(tr) },
                            )
                        }
                    }
                }

                LibraryTab.Recent -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = bottomPadding + 20.dp),
                    ) {
                        items(state.recentTracks, key = { it.id }) { tr ->
                            LoomTrackRow(
                                track = tr,
                                isCurrent = state.currentTrack?.id == tr.id,
                                isLiked = tr.id in state.likedIds,
                                onPlay = { onPlayTrack(tr, state.recentTracks) },
                                onArtistClick = onArtistClick,
                                onMoreClick = { onTrackMore(tr) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun trackCount(n: Int) = "$n track${if (n == 1) "" else "s"}"

@Composable
fun LikedSongsScreen(
    state: LoomUiState,
    onBack: () -> Unit,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    mixActions: MixActions,
    bottomPadding: Dp,
) {
    TrackCollection(
        state = state,
        title = "Liked Songs",
        details = "${state.likedTracks.size} saved ${if (state.likedTracks.size == 1) "track" else "tracks"}",
        bandColors = listOf(LoomColors.BrandPrimary),
        tracks = state.likedTracks,
        emptyText = "Tap the heart on any track to keep it here.",
        onBack = onBack,
        onPlayTrack = onPlayTrack,
        onPlayShuffled = onPlayShuffled,
        onArtistClick = onArtistClick,
        onTrackMore = onTrackMore,
        mixSource = MixSettings.LIKED,
        mixActions = mixActions,
        bottomPadding = bottomPadding,
        artwork = { LoomLikedArt(size = 210.dp, radius = 21.dp) },
    )
}

@Composable
fun CachedSongsScreen(
    state: LoomUiState,
    onBack: () -> Unit,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    onOpenSettings: () -> Unit,
    bottomPadding: Dp,
) {
    TrackCollection(
        state = state,
        title = "Cached Songs",
        details = "${trackCount(state.cachedTracks.size)} on this phone, ${formatSize(state.cacheBytes)}. They start at once, even offline.",
        bandColors = listOf(LoomColors.AccentDeep),
        tracks = state.cachedTracks,
        emptyText = "Songs you play are kept here, and start at once the next time. On Wi-Fi, Loom also saves a few it expects you to play.",
        onBack = onBack,
        onPlayTrack = onPlayTrack,
        onPlayShuffled = onPlayShuffled,
        onArtistClick = onArtistClick,
        onTrackMore = onTrackMore,
        bottomPadding = bottomPadding,
        topActions = {
            LoomIconButton(Icons.Rounded.Tune, "Cache settings", onOpenSettings, background = LoomColors.BgWhite)
        },
        artwork = {
            WovenArt(
                R.drawable.woven_saved,
                Modifier.size(210.dp).clip(RoundedCornerShape(21.dp)).background(LoomColors.AccentDeep),
            )
        },
    )
}

fun formatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    val gb = mb / 1024
    return when {
        mb < 1000 -> "%.0f MB".format(Locale.US, mb)
        gb % 1.0 < 0.05 -> "%.0f GB".format(Locale.US, gb)
        else -> "%.1f GB".format(Locale.US, gb)
    }
}

private val MIX_BANDS = listOf(0xFFC78666, 0xFF67A79B, 0xFFD1A04D, 0xFFB97395, 0xFF8898CE)

@Composable
fun MixScreen(
    mix: DailyMix?,
    state: LoomUiState,
    onBack: () -> Unit,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayAll: (List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    bottomPadding: Dp,
) {
    val art = ((mix?.number ?: 1) - 1).mod(DAILY_MIX_ART.size)
    TrackCollection(
        state = state,
        title = mix?.name ?: "Daily mix",
        details = mix?.let { "${it.blurb}\n${trackCount(it.tracks.size)}, ${it.minutes} min. New every day." }.orEmpty(),
        bandColors = listOf(Color(MIX_BANDS[art])),
        tracks = mix?.tracks.orEmpty(),
        emptyText = "This mix has made way for a new one.",
        onBack = onBack,
        onPlayTrack = onPlayTrack,
        onPlayAll = onPlayAll,
        playLabel = "Play mix",
        onPlayShuffled = onPlayShuffled,
        onArtistClick = onArtistClick,
        onTrackMore = onTrackMore,
        bottomPadding = bottomPadding,
        artwork = { WovenArt(DAILY_MIX_ART[art], Modifier.size(210.dp).clip(RoundedCornerShape(21.dp))) },
    )
}

/** Header, actions, search field and track list shared by playlists, mixes and Liked Songs. */
@Composable
private fun TrackCollection(
    state: LoomUiState,
    title: String,
    details: String,
    bandColors: List<Color>,
    tracks: List<ApiTrack>,
    emptyText: String,
    onBack: () -> Unit,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    bottomPadding: Dp,
    topActions: @Composable RowScope.() -> Unit = {},
    onPlayAll: (List<ApiTrack>) -> Unit = { onPlayTrack(it.first(), it) },
    /** For the lists that can be mixed. */
    mixSource: String? = null,
    mixActions: MixActions? = null,
    playLabel: String = "Play all",
    artwork: @Composable () -> Unit,
) {
    var query by rememberSaveable(title) { mutableStateOf("") }
    val needle = query.trim()
    val shown = tracks.withIndex().filter { (_, t) ->
        needle.isEmpty() || t.title.contains(needle, ignoreCase = true) ||
            t.artists.any { it.contains(needle, ignoreCase = true) } ||
            t.album.orEmpty().contains(needle, ignoreCase = true)
    }

    val mixed = mixSource != null && state.mixSettings.source(mixSource).on

    // Songs are moved among all the others, not among a few found ones.
    val movable = mixSource != null && mixActions != null && needle.isEmpty() && tracks.size > 1
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    // A new one for each order, so that rows are in place the very moment the list changes.
    val drag = remember(tracks) { DragList(list, scope) }
    fun move(from: Int, to: Int) {
        // The same song twice side by side: nothing would change.
        if ((minOf(from, to)..maxOf(from, to)).all { tracks.getOrNull(it) == tracks.getOrNull(from) }) drag.clear()
        if (mixSource != null) mixActions?.move?.invoke(mixSource, from, to)
    }
    LaunchedEffect(drag, drag.held) {
        if (drag.held) with(density) { drag.scrollNearEdges(bottomPadding.toPx(), 90.dp.toPx()) }
    }

    Box(
        Modifier.fillMaxSize().background(LoomColors.BgWhite).clipToBounds()
            .then(if (movable) Modifier.dragArea(drag, { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }, ::move) else Modifier),
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
    ) {
        item {
            WovenHeader(
                bandColors = bandColors,
                title = title,
                onBack = onBack,
                artwork = artwork,
                topActions = topActions,
            ) {
                Text(details, fontFamily = LoomUiFont, fontSize = 14.sp, color = LoomColors.TextSecondary)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LoomPrimaryButton(
                    enabled = tracks.isNotEmpty(),
                    onClick = { onPlayAll(tracks) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = LoomColors.OnAccent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(playLabel, fontFamily = LoomUiFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = LoomColors.OnAccent)
                    }
                }
                LoomIconButton(
                    icon = Icons.Rounded.Shuffle,
                    description = "Shuffle",
                    enabled = tracks.isNotEmpty(),
                    onClick = { onPlayShuffled(tracks) },
                )
                if (tracks.isNotEmpty()) {
                    TrackSearchField(query, { query = it }, Modifier.weight(1f))
                }
            }
        }
        if (mixSource != null && mixActions != null && tracks.size > 1) {
            item {
                MixCard(
                    mixSource, state.mixSettings, mixActions, Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp),
                    state.mixSorting, state.sortUndo, sortable = tracks.size > 2,
                )
            }
        }
        if (shown.isEmpty()) {
            item {
                Text(
                    text = if (tracks.isEmpty()) emptyText else "No track matches “$needle”.",
                    fontFamily = LoomUiFont,
                    fontSize = 14.sp,
                    color = LoomColors.TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .background(LoomColors.BgAlabaster, RoundedCornerShape(14.dp))
                        .padding(22.dp),
                )
            }
        }
        // One continuous grey block: only its first and last rows are rounded.
        itemsIndexed(shown, key = { _, item -> RowKey(item.index, item.value.id) }) { position, item ->
            val top = if (position == 0) 24.dp else 0.dp
            val bottom = if (position == shown.lastIndex) 24.dp else 0.dp
            val inHand = drag.from == item.index
            val aside by animateFloatAsState(drag.shift(item.index), label = "aside")
            Box(
                Modifier
                    .padding(horizontal = 12.dp)
                    .background(LoomColors.BgAlabaster, RoundedCornerShape(top, top, bottom, bottom))
                    .graphicsLayer {
                        translationY = aside
                        alpha = if (inHand) 0f else 1f
                    }
                    .padding(start = 5.dp, end = 5.dp, top = if (position == 0) 5.dp else 1.dp, bottom = if (position == shown.lastIndex) 5.dp else 1.dp),
            ) {
                Column {
                    LoomTrackRow(
                        track = item.value,
                        isCurrent = state.currentTrack?.id == item.value.id,
                        isLiked = item.value.id in state.likedIds,
                        onPlay = { onPlayTrack(item.value, tracks) },
                        onArtistClick = onArtistClick,
                        onMoreClick = { onTrackMore(item.value) },
                        raised = true,
                        tempo = if (mixed) state.heardSongs[item.value.id]?.tempoAndKey() else null,
                        handle = if (!movable) null else {
                            {
                                DragHandle(
                                    title = item.value.title,
                                    onGrab = {
                                        drag.start(item.index)
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onStep = { by -> if (item.index + by in tracks.indices) move(item.index, item.index + by) },
                                )
                            }
                        },
                    )
                    // Only between songs that do follow each other: a search leaves some out.
                    val next = shown.getOrNull(position + 1)?.takeIf { mixed && it.index == item.index + 1 && it.value.id != item.value.id }
                    if (next != null && mixSource != null && mixActions != null) {
                        // While a song is in the air, who follows whom is not known.
                        Box(Modifier.graphicsLayer { alpha = if (drag.active) 0f else 1f }) {
                            MixLink(
                                source = mixSource,
                                settings = state.mixSettings,
                                from = item.value,
                                to = next.value,
                                heard = state.heardSongs,
                                live = state.currentTrack?.id == item.value.id && state.mixReadyId == next.value.id,
                                onEdit = { mixActions.edit(mixSource, item.value, next.value) },
                            )
                        }
                    }
                }
            }
        }
    }
    tracks.getOrNull(drag.from)?.let { track ->
        Box(
            Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { }
                .offset { IntOffset(0, drag.top.roundToInt()) }
                .padding(horizontal = 17.dp, vertical = 1.dp)
                .shadow(12.dp, RoundedCornerShape(20.dp))
                .background(if (LoomColors.IsDark) LoomColors.BgSubtle else LoomColors.BgWhite, RoundedCornerShape(20.dp)),
        ) {
            LoomTrackRow(
                track = track,
                isCurrent = false,
                isLiked = track.id in state.likedIds,
                onPlay = {},
                onArtistClick = {},
                onMoreClick = {},
                tempo = if (mixed) state.heardSongs[track.id]?.tempoAndKey() else null,
                handle = { DragHandle(track.title, {}, null) },
            )
        }
    }
    }
}

@Composable
private fun TrackSearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        cursorBrush = SolidColor(LoomColors.BrandPrimary),
        textStyle = TextStyle(fontFamily = LoomUiFont, fontSize = 15.sp, color = LoomColors.TextPrimary),
        modifier = modifier,
    ) { field ->
        Row(
            modifier = Modifier
                .height(44.dp)
                .background(LoomColors.BgSubtle, CircleShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = LoomColors.TextMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text("Search", fontFamily = LoomUiFont, fontSize = 15.sp, color = LoomColors.TextMuted)
                }
                field()
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    state: LoomUiState,
    onBack: () -> Unit,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onTogglePublic: () -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    mixActions: MixActions,
    bottomPadding: Dp,
) {
    val pl = state.activePlaylist
    val tracks = state.activePlaylistItems.map { it.track }

    if (state.activePlaylistLoading && pl == null) {
        Box(Modifier.fillMaxSize().background(LoomColors.BgWhite).statusBarsPadding(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = LoomColors.BrandPrimary)
        }
        return
    }
    if (pl == null) {
        Column(Modifier.fillMaxSize().background(LoomColors.BgWhite).statusBarsPadding().padding(20.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary) }
            Text("Playlist not found.", color = LoomColors.TextSecondary)
        }
        return
    }

    TrackCollection(
        state = state,
        title = pl.name,
        details = "${if (pl.isPublic) "Public" else "Private"} playlist, ${trackCount(tracks.size)}",
        bandColors = rememberBandColors(listOfNotNull(pl.coverUrl).ifEmpty { state.playlistCovers[pl.id].orEmpty() }),
        tracks = tracks,
        emptyText = "This playlist is empty. Hold any track to add it here.",
        onBack = onBack,
        onPlayTrack = onPlayTrack,
        onPlayShuffled = onPlayShuffled,
        onArtistClick = onArtistClick,
        onTrackMore = onTrackMore,
        mixSource = pl.id,
        mixActions = mixActions,
        bottomPadding = bottomPadding,
        topActions = {
            LoomIconButton(
                icon = if (pl.isPublic) Icons.Rounded.Public else Icons.Rounded.Lock,
                description = if (pl.isPublic) "Make private" else "Make public",
                onClick = onTogglePublic,
                background = LoomColors.BgWhite,
            )
            LoomIconButton(
                icon = Icons.Rounded.Delete,
                description = "Delete playlist",
                onClick = { onDeletePlaylist(pl.id) },
                tint = LoomColors.Danger,
                background = LoomColors.BgWhite,
            )
        },
        artwork = {
            LoomPlaylistArt(
                playlist = pl,
                tileUrls = state.playlistCovers[pl.id].orEmpty(),
                size = 210.dp,
                radius = 10.dp,
            )
        },
    )
}

@Composable
fun ImportPlaylistScreen(
    state: LoomUiState,
    onBack: () -> Unit,
    onStartImport: (String, String?) -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    var url by remember { mutableStateOf("") }
    var customName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary)
        }
        Spacer(Modifier.height(10.dp))
        PageTitle("Import from", "anywhere", size = 36.sp)
        Text(
            text = "Paste a Spotify, Apple Music, Deezer, YouTube, or Liner playlist link to bring it straight into Loom.",
            fontSize = 13.5.sp,
            color = LoomColors.TextSecondary,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(20.dp))

        val colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LoomColors.BrandPrimary,
            unfocusedBorderColor = LoomColors.BorderDefault,
            focusedContainerColor = LoomColors.BgAlabaster,
            unfocusedContainerColor = LoomColors.BgAlabaster,
            focusedTextColor = LoomColors.TextPrimary,
            unfocusedTextColor = LoomColors.TextPrimary,
            focusedLabelColor = LoomColors.BrandPrimary,
            unfocusedLabelColor = LoomColors.TextSecondary,
            cursorColor = LoomColors.BrandPrimary,
        )
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Playlist URL") },
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            colors = colors,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = customName,
            onValueChange = { customName = it },
            label = { Text("Custom name (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = colors,
            modifier = Modifier.fillMaxWidth(),
        )

        state.importError?.let { err ->
            Spacer(Modifier.height(10.dp))
            Text(err, color = LoomColors.Danger, fontSize = 13.sp)
        }

        Spacer(Modifier.height(18.dp))
        LoomPrimaryButton(
            radius = 10.dp,
            enabled = !state.importLoading,
            onClick = { onStartImport(url, customName.takeIf { it.isNotBlank() }) },
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            if (state.importLoading) {
                CircularProgressIndicator(color = LoomColors.OnAccent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
                Text("Start import", fontWeight = FontWeight.Bold, color = LoomColors.OnAccent, fontSize = 15.sp)
            }
        }

        state.importJob?.let { job ->
            Spacer(Modifier.height(22.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoomColors.BgAlabaster)
                    .padding(16.dp),
            ) {
                Text(
                    text = "Status: ${job.status.lowercase()}",
                    fontFamily = LoomDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Spacer(Modifier.height(6.dp))
                val progress = if (job.totalTracks > 0) {
                    (job.matchedTracks.toFloat() / job.totalTracks.toFloat()).coerceIn(0f, 1f)
                } else 0f
                LinearProgressIndicator(
                    progress = { progress },
                    color = LoomColors.BrandPrimary,
                    trackColor = LoomColors.BgSubtle,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Matched ${job.matchedTracks} / ${job.totalTracks} tracks (${job.failedCount} unmatched)",
                    fontSize = 12.5.sp,
                    color = LoomColors.TextSecondary,
                )
                job.error?.let { err ->
                    Spacer(Modifier.height(8.dp))
                    Text(err, fontSize = 12.5.sp, color = LoomColors.Danger)
                }
                if (!job.targetPlaylistId.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { onOpenPlaylist(job.targetPlaylistId) }) {
                        Text("Open imported playlist", color = LoomColors.AccentInk, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoomColors.BgWhite,
        shape = RoundedCornerShape(14.dp),
        title = { Text("New Playlist", fontFamily = LoomDisplayFont, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Late Night Vibes...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onCreate(name) }) {
                Text("Create", color = LoomColors.AccentInk, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LoomColors.TextSecondary)
            }
        },
    )
}
