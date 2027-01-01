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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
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
import tech.nordicproject.loom.ui.components.LoomPlaylistArt
import tech.nordicproject.loom.ui.components.LoomTrackRow
import tech.nordicproject.loom.ui.components.LoomUserAvatar
import tech.nordicproject.loom.ui.components.OwnCollections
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
    // A name can start with a symbol alone: take the first word that reads as one.
    val firstName = displayName.split(' ').firstOrNull { w -> w.any(Char::isLetterOrDigit) } ?: displayName
    val canPlayMix = state.mixes.isNotEmpty() || state.quickPicks.isNotEmpty() || state.recentTracks.isNotEmpty()
    val pickedIds = state.quickPicks.map { it.track.id }.toSet()
    val moreForYou = state.recommendations.filterNot { it.id in pickedIds }.take(12)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LoomColors.BgWhite),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
    ) {
        // The cloth: accent colour, woven mark, and the title dyed into it
        item(key = "hero") {
            Box(Modifier.fillMaxWidth().background(LoomColors.BrandPrimary)) {
                WovenArt(
                    res = R.drawable.woven_hero_m,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.3f),
                    threads = listOf(LoomColors.Thread),
                )
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.fillMaxWidth().aspectRatio(1.5f))
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 52.dp)) {
                        Text(
                            text = "Your mix,\n$firstName",
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (firstName.length > 9) 48.sp else 64.sp,
                            lineHeight = if (firstName.length > 9) 48.sp else 61.sp,
                            letterSpacing = (-1.6).sp,
                            color = LoomColors.OnAccent,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = homeSubtitle(state.mixes, state.recentTracks.firstOrNull()),
                                fontFamily = LoomUiFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.5.sp,
                                lineHeight = 20.sp,
                                color = LoomColors.OnAccent,
                                modifier = Modifier.weight(1f).padding(end = 14.dp),
                            )
                            HeroButton(Icons.Rounded.Shuffle, "Shuffle mix", 54.dp, LoomColors.OnAccent.copy(alpha = 0.14f), LoomColors.OnAccent, canPlayMix, onShuffleMix)
                            Spacer(Modifier.width(10.dp))
                            HeroButton(Icons.Rounded.PlayArrow, "Play mix", 72.dp, LoomColors.OnAccent, LoomColors.BrandPrimary, canPlayMix, onPlayMix)
                        }
                    }
                }
                LoomUserAvatar(
                    user = state.user,
                    size = 46.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 8.dp, end = 16.dp)
                        .border(3.dp, LoomColors.BgWhite, CircleShape)
                        .clip(CircleShape)
                        .clickable(onClickLabel = "Settings") { onOpenPage(AppPage.Settings) },
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(LoomColors.BgWhite, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)),
                )
            }
        }

        item(key = "own") {
            OwnCollections(
                likedCount = state.likedTracks.size,
                savedCount = state.cachedTracks.size,
                onOpenLiked = { onOpenPage(AppPage.LikedSongs) },
                onOpenSaved = { onOpenPage(AppPage.CachedSongs) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        val waiting = state.mixesLoading && state.mixes.isEmpty()
        if (waiting || state.mixes.isNotEmpty()) {
            item(key = "mixes") {
                Column(Modifier.padding(top = 34.dp).animateItem()) {
                    SectionHeading("Daily", "mixes", modifier = Modifier.padding(horizontal = 20.dp))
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
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.mixes, key = { it.number }) { mix ->
                                    ShelfCard(
                                        title = mix.name,
                                        subtitle = mix.blurb,
                                        width = 216.dp,
                                        onClick = { onOpenPage(AppPage.Mix(mix.number)) },
                                    ) {
                                        WovenArt(
                                            res = DAILY_MIX_ART[(mix.number - 1).mod(DAILY_MIX_ART.size)],
                                            modifier = Modifier.size(216.dp).clip(RoundedCornerShape(26.dp)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.playlists.isNotEmpty()) {
            item(key = "playlists") {
                Column(Modifier.padding(top = 34.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeading("Your", "playlists")
                        Text(
                            text = "See all",
                            fontFamily = LoomUiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = LoomColors.AccentInk,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onOpenPage(AppPage.Library) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.playlists, key = { it.id }) { pl ->
                            ShelfCard(
                                title = pl.name,
                                subtitle = if (pl.isPublic) "Public playlist" else "Private playlist",
                                width = 150.dp,
                                onClick = { onOpenPage(AppPage.Playlist(pl.id)) },
                            ) {
                                LoomPlaylistArt(pl, state.playlistCovers[pl.id].orEmpty(), size = 150.dp, radius = 24.dp)
                            }
                        }
                    }
                }
            }
        }

        // Quick Picks: columns of four, one swipe apart
        if (state.quickPicks.isNotEmpty()) {
            item(key = "picks") {
                Column(Modifier.padding(top = 34.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp),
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

        if (state.recentTracks.isNotEmpty()) {
            item(key = "recent") {
                TrackShelf("Recently", "played", state.recentTracks.take(12), 124.dp) { onPlayTrack(it, state.recentTracks) }
            }
        }

        if (moreForYou.isNotEmpty()) {
            item(key = "more") {
                TrackShelf("More for", "you", moreForYou, 172.dp) { onPlayTrack(it, state.recommendations) }
            }
        }
    }
}

@Composable
private fun TrackShelf(
    lead: String,
    accent: String,
    tracks: List<ApiTrack>,
    size: androidx.compose.ui.unit.Dp,
    onPlay: (ApiTrack) -> Unit,
) {
    Column(Modifier.padding(top = 34.dp)) {
        SectionHeading(lead, accent, modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(tracks, key = { it.id }) { track ->
                ShelfCard(track.title, track.artistLine(), size, { onPlay(track) }) {
                    LoomCoverImage(track.coverUrl, size = size, radius = 22.dp)
                }
            }
        }
    }
}

/** Round button dyed into the hero. */
@Composable
private fun HeroButton(
    icon: ImageVector,
    description: String,
    size: androidx.compose.ui.unit.Dp,
    background: Color,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(size * 0.52f))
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
            .padding(horizontal = 16.dp)
            .graphicsLayer { alpha = breath },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(3) {
            Column(Modifier.width(216.dp)) {
                Box(Modifier.size(216.dp).background(LoomColors.BgSubtle, RoundedCornerShape(26.dp)))
                Box(Modifier.padding(top = 12.dp).size(112.dp, 11.dp).background(LoomColors.BgSubtle, CircleShape))
                Box(Modifier.padding(top = 8.dp).size(76.dp, 11.dp).background(LoomColors.BgSubtle, CircleShape))
            }
        }
    }
}
