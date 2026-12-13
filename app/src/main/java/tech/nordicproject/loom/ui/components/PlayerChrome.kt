package tech.nordicproject.loom.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.state.ToastMessage
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

@Composable
fun FloatingMiniPlayer(
    track: ApiTrack,
    isPlaying: Boolean,
    audioLoading: Boolean,
    positionMs: Long,
    durationMs: Long,
    hasActiveFx: Boolean,
    onOpenNowPlaying: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenStudioTools: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(14.dp, RoundedCornerShape(18.dp), ambientColor = Color(0x28111114), spotColor = Color(0x28111114)),
        shape = RoundedCornerShape(18.dp),
        color = LoomColors.BgWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, LoomColors.BorderDefault),
    ) {
        Column(modifier = Modifier.clickable(onClick = onOpenNowPlaying)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LoomCoverImage(track.coverUrl, size = 44.dp, radius = 11.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = LoomColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artistLine(),
                        fontFamily = LoomUiFont,
                        fontSize = 12.sp,
                        color = LoomColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onOpenStudioTools, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Studio Tools",
                        tint = if (hasActiveFx) LoomColors.BrandPrimary else LoomColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LoomColors.BrandPrimary)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    if (audioLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or Pause",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = LoomColors.TextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = LoomColors.BrandPrimary,
                trackColor = LoomColors.BgSubtle,
            )
        }
    }
}

@Composable
fun LoomBottomNavBar(
    currentPage: AppPage,
    onSelect: (AppPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        Triple(AppPage.Home, "Home", Icons.Rounded.Home to Icons.Outlined.Home),
        Triple(AppPage.Search, "Search", Icons.Rounded.Search to Icons.Outlined.Search),
        Triple(AppPage.Library, "Library", Icons.Rounded.LibraryMusic to Icons.Outlined.LibraryMusic),
        Triple(AppPage.Wrapped, "Wrapped", Icons.Rounded.AutoAwesome to Icons.Outlined.AutoAwesome),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(LoomColors.BgWhite),
    ) {
        HorizontalDivider(color = LoomColors.BorderSubtle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (page, label, icons) ->
                val active = when (page) {
                    AppPage.Home -> currentPage is AppPage.Home
                    AppPage.Search -> currentPage is AppPage.Search || currentPage is AppPage.Artist || currentPage is AppPage.Album || currentPage is AppPage.ExternalPlaylist
                    AppPage.Library -> currentPage is AppPage.Library || currentPage is AppPage.LikedSongs || currentPage is AppPage.Playlist || currentPage is AppPage.Import
                    AppPage.Wrapped -> currentPage is AppPage.Wrapped
                    else -> false
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) LoomColors.BrandTint else Color.Transparent)
                        .clickable { onSelect(page) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = if (active) icons.first else icons.second,
                        contentDescription = label,
                        tint = if (active) LoomColors.BrandPrimary else LoomColors.TextMuted,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        fontFamily = LoomUiFont,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        color = if (active) LoomColors.BrandPrimary else LoomColors.TextMuted,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    queue: List<ApiTrack>,
    currentTrackId: String?,
    onSelectTrack: (ApiTrack) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onClearUpcoming: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LoomColors.BgWhite,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = LoomColors.BrandPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Up Next (${queue.size})",
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = LoomColors.TextPrimary,
                    )
                }
                if (queue.size > 1) {
                    TextButton(onClick = onClearUpcoming) {
                        Text("Clear", color = LoomColors.BrandPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (queue.isEmpty()) {
                Text(
                    text = "Your queue is empty. Play a song to start a radio mix.",
                    color = LoomColors.TextSecondary,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    itemsIndexed(queue, key = { idx, t -> "${t.id}_$idx" }) { idx, tr ->
                        val active = tr.id == currentTrackId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) LoomColors.BrandTint else Color.Transparent)
                                .clickable { onSelectTrack(tr) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LoomCoverImage(tr.coverUrl, size = 42.dp, radius = 10.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr.title,
                                    fontFamily = LoomUiFont,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = if (active) LoomColors.BrandPrimary else LoomColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = tr.artistLine(),
                                    fontFamily = LoomUiFont,
                                    fontSize = 12.sp,
                                    color = LoomColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!active) {
                                IconButton(
                                    onClick = { onRemoveIndex(idx) },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        tint = LoomColors.TextMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EarlySkipYouTubeBanner(
    visible: Boolean,
    onConnect: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { it / 2 },
        ),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .shadow(16.dp, RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = LoomColors.BgWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, LoomColors.BorderDefault),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "The music is skipping itself?",
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = LoomColors.TextPrimary,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Login to your YouTube account for better reliability.",
                            fontFamily = LoomUiFont,
                            fontSize = 12.5.sp,
                            color = LoomColors.TextSecondary,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = LoomColors.TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Later", color = LoomColors.TextSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    DomedPrimarySurface(
                        radius = 11.dp,
                        onClick = onConnect,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Connect YouTube",
                            fontFamily = LoomUiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LoomToastOverlay(
    toast: ToastMessage?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
        modifier = modifier,
    ) {
        if (toast != null) {
            Row(
                modifier = Modifier
                    .shadow(12.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (toast.isError) LoomColors.Danger else LoomColors.TextPrimary)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (toast.isError) Color.White else LoomColors.Success),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = toast.text,
                    fontFamily = LoomUiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = Color.White,
                )
            }
        }
    }
}
