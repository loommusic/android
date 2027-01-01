package tech.nordicproject.loom.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import kotlin.math.abs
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import tech.nordicproject.loom.data.ApiConnectDevice
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.data.AppUpdateInfo
import tech.nordicproject.loom.state.AppPage
import tech.nordicproject.loom.state.ToastMessage
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont

/** Now playing, in the colours of its cover. Swipe sideways to change song, up to open the player. */
@Composable
fun FloatingMiniPlayer(
    track: ApiTrack,
    isPlaying: Boolean,
    audioLoading: Boolean,
    isLiked: Boolean,
    progress: () -> Float,
    remoteDeviceName: String?,
    onOpenNowPlaying: () -> Unit,
    onToggleLike: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onOpenConnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = rememberCoverPalette(track.coverUrl)
    val cloth by animateColorAsState(
        lerp(palette.baseColor, palette.accents.first(), 0.26f).let { if (it.luminance() > 0.12f) lerp(it, Color.Black, 0.4f) else it },
        tween(500),
        label = "mini-cloth",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .shadow(18.dp, RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(cloth)
            .swipes(onLeft = onNext, onRight = onPrev, onUp = onOpenNowPlaying)
            .clickable(onClick = onOpenNowPlaying),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 9.dp, end = 8.dp, top = 9.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LoomCoverImage(track.coverUrl, size = 50.dp, radius = 17.dp)
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
                Text(
                    text = track.title,
                    fontFamily = LoomUiFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (remoteDeviceName != null) {
                    Row(
                        modifier = Modifier.clickable(onClick = onOpenConnect),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Devices, null, tint = LoomColors.BrandPeach, modifier = Modifier.size(13.dp))
                        Text(
                            text = " On $remoteDeviceName",
                            fontFamily = LoomUiFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            color = LoomColors.BrandPeach,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = track.artistLine(),
                        fontFamily = LoomUiFont,
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.74f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onToggleLike, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                    tint = if (isLiked) LoomColors.BrandPrimary else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(23.dp),
                )
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(44.dp)) {
                if (audioLoading) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        LoomThread(
            fraction = progress(),
            moving = isPlaying && !audioLoading,
            amplitude = if (isPlaying && !audioLoading) 2.5.dp else 0.dp,
            color = Color.White,
            restColor = Color.White.copy(alpha = 0.22f),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 7.dp).height(9.dp),
        )
    }
}

/** Calls one of the actions when a finger has clearly moved one way. */
fun Modifier.swipes(
    onLeft: () -> Unit = {},
    onRight: () -> Unit = {},
    onUp: () -> Unit = {},
    onDown: () -> Unit = {},
): Modifier = composed {
    val left by rememberUpdatedState(onLeft)
    val right by rememberUpdatedState(onRight)
    val up by rememberUpdatedState(onUp)
    val down by rememberUpdatedState(onDown)
    pointerInput(Unit) {
        var moved = Offset.Zero
        detectDragGestures(
            onDragStart = { moved = Offset.Zero },
            onDragEnd = {
                val far = 48.dp.toPx()
                when {
                    abs(moved.x) > abs(moved.y) && moved.x < -far -> left()
                    abs(moved.x) > abs(moved.y) && moved.x > far -> right()
                    abs(moved.y) > abs(moved.x) && moved.y < -far -> up()
                    abs(moved.y) > abs(moved.x) && moved.y > far -> down()
                }
            },
            onDrag = { change, by ->
                change.consume()
                moved += by
            },
        )
    }
}

/** Floating pill: the current page is the only one that spells its name. */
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .shadow(18.dp, CircleShape)
            .clip(CircleShape)
            .background(if (LoomColors.IsDark) LoomColors.BgSubtle else LoomColors.BgWhite)
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        items.forEach { (page, label, icons) ->
            val active = when (page) {
                AppPage.Home -> currentPage is AppPage.Home || currentPage is AppPage.Mix
                AppPage.Search -> currentPage is AppPage.Search || currentPage is AppPage.Artist ||
                    currentPage is AppPage.Album || currentPage is AppPage.ExternalPlaylist
                AppPage.Library -> currentPage is AppPage.Library || currentPage is AppPage.LikedSongs ||
                    currentPage is AppPage.CachedSongs || currentPage is AppPage.Playlist || currentPage is AppPage.Import
                AppPage.Wrapped -> currentPage is AppPage.Wrapped
                else -> false
            }
            val cloth by animateColorAsState(if (active) LoomColors.BrandPrimary else LoomColors.BrandPrimary.copy(alpha = 0f), label = "tab")
            Row(
                modifier = Modifier
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(cloth)
                    .selectable(selected = active, role = Role.Tab) { onSelect(page) }
                    .animateContentSize(spring(dampingRatio = 0.8f, stiffness = 500f))
                    .padding(horizontal = if (active) 20.dp else 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (active) icons.first else icons.second,
                    contentDescription = if (active) null else label,
                    tint = if (active) LoomColors.OnAccent else LoomColors.TextSecondary,
                    modifier = Modifier.size(26.dp),
                )
                if (active) {
                    Text(
                        text = label,
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = LoomColors.OnAccent,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp),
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
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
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
                        text = "Up next (${queue.size})",
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        color = LoomColors.TextPrimary,
                    )
                }
                if (queue.size > 1) {
                    TextButton(onClick = onClearUpcoming) {
                        Text("Clear", color = LoomColors.AccentInk, fontWeight = FontWeight.SemiBold)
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
                                    color = if (active) LoomColors.AccentInk else LoomColors.TextPrimary,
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
                .shadow(16.dp, RoundedCornerShape(14.dp)),
            shape = RoundedCornerShape(14.dp),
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
                    LoomPrimaryButton(
                        radius = 10.dp,
                        onClick = onConnect,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Connect YouTube",
                            fontFamily = LoomUiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = LoomColors.OnAccent,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectDeviceSheet(
    devices: List<ApiConnectDevice>,
    myDeviceId: String,
    remoteTargetDeviceId: String?,
    connectOnline: Boolean,
    onSelectDevice: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val thisIsActive = remoteTargetDeviceId == null
    val otherDevices = devices.filter { it.deviceId != myDeviceId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LoomColors.BgWhite,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Devices,
                        contentDescription = null,
                        tint = LoomColors.BrandPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "Connect to a device",
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        color = LoomColors.TextPrimary,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (connectOnline) LoomColors.Success else LoomColors.TextMuted),
                )
            }

            // Current Device (This Phone)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (thisIsActive) LoomColors.BrandTint else LoomColors.BgAlabaster)
                    .border(
                        width = 1.dp,
                        color = if (thisIsActive) LoomColors.BrandPrimary else LoomColors.BorderSubtle,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .clickable { onSelectDevice(myDeviceId) }
                    .padding(13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (thisIsActive) LoomColors.BrandPrimary else LoomColors.BgSubtle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Smartphone,
                        contentDescription = null,
                        tint = if (thisIsActive) LoomColors.OnAccent else LoomColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "This phone",
                        fontFamily = LoomUiFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        color = if (thisIsActive) LoomColors.AccentInk else LoomColors.TextPrimary,
                    )
                    Text(
                        text = if (thisIsActive) "Active playback device" else "Tap to switch playback here",
                        fontFamily = LoomUiFont,
                        fontSize = 12.sp,
                        color = LoomColors.TextMuted,
                    )
                }
                if (thisIsActive) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Active",
                        tint = LoomColors.BrandPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Text(
                text = "Select another device",
                fontFamily = LoomUiFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = LoomColors.TextMuted,
                modifier = Modifier.padding(top = 4.dp),
            )

            if (otherDevices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LoomColors.BgAlabaster)
                        .padding(14.dp),
                ) {
                    Text(
                        text = "Open Loom on your PC or another device with the same account to stream and control playback from here.",
                        fontFamily = LoomUiFont,
                        fontSize = 12.5.sp,
                        color = LoomColors.TextMuted,
                    )
                }
            } else {
                otherDevices.forEach { dev ->
                    val selected = remoteTargetDeviceId == dev.deviceId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) LoomColors.BrandTint else LoomColors.BgAlabaster)
                            .border(
                                width = 1.dp,
                                color = if (selected) LoomColors.BrandPrimary else LoomColors.BorderSubtle,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { onSelectDevice(dev.deviceId) }
                            .padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) LoomColors.BrandPrimary else LoomColors.BgSubtle),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (dev.deviceType == "desktop") Icons.Rounded.Computer else Icons.Rounded.Smartphone,
                                contentDescription = null,
                                tint = if (selected) LoomColors.OnAccent else LoomColors.TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dev.deviceName,
                                fontFamily = LoomUiFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (selected) LoomColors.AccentInk else LoomColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (selected) "Listening here" else dev.deviceType,
                                fontFamily = LoomUiFont,
                                fontSize = 12.sp,
                                color = LoomColors.TextMuted,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Active",
                                tint = LoomColors.BrandPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppUpdateBanner(
    info: AppUpdateInfo?,
    downloading: Boolean,
    progress: Float,
    apkReady: Boolean,
    needsPermission: Boolean,
    dismissed: Boolean,
    onInstallOrAllow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = info != null && !dismissed
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier,
    ) {
        if (info != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .shadow(14.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(LoomColors.BgWhite)
                    .border(1.dp, LoomColors.BrandPrimary, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (downloading) {
                                "Downloading Loom v${info.version}..."
                            } else {
                                "Loom v${info.version} ready"
                            },
                            fontFamily = LoomDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = LoomColors.TextPrimary,
                        )
                        Text(
                            text = when {
                                downloading -> "${(progress * 100).toInt()}% downloaded"
                                needsPermission -> "Allow unknown app installs to finish updating."
                                else -> info.releaseNotes.ifBlank { "Tap Install to update Loom." }
                            },
                            fontFamily = LoomUiFont,
                            fontSize = 12.sp,
                            color = LoomColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, "Dismiss", tint = LoomColors.TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
                if (downloading) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = LoomColors.BrandPrimary,
                        trackColor = LoomColors.BgSubtle,
                    )
                } else if (apkReady) {
                    LoomPrimaryButton(
                        radius = 10.dp,
                        onClick = onInstallOrAllow,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (needsPermission) "Allow Permission & Install" else "Install Update",
                            fontFamily = LoomUiFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = LoomColors.OnAccent,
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
                    .background(if (toast.isError) LoomColors.Danger else Color(0xFF1A1A24))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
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
