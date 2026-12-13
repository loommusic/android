package tech.nordicproject.loom.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.DomedPrimarySurface
import tech.nordicproject.loom.ui.components.LoomCoverImage
import tech.nordicproject.loom.ui.components.LoomLikedArt
import tech.nordicproject.loom.ui.components.LoomPlaylistArt
import tech.nordicproject.loom.ui.components.LoomTrackRow
import tech.nordicproject.loom.ui.components.LoomUserAvatar
import tech.nordicproject.loom.ui.components.SectionHeading
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: LoomUiState,
    onPlayTrack: (ApiTrack, List<ApiTrack>) -> Unit,
    onPlayShuffled: (List<ApiTrack>) -> Unit,
    onOpenPage: (AppPage) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
) {
    val displayName = state.user?.displayName?.takeIf { it.isNotBlank() }
        ?: state.user?.username ?: "Listener"
    val allMixTracks = (state.recommendations + state.recentTracks + state.likedTracks).distinctBy { it.id }
    val topArtist = state.recentTracks.firstOrNull()?.artists?.firstOrNull()
        ?: state.recommendations.firstOrNull()?.artists?.firstOrNull()
        ?: "your favorite artists"
    val heroCovers = (state.recentTracks + state.recommendations)
        .mapNotNull { it.coverUrl }
        .distinct()
        .take(3)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Header: Crisp Loom Brand + User Profile Picture -> Settings
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_loom_logo),
                        contentDescription = "Loom",
                        colorFilter = ColorFilter.tint(LoomColors.BrandPrimary),
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "Loom",
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        color = LoomColors.TextPrimary,
                    )
                }
                LoomUserAvatar(
                    user = state.user,
                    size = 40.dp,
                    modifier = Modifier.clickable { onOpenPage(AppPage.Settings) },
                )
            }
        }

        // Editorial Frosted Grain Hero Banner (Matches Desktop Home 1:1!)
        item {
            val shape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .shadow(10.dp, shape, ambientColor = Color(0x16111114), spotColor = Color(0x16111114))
                    .clip(shape)
                    .border(1.dp, LoomColors.BorderSubtle, shape),
            ) {
                Image(
                    painter = painterResource(R.drawable.playlist_empty),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().clip(shape),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(shape)
                        .background(
                            Brush.linearGradient(
                                if (LoomColors.IsDark) {
                                    listOf(Color(0xF214141C), Color(0xE01A1924), Color(0xCC241C24))
                                } else {
                                    listOf(Color(0xF2FFFFFF), Color(0xE0FFF8F3), Color(0xCCFFEFE4))
                                }
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = LoomColors.BrandPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "PERSONAL MIX",
                                fontFamily = LoomUiFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 1.sp,
                                color = LoomColors.BrandPrimary,
                            )
                        }
                        // Overlapping 3-cover mini stack from recent tracks
                        if (heroCovers.isNotEmpty()) {
                            Box(modifier = Modifier.width(68.dp).height(30.dp)) {
                                heroCovers.forEachIndexed { i, url ->
                                    LoomCoverImage(
                                        url = url,
                                        size = 30.dp,
                                        radius = 8.dp,
                                        modifier = Modifier
                                            .offset(x = (i * 18).dp)
                                            .border(1.5.dp, Color.White, RoundedCornerShape(8.dp)),
                                    )
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Welcome back,",
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            lineHeight = 30.sp,
                            color = LoomColors.TextPrimary,
                        )
                        Text(
                            text = displayName,
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            lineHeight = 30.sp,
                            color = LoomColors.BrandPrimary,
                        )
                    }

                    Text(
                        text = "Tuned around $topArtist and your recent sessions.",
                        fontFamily = LoomUiFont,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = LoomColors.TextSecondary,
                    )

                    Spacer(Modifier.height(2.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DomedPrimarySurface(
                            radius = 12.dp,
                            enabled = allMixTracks.isNotEmpty(),
                            onClick = { onPlayTrack(allMixTracks.first(), allMixTracks) },
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                            modifier = Modifier.height(40.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Play Mix", fontFamily = LoomUiFont, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Color.White)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(LoomColors.BgWhite)
                                .border(1.dp, LoomColors.BorderDefault, RoundedCornerShape(12.dp))
                                .clickable(enabled = allMixTracks.isNotEmpty()) { onPlayShuffled(allMixTracks) }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Shuffle, null, tint = LoomColors.TextPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shuffle", fontFamily = LoomUiFont, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = LoomColors.TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Your Playlists & Liked Songs Horizontal Carousel
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeading("Your", "library")
                    Text(
                        text = "Open Library →",
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = LoomColors.BrandPrimary,
                        modifier = Modifier.clickable { onOpenPage(AppPage.Library) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .clickable { onOpenPage(AppPage.LikedSongs) },
                        ) {
                            LoomLikedArt(size = 136.dp, radius = 16.dp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Liked Songs",
                                fontFamily = LoomUiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = LoomColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${state.likedTracks.size} tracks",
                                fontFamily = LoomUiFont,
                                fontSize = 12.sp,
                                color = LoomColors.TextMuted,
                            )
                        }
                    }
                    items(state.playlists, key = { it.id }) { pl ->
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .clickable { onOpenPage(AppPage.Playlist(pl.id)) },
                        ) {
                            LoomPlaylistArt(
                                playlist = pl,
                                tileUrls = state.playlistCovers[pl.id].orEmpty(),
                                size = 136.dp,
                                radius = 16.dp,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = pl.name,
                                fontFamily = LoomUiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = LoomColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (pl.isPublic) "Public playlist" else "Private playlist",
                                fontFamily = LoomUiFont,
                                fontSize = 12.sp,
                                color = LoomColors.TextMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Quick Picks
        if (state.recommendations.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SectionHeading("Quick", "picks")
                    Spacer(Modifier.height(10.dp))
                    state.recommendations.take(5).forEach { track ->
                        LoomTrackRow(
                            track = track,
                            isCurrent = state.currentTrack?.id == track.id,
                            isLiked = track.id in state.likedIds,
                            onPlay = { onPlayTrack(track, state.recommendations) },
                            onArtistClick = onArtistClick,
                            onMoreClick = { onTrackMore(track) },
                        )
                    }
                }
            }
        }

        // Recently Played (Deduplicated Horizontal Cards)
        if (state.recentTracks.isNotEmpty()) {
            item {
                Column {
                    SectionHeading("Recently", "played", modifier = Modifier.padding(horizontal = 20.dp))
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(state.recentTracks.take(12), key = { it.id }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(132.dp)
                                    .clickable { onPlayTrack(track, state.recentTracks) },
                            ) {
                                Box {
                                    LoomCoverImage(track.coverUrl, size = 132.dp, radius = 16.dp)
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(LoomColors.BrandPrimary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = track.title,
                                    fontFamily = LoomUiFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    color = LoomColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artistLine(),
                                    fontFamily = LoomUiFont,
                                    fontSize = 12.sp,
                                    color = LoomColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Picked For You Discovery Shelf
        if (state.recommendations.size > 5) {
            item {
                Column {
                    SectionHeading("Picked", "for you", modifier = Modifier.padding(horizontal = 20.dp))
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(state.recommendations.drop(5).take(12), key = { it.id }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(132.dp)
                                    .clickable { onPlayTrack(track, state.recommendations) },
                            ) {
                                LoomCoverImage(track.coverUrl, size = 132.dp, radius = 16.dp)
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = track.title,
                                    fontFamily = LoomUiFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    color = LoomColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artistLine(),
                                    fontFamily = LoomUiFont,
                                    fontSize = 12.sp,
                                    color = LoomColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
