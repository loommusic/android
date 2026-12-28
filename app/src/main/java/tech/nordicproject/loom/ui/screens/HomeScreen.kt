package tech.nordicproject.loom.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.DAILY_MIX_ART
import tech.nordicproject.loom.ui.components.DailyMixes
import tech.nordicproject.loom.ui.components.LoomPrimaryButton
import tech.nordicproject.loom.ui.components.LoomCoverImage
import tech.nordicproject.loom.ui.components.LoomIconButton
import tech.nordicproject.loom.ui.components.LoomLikedArt
import tech.nordicproject.loom.ui.components.LoomPlaylistArt
import tech.nordicproject.loom.ui.components.LoomTrackRow
import tech.nordicproject.loom.ui.components.LoomUserAvatar
import tech.nordicproject.loom.ui.components.PageTitle
import tech.nordicproject.loom.ui.components.SectionHeading
import tech.nordicproject.loom.ui.components.ShelfCard
import tech.nordicproject.loom.ui.components.WovenArt
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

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
    val mixes = remember(state.recommendations, state.recentTracks.isEmpty(), state.likedTracks.isEmpty()) {
        DailyMixes.of(state.recommendations, state.recentTracks, state.likedTracks)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
    ) {
        // Brand and account
        item {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_loom_logo),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(LoomColors.BrandPrimary),
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Loom",
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        color = LoomColors.TextPrimary,
                    )
                }
                LoomUserAvatar(
                    user = state.user,
                    size = 40.dp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenPage(AppPage.Settings) },
                )
            }
        }

        // Woven hero: the title starts where the weave dissolves
        item {
            Box(Modifier.fillMaxWidth()) {
                WovenArt(
                    res = R.drawable.woven_hero_m,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.3f),
                    threads = listOf(LoomColors.BrandPrimary),
                )
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.fillMaxWidth().aspectRatio(1.65f))
                    Column(Modifier.padding(horizontal = 18.dp)) {
                        val firstName = displayName.substringBefore(' ')
                        PageTitle("Your mix,\n", firstName, size = if (firstName.length > 9) 44.sp else 58.sp)
                        Text(
                            text = "Tuned around $topArtist and your recent sessions.",
                            fontFamily = LoomUiFont,
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp,
                            color = LoomColors.TextSecondary,
                            modifier = Modifier.padding(top = 10.dp).widthIn(max = 280.dp),
                        )
                        Row(
                            modifier = Modifier.padding(top = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LoomPrimaryButton(
                                enabled = allMixTracks.isNotEmpty(),
                                onClick = { onPlayTrack(allMixTracks.first(), allMixTracks) },
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                                modifier = Modifier.height(44.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = LoomColors.OnAccent, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play mix", fontFamily = LoomUiFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = LoomColors.OnAccent)
                                }
                            }
                            LoomIconButton(
                                icon = Icons.Rounded.Shuffle,
                                description = "Shuffle mix",
                                enabled = allMixTracks.isNotEmpty(),
                                onClick = { onPlayShuffled(allMixTracks) },
                            )
                        }
                    }
                }
            }
        }

        if (mixes.isNotEmpty()) {
            item {
                Column(Modifier.padding(top = 30.dp)) {
                    SectionHeading("Daily", "mixes", modifier = Modifier.padding(horizontal = 18.dp))
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(mixes, key = { it.number }) { mix ->
                            ShelfCard(
                                title = "Mix ${mix.number}",
                                subtitle = mix.artists,
                                width = 158.dp,
                                onClick = { onPlayTrack(mix.tracks.first(), mix.tracks) },
                            ) {
                                WovenArt(
                                    res = DAILY_MIX_ART[mix.number - 1],
                                    modifier = Modifier.size(158.dp).clip(RoundedCornerShape(10.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Your Playlists & Liked Songs Horizontal Carousel
        item {
            Column(Modifier.padding(top = 30.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeading("Your", "library")
                    Text(
                        text = "Open",
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = LoomColors.AccentInk,
                        modifier = Modifier.clickable { onOpenPage(AppPage.Library) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .clickable { onOpenPage(AppPage.LikedSongs) },
                        ) {
                            LoomLikedArt(size = 136.dp, radius = 10.dp)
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
                                radius = 10.dp,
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
                Column(modifier = Modifier.padding(horizontal = 18.dp).padding(top = 30.dp)) {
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
                Column(Modifier.padding(top = 30.dp)) {
                    SectionHeading("Recently", "played", modifier = Modifier.padding(horizontal = 18.dp))
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(state.recentTracks.take(12), key = { it.id }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(132.dp)
                                    .clickable { onPlayTrack(track, state.recentTracks) },
                            ) {
                                Box {
                                    LoomCoverImage(track.coverUrl, size = 132.dp, radius = 10.dp)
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
                Column(Modifier.padding(top = 30.dp)) {
                    SectionHeading("More for", "you", modifier = Modifier.padding(horizontal = 18.dp))
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(state.recommendations.drop(5).take(12), key = { it.id }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(132.dp)
                                    .clickable { onPlayTrack(track, state.recommendations) },
                            ) {
                                LoomCoverImage(track.coverUrl, size = 132.dp, radius = 10.dp)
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
