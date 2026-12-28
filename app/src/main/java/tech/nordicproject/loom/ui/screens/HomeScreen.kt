package tech.nordicproject.loom.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.data.homeSubtitle
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.DAILY_MIX_ART
import tech.nordicproject.loom.ui.components.LoomCoverImage
import tech.nordicproject.loom.ui.components.LoomIconButton
import tech.nordicproject.loom.ui.components.LoomLikedArt
import tech.nordicproject.loom.ui.components.LoomPlaylistArt
import tech.nordicproject.loom.ui.components.LoomPrimaryButton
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
    onPlayMix: () -> Unit,
    onShuffleMix: () -> Unit,
    onNewPicks: () -> Unit,
    onOpenPage: (AppPage) -> Unit,
    onArtistClick: (String) -> Unit,
    onTrackMore: (ApiTrack) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
) {
    val displayName = state.user?.displayName?.takeIf { it.isNotBlank() }
        ?: state.user?.username ?: "Listener"
    val canPlayMix = state.mixes.isNotEmpty() || state.quickPicks.isNotEmpty() || state.recentTracks.isNotEmpty()
    val pickedIds = state.quickPicks.map { it.track.id }.toSet()
    val moreForYou = state.recommendations.filterNot { it.id in pickedIds }.take(12)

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
                            text = homeSubtitle(state.mixes, state.recentTracks.firstOrNull()),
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
                                enabled = canPlayMix,
                                onClick = onPlayMix,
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
                                enabled = canPlayMix,
                                onClick = onShuffleMix,
                            )
                        }
                    }
                }
            }
        }

        val waiting = state.mixesLoading && state.mixes.isEmpty()
        if (waiting || state.mixes.isNotEmpty()) {
            item(key = "mixes") {
                Column(Modifier.padding(top = 30.dp).animateItem()) {
                    SectionHeading("Daily", "mixes", modifier = Modifier.padding(horizontal = 18.dp))
                    Spacer(Modifier.height(12.dp))
                    AnimatedContent(
                        targetState = waiting,
                        transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(200)) },
                        label = "mixes",
                    ) { loading ->
                        if (loading) {
                            MixPlaceholders()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.mixes, key = { it.number }) { mix ->
                                    ShelfCard(
                                        title = mix.name,
                                        subtitle = mix.blurb,
                                        width = 158.dp,
                                        onClick = { onOpenPage(AppPage.Mix(mix.number)) },
                                    ) {
                                        WovenArt(
                                            res = DAILY_MIX_ART[(mix.number - 1).mod(DAILY_MIX_ART.size)],
                                            modifier = Modifier.size(158.dp).clip(RoundedCornerShape(10.dp)),
                                        )
                                    }
                                }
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

        // Quick Picks: columns of four, one swipe apart
        if (state.quickPicks.isNotEmpty()) {
            item(key = "picks") {
                Column(Modifier.padding(top = 30.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeading("Quick", "picks")
                        RefreshPicksButton(onNewPicks)
                    }
                    Spacer(Modifier.height(4.dp))
                    AnimatedContent(
                        targetState = state.quickPicks,
                        transitionSpec = {
                            (fadeIn(tween(320, delayMillis = 60)) + slideInVertically(tween(320, delayMillis = 60)) { it / 14 })
                                .togetherWith(fadeOut(tween(120)))
                        },
                        label = "picks",
                    ) { picks ->
                        val tracks = picks.map { it.track }
                        val columns = rememberLazyListState()
                        LazyRow(
                            state = columns,
                            flingBehavior = rememberSnapFlingBehavior(columns, SnapPosition.Start),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(picks.chunked(4)) { column ->
                                Column(Modifier.fillParentMaxWidth(0.9f).widthIn(max = 380.dp)) {
                                    column.forEach { (track, why) ->
                                        LoomTrackRow(
                                            track = track,
                                            isCurrent = state.currentTrack?.id == track.id,
                                            isLiked = track.id in state.likedIds,
                                            onPlay = { onPlayTrack(track, tracks) },
                                            onArtistClick = onArtistClick,
                                            onMoreClick = { onTrackMore(track) },
                                            why = why,
                                        )
                                    }
                                }
                            }
                        }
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
        if (moreForYou.isNotEmpty()) {
            item {
                Column(Modifier.padding(top = 30.dp)) {
                    SectionHeading("More for", "you", modifier = Modifier.padding(horizontal = 18.dp))
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(moreForYou, key = { it.id }) { track ->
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

/** One more half turn per tap. */
@Composable
private fun RefreshPicksButton(onClick: () -> Unit) {
    var turns by remember { mutableIntStateOf(0) }
    val angle by animateFloatAsState(turns * 180f, spring(dampingRatio = 0.7f, stiffness = 180f), label = "refresh")
    IconButton(
        onClick = {
            turns++
            onClick()
        },
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Other quick picks",
            tint = LoomColors.TextSecondary,
            modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = angle },
        )
    }
}

/** Breathing cards while today's mixes are being built. */
@Composable
private fun MixPlaceholders() {
    val breath by rememberInfiniteTransition(label = "mixes").animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "breath",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState(), enabled = false)
            .padding(horizontal = 18.dp)
            .graphicsLayer { alpha = breath },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(3) {
            Column(Modifier.width(158.dp)) {
                Box(Modifier.size(158.dp).background(LoomColors.BgSubtle, RoundedCornerShape(10.dp)))
                Box(Modifier.padding(top = 12.dp).size(112.dp, 11.dp).background(LoomColors.BgSubtle, CircleShape))
                Box(Modifier.padding(top = 8.dp).size(76.dp, 11.dp).background(LoomColors.BgSubtle, CircleShape))
            }
        }
    }
}
