package tech.nordicproject.loom.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.DomedPrimarySurface
import tech.nordicproject.loom.ui.components.LoomCoverImage
import tech.nordicproject.loom.ui.components.LoomTrackRow
import tech.nordicproject.loom.ui.components.SectionHeading
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

@Composable
fun ArtistScreen(
    state: LoomUiState,
    onBack: () -> Unit,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onStartRadio: (ApiTrack) -> Unit,
    onOpenPage: (AppPage) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    bottomPadding: Dp,
) {
    if (state.artistLoading) {
        Box(
            Modifier.fillMaxSize().background(LoomColors.BgWhite).statusBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = LoomColors.BrandPrimary)
        }
        return
    }
    val artist = state.activeArtist
    if (artist == null) {
        Column(Modifier.fillMaxSize().background(LoomColors.BgWhite).statusBarsPadding().padding(20.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary) }
            Text(state.artistError ?: "Artist unavailable.", color = LoomColors.TextSecondary)
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // Rounded Artist Hero Banner
        item {
            val shape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp)
                    .height(230.dp)
                    .clip(shape)
                    .background(Color(0xFF1A1A20)),
            ) {
                if (!artist.bannerUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artist.bannerUrl,
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(shape),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x55111114), Color(0x88111114), Color(0xE8111114))
                            )
                        ),
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                ) {
                    Text(
                        text = "ARTIST",
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.2.sp,
                        color = LoomColors.BrandPeach,
                    )
                    Text(
                        text = artist.name,
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        artist.monthlyListeners?.let { StatPill(it) }
                        artist.subscribers?.let { StatPill("$it followers") }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DomedPrimarySurface(
                            radius = 12.dp,
                            enabled = artist.topSongs.isNotEmpty(),
                            onClick = { onPlayTrack(artist.topSongs.first(), artist.topSongs) },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable(enabled = artist.topSongs.isNotEmpty()) { onPlayShuffled(artist.topSongs) }
                                .padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Shuffle, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Shuffle", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable(enabled = artist.topSongs.isNotEmpty()) { onStartRadio(artist.topSongs.first()) }
                                .padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Radio, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Radio", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Top Songs
        if (artist.topSongs.isNotEmpty()) {
            item {
                SectionHeading("Top", "songs", modifier = Modifier.padding(horizontal = 20.dp))
            }
            itemsIndexed(artist.topSongs.take(10), key = { _, t -> t.id }) { idx, tr ->
                LoomTrackRow(
                    track = tr,
                    index = idx,
                    isCurrent = state.currentTrack?.id == tr.id,
                    isLiked = tr.id in state.likedIds,
                    onPlay = { onPlayTrack(tr, artist.topSongs) },
                    onArtistClick = onArtistClick,
                    onMoreClick = { onTrackMore(tr) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }

        // Albums
        if (artist.albums.isNotEmpty()) {
            item {
                Column {
                    SectionHeading("Albums", "", modifier = Modifier.padding(horizontal = 20.dp))
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(artist.albums, key = { it.browseId }) { alb ->
                            Column(
                                modifier = Modifier
                                    .width(134.dp)
                                    .clickable { onOpenPage(AppPage.Album(alb.browseId)) },
                            ) {
                                LoomCoverImage(alb.coverUrl, 134.dp, 16.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(alb.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(alb.subtitle.ifEmpty { "Album" }, fontSize = 11.5.sp, color = LoomColors.TextMuted, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Singles & EPs
        if (artist.singles.isNotEmpty()) {
            item {
                Column {
                    SectionHeading("Singles", "& EPs", modifier = Modifier.padding(horizontal = 20.dp))
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(artist.singles, key = { it.browseId }) { alb ->
                            Column(
                                modifier = Modifier
                                    .width(134.dp)
                                    .clickable { onOpenPage(AppPage.Album(alb.browseId)) },
                            ) {
                                LoomCoverImage(alb.coverUrl, 134.dp, 16.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(alb.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(alb.subtitle.ifEmpty { "Single" }, fontSize = 11.5.sp, color = LoomColors.TextMuted, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Related Artists
        if (artist.relatedArtists.isNotEmpty()) {
            item {
                Column {
                    SectionHeading("Fans", "also like", modifier = Modifier.padding(horizontal = 20.dp))
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(artist.relatedArtists, key = { it.browseId }) { rel ->
                            Column(
                                modifier = Modifier
                                    .width(106.dp)
                                    .clickable { onOpenPage(AppPage.Artist(rel.browseId)) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                LoomCoverImage(rel.avatarUrl, 86.dp, 43.dp, modifier = Modifier.clip(CircleShape))
                                Spacer(Modifier.height(6.dp))
                                Text(rel.name, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Artist Bio
        if (!artist.description.isNullOrBlank()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(LoomColors.BgAlabaster)
                        .border(1.dp, LoomColors.BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                ) {
                    Text("About", fontFamily = LoomDisplayFont, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = artist.description,
                        fontFamily = LoomUiFont,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = LoomColors.TextSecondary,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, fontFamily = LoomUiFont, fontSize = 11.5.sp, color = Color.White, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun CollectionDetailScreen(
    isAlbum: Boolean,
    state: LoomUiState,
    onBack: () -> Unit,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onOpenArtist: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    bottomPadding: Dp,
) {
    if (state.collectionLoading) {
        Box(
            Modifier.fillMaxSize().background(LoomColors.BgWhite).statusBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = LoomColors.BrandPrimary)
        }
        return
    }
    val col = state.activeCollection
    if (col == null) {
        Column(Modifier.fillMaxSize().background(LoomColors.BgWhite).statusBarsPadding().padding(20.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary) }
            Text(state.collectionError ?: "Collection unavailable.", color = LoomColors.TextSecondary)
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LoomColors.TextPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LoomCoverImage(col.coverUrl, size = 128.dp, radius = 18.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAlbum) "ALBUM" else "PLAYLIST",
                            fontFamily = LoomUiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 1.sp,
                            color = LoomColors.BrandPrimary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = col.title,
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 21.sp,
                            color = LoomColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!col.artistName.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = col.artistName,
                                fontFamily = LoomUiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = LoomColors.BrandPrimary,
                                modifier = Modifier.clickable {
                                    if (!col.artistBrowseId.isNullOrBlank()) onOpenArtist(col.artistBrowseId)
                                    else onArtistClick(col.artistName)
                                },
                            )
                        }
                        if (col.subtitle.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(col.subtitle, fontSize = 12.sp, color = LoomColors.TextMuted, maxLines = 2)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DomedPrimarySurface(
                        radius = 12.dp,
                        enabled = col.tracks.isNotEmpty(),
                        onClick = { onPlayTrack(col.tracks.first(), col.tracks) },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Play All", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LoomColors.BgSubtle)
                            .border(1.dp, LoomColors.BorderDefault, RoundedCornerShape(12.dp))
                            .clickable(enabled = col.tracks.isNotEmpty()) { onPlayShuffled(col.tracks) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shuffle, null, tint = LoomColors.TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = LoomColors.TextPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        itemsIndexed(col.tracks, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
            LoomTrackRow(
                track = track,
                index = idx,
                isCurrent = state.currentTrack?.id == track.id,
                isLiked = track.id in state.likedIds,
                onPlay = { onPlayTrack(track, col.tracks) },
                onArtistClick = onArtistClick,
                onMoreClick = { onTrackMore(track) },
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}
