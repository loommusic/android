package tech.nordicproject.loom.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.state.LibraryTab
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.DomedPrimarySurface
import tech.nordicproject.loom.ui.components.LoomLikedArt
import tech.nordicproject.loom.ui.components.LoomPlaylistArt
import tech.nordicproject.loom.ui.components.LoomTrackRow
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
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Library",
                fontFamily = LoomDisplayFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 28.sp,
                color = LoomColors.TextPrimary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LoomColors.BgSubtle)
                        .border(1.dp, LoomColors.BorderDefault, RoundedCornerShape(12.dp))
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
                DomedPrimarySurface(
                    radius = 12.dp,
                    onClick = onCreatePlaylistClick,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(38.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New", fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    }
                }
            }
        }

        // Animated Segmented Filter Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LoomColors.BgSubtle)
                .padding(4.dp),
        ) {
            LibraryTab.entries.forEach { tab ->
                val active = state.libraryTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) LoomColors.BgWhite else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        fontFamily = LoomUiFont,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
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
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 20.dp, end = 20.dp, bottom = bottomPadding + 20.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Liked Songs Card
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(LoomColors.BgAlabaster)
                                    .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(16.dp))
                                    .clickable { onOpenPage(AppPage.LikedSongs) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LoomLikedArt(size = 60.dp, radius = 14.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Liked Songs",
                                        fontFamily = LoomDisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = LoomColors.TextPrimary,
                                    )
                                    Text(
                                        text = "${state.likedTracks.size} saved tracks",
                                        fontFamily = LoomUiFont,
                                        fontSize = 12.5.sp,
                                        color = LoomColors.TextMuted,
                                    )
                                }
                            }
                        }

                        items(state.playlists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(LoomColors.BgAlabaster)
                                    .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(16.dp))
                                    .clickable { onOpenPage(AppPage.Playlist(pl.id)) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LoomPlaylistArt(
                                    playlist = pl,
                                    tileUrls = state.playlistCovers[pl.id].orEmpty(),
                                    size = 60.dp,
                                    radius = 14.dp,
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.name,
                                        fontFamily = LoomDisplayFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = LoomColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (pl.isPublic) "Public playlist" else "Private playlist",
                                        fontFamily = LoomUiFont,
                                        fontSize = 12.5.sp,
                                        color = LoomColors.TextMuted,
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
                                    DomedPrimarySurface(
                                        radius = 12.dp,
                                        onClick = { onPlayTrack(state.likedTracks.first(), state.likedTracks) },
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Play All", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Color.White)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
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

@Composable
fun LikedSongsScreen(
    state: LoomUiState,
    onBack: () -> Unit,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    bottomPadding: Dp,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(LoomColors.BgWhite).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LoomLikedArt(size = 112.dp, radius = 18.dp)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("COLLECTION", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = LoomColors.BrandPrimary)
                        Text("Liked Songs", fontFamily = LoomDisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                        Text("${state.likedTracks.size} tracks", fontSize = 13.sp, color = LoomColors.TextMuted)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DomedPrimarySurface(
                        radius = 12.dp,
                        enabled = state.likedTracks.isNotEmpty(),
                        onClick = { onPlayTrack(state.likedTracks.first(), state.likedTracks) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play All", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LoomColors.BgSubtle)
                            .clickable(enabled = state.likedTracks.isNotEmpty()) { onPlayShuffled(state.likedTracks) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Shuffle", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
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
                modifier = Modifier.padding(horizontal = 12.dp),
            )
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

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(LoomColors.BgWhite).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = onTogglePublic) {
                            Icon(
                                imageVector = if (pl.isPublic) Icons.Rounded.Public else Icons.Rounded.Lock,
                                contentDescription = "Toggle visibility",
                                tint = LoomColors.TextSecondary,
                            )
                        }
                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                            Icon(Icons.Rounded.Delete, "Delete playlist", tint = LoomColors.Danger)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LoomPlaylistArt(
                        playlist = pl,
                        tileUrls = state.playlistCovers[pl.id].orEmpty(),
                        size = 116.dp,
                        radius = 18.dp,
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (pl.isPublic) "PUBLIC PLAYLIST" else "PRIVATE PLAYLIST",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = LoomColors.BrandPrimary,
                        )
                        Text(
                            text = pl.name,
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 23.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("${tracks.size} tracks", fontSize = 13.sp, color = LoomColors.TextMuted)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DomedPrimarySurface(
                        radius = 12.dp,
                        enabled = tracks.isNotEmpty(),
                        onClick = { onPlayTrack(tracks.first(), tracks) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LoomColors.BgSubtle)
                            .clickable(enabled = tracks.isNotEmpty()) { onPlayShuffled(tracks) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Shuffle", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        itemsIndexed(state.activePlaylistItems, key = { idx, item -> "${item.effectiveId}_$idx" }) { idx, item ->
            LoomTrackRow(
                track = item.track,
                index = idx,
                isCurrent = state.currentTrack?.id == item.track.id,
                isLiked = item.track.id in state.likedIds,
                onPlay = { onPlayTrack(item.track, tracks) },
                onArtistClick = onArtistClick,
                onMoreClick = { onTrackMore(item.track) },
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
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
        Text("Import Playlist", fontFamily = LoomDisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
        Text(
            text = "Paste a Spotify, Apple Music, Deezer, or YouTube playlist link to bring it straight into Loom.",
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
            singleLine = true,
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
        DomedPrimarySurface(
            radius = 14.dp,
            enabled = !state.importLoading,
            onClick = { onStartImport(url, customName.takeIf { it.isNotBlank() }) },
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            if (state.importLoading) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
                Text("Start Import", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
            }
        }

        state.importJob?.let { job ->
            Spacer(Modifier.height(22.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LoomColors.BgAlabaster)
                    .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Text(
                    text = "Status: ${job.status.uppercase()}",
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
                if (!job.targetPlaylistId.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { onOpenPlaylist(job.targetPlaylistId) }) {
                        Text("Open Imported Playlist →", color = LoomColors.BrandPrimary, fontWeight = FontWeight.Bold)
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
        shape = RoundedCornerShape(22.dp),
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
                Text("Create", color = LoomColors.BrandPrimary, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LoomColors.TextSecondary)
            }
        },
    )
}
