package tech.nordicproject.loom.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.data.ApiPlaylist
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoomTrackRow(
    track: ApiTrack,
    isCurrent: Boolean,
    isLiked: Boolean,
    onPlay: () -> Unit,
    onArtistClick: (String) -> Unit,
    onMoreClick: () -> Unit,
    index: Int? = null,
    /** On a grey block the playing row turns white instead of tinted. */
    raised: Boolean = false,
    /** Reason this track is suggested, on its own line. */
    why: String? = null,
    /** Tempo and key, in place of the length. */
    tempo: String? = null,
    modifier: Modifier = Modifier,
    /** At the very end, to move the song. */
    handle: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                when {
                    !isCurrent -> Color.Transparent
                    !raised -> LoomColors.BrandTint
                    LoomColors.IsDark -> LoomColors.BgSubtle
                    else -> LoomColors.BgWhite
                }
            )
            .combinedClickable(
                onClick = onPlay,
                onLongClick = onMoreClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (index != null) {
            Text(
                text = "${index + 1}",
                fontFamily = LoomUiFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = if (isCurrent) LoomColors.AccentInk else LoomColors.TextMuted,
                modifier = Modifier.width(26.dp),
            )
        }
        LoomCoverImage(
            url = track.coverUrl,
            size = 52.dp,
            radius = 14.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                fontFamily = LoomUiFont,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 15.sp,
                color = if (isCurrent) LoomColors.AccentInk else LoomColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val primaryArtist = track.artists.firstOrNull().orEmpty()
                Text(
                    text = track.artistLine(),
                    fontFamily = LoomUiFont,
                    fontSize = 12.5.sp,
                    color = LoomColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clickable(enabled = primaryArtist.isNotBlank()) {
                            onArtistClick(primaryArtist)
                        },
                )
                if (why == null && (tempo != null || track.durationMs > 0)) {
                    Text(
                        text = "  ${tempo ?: track.formattedDuration()}",
                        maxLines = 1,
                        fontFamily = LoomUiFont,
                        fontSize = 12.sp,
                        color = LoomColors.TextMuted,
                    )
                }
            }
            if (why != null) {
                Text(
                    text = why,
                    fontFamily = LoomUiFont,
                    fontSize = 12.sp,
                    color = LoomColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isLiked) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = "Liked",
                tint = LoomColors.BrandPrimary,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(16.dp),
            )
        }
        IconButton(onClick = onMoreClick, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More actions",
                tint = LoomColors.TextMuted,
                modifier = Modifier.size(19.dp),
            )
        }
        handle?.invoke()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackActionSheet(
    track: ApiTrack,
    isLiked: Boolean,
    removablePlaylistItemId: String? = null,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onStartRadio: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onGoToArtist: () -> Unit,
    onReportWrongAudio: () -> Unit = {},
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onRemoveFromCache: (() -> Unit)? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LoomColors.BgWhite,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 16.dp),
            ) {
                LoomCoverImage(track.coverUrl, size = 54.dp, radius = 10.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.5.sp,
                        color = LoomColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artistLine(),
                        fontFamily = LoomUiFont,
                        fontSize = 13.sp,
                        color = LoomColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(color = LoomColors.BorderSubtle)
            Spacer(Modifier.height(8.dp))

            SheetActionItem(Icons.Rounded.SkipNext, "Play Next") {
                onPlayNext(); onDismiss()
            }
            SheetActionItem(Icons.AutoMirrored.Rounded.QueueMusic, "Add to Queue") {
                onAddToQueue(); onDismiss()
            }
            SheetActionItem(Icons.Rounded.Radio, "Start Track Radio") {
                onStartRadio(); onDismiss()
            }
            SheetActionItem(
                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                tint = if (isLiked) LoomColors.BrandPrimary else LoomColors.TextPrimary,
            ) {
                onToggleLike(); onDismiss()
            }
            SheetActionItem(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to Playlist") {
                onAddToPlaylist()
            }
            if (track.artists.isNotEmpty()) {
                SheetActionItem(Icons.Rounded.Person, "Go to Artist (${track.artists.first()})") {
                    onGoToArtist(); onDismiss()
                }
            }
            if (onRemoveFromCache != null) {
                SheetActionItem(Icons.Rounded.Delete, "Remove from this phone") {
                    onRemoveFromCache(); onDismiss()
                }
            }
            SheetActionItem(
                icon = Icons.Rounded.Flag,
                label = "Report Wrong Audio",
                tint = LoomColors.Danger,
            ) {
                onReportWrongAudio(); onDismiss()
            }
            if (removablePlaylistItemId != null && onRemoveFromPlaylist != null) {
                SheetActionItem(
                    Icons.Rounded.Delete,
                    "Remove from this Playlist",
                    tint = LoomColors.Danger,
                ) {
                    onRemoveFromPlaylist(); onDismiss()
                }
            }
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    tint: Color = LoomColors.TextPrimary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            fontFamily = LoomUiFont,
            fontWeight = FontWeight.Medium,
            fontSize = 14.5.sp,
            color = tint,
        )
    }
}

@Composable
fun AddToPlaylistDialog(
    track: ApiTrack,
    playlists: List<ApiPlaylist>,
    playlistCovers: Map<String, List<String>>,
    onSelect: (ApiPlaylist) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LoomColors.BgWhite,
        shape = RoundedCornerShape(14.dp),
        title = {
            Text(
                text = "Add to Playlist",
                fontFamily = LoomDisplayFont,
                fontWeight = FontWeight.Bold,
                color = LoomColors.TextPrimary,
            )
        },
        text = {
            if (playlists.isEmpty()) {
                Text(
                    text = "You don't have any playlists yet. Create one first!",
                    color = LoomColors.TextSecondary,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(playlists, key = { it.id }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LoomColors.BgAlabaster)
                                .clickable { onSelect(pl) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LoomPlaylistArt(
                                playlist = pl,
                                tileUrls = playlistCovers[pl.id].orEmpty(),
                                size = 42.dp,
                                radius = 10.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = pl.name,
                                fontFamily = LoomUiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = LoomColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCreateNew) {
                Text("New playlist", color = LoomColors.AccentInk, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LoomColors.TextSecondary)
            }
        },
    )
}
