package tech.nordicproject.loom.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.min
import coil.compose.AsyncImage
import tech.nordicproject.loom.R
import tech.nordicproject.loom.data.largeCoverUrl
import tech.nordicproject.loom.ui.components.WovenArt
import tech.nordicproject.loom.ui.components.swipes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.data.ApiLyricLine
import tech.nordicproject.loom.data.formatMs
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.ExtractedPalette
import tech.nordicproject.loom.ui.components.LoomThread
import tech.nordicproject.loom.ui.components.rememberCoverPalette
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont
import tech.nordicproject.loom.ui.theme.LoomUiFont
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NowPlayingLyricsScreen(
    state: LoomUiState,
    onClose: () -> Unit,
    onToggleShowLyrics: (Boolean) -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onArtistClick: (String) -> Unit,
    onOpenConnect: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenStudioTools: () -> Unit,
    onMore: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    val track = state.currentTrack ?: return
    val palette = rememberCoverPalette(track.coverUrl)
    val isLiked = track.id in state.likedIds

    var animTime by remember { mutableFloatStateOf(0f) }
    // Still while paused: no frames spent on a picture nobody hears.
    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    animTime += ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                }
                last = now
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FluidAuroraBackdrop(palette = palette, timeSec = animTime, modifier = Modifier.fillMaxSize())

        // The cover fills the top of the screen and dissolves into its own colours.
        AnimatedVisibility(visible = !state.nowPlayingShowLyrics, enter = fadeIn(), exit = fadeOut()) {
            CoverStage(
                url = track.coverUrl,
                modifier = Modifier.swipes(onLeft = onNext, onRight = onPrev, onDown = onClose),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                GlassButton(Icons.Rounded.KeyboardArrowDown, "Close player", onClick = onClose)
                GlassButton(Icons.Rounded.MoreHoriz, "More actions", onClick = onMore)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.nowPlayingShowLyrics) {
                    ClassicLyricsPane(
                        state = state,
                        onSeek = onSeek,
                        modifier = Modifier.fillMaxSize().padding(top = 10.dp),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = track.title,
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (track.title.length > 18) 28.sp else 38.sp,
                        lineHeight = if (track.title.length > 18) 31.sp else 40.sp,
                        letterSpacing = (-0.8).sp,
                        color = Color.White,
                        maxLines = if (state.nowPlayingShowLyrics) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        track.artists.ifEmpty { listOf("Unknown artist") }.forEachIndexed { idx, name ->
                            Text(
                                text = if (idx > 0) ", $name" else name,
                                fontFamily = LoomUiFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 17.sp,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                modifier = Modifier.clickable(enabled = track.artists.isNotEmpty()) { onArtistClick(name) },
                            )
                        }
                    }
                }
                IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = onToggleLike, modifier = Modifier.size(50.dp)) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                        tint = if (isLiked) LoomColors.BrandPrimary else Color.White,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Seek bar: the thread
            val dur = state.durationMs.coerceAtLeast(1L)
            var dragging by remember { mutableStateOf(false) }
            var dragFraction by remember { mutableFloatStateOf(0f) }
            val currentFraction = if (dragging) dragFraction else (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .pointerInput(dur) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onSeek((frac * dur).toLong())
                        }
                    }
                    .pointerInput(dur) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                dragging = true
                                dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            },
                            onHorizontalDrag = { change, _ ->
                                dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                dragging = false
                                onSeek((dragFraction * dur).toLong())
                            },
                            onDragCancel = { dragging = false },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                LoomThread(
                    fraction = currentFraction,
                    moving = state.isPlaying && !dragging,
                    amplitude = if (state.isPlaying && !dragging) 5.dp else 0.dp,
                    color = Color.White,
                    restColor = Color.White.copy(alpha = 0.28f),
                    knobRadius = if (dragging) 9.dp else 7.dp,
                    modifier = Modifier.fillMaxWidth().height(24.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatMs(if (dragging) (dragFraction * dur).toLong() else state.positionMs),
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.72f),
                )
                Text(
                    text = formatMs(state.durationMs),
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToggleButton(Icons.Rounded.Shuffle, "Shuffle", state.shuffle, onToggleShuffle)
                IconButton(onClick = onPrev, modifier = Modifier.size(60.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(46.dp))
                }
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.audioLoading) {
                        CircularProgressIndicator(
                            color = Color(0xFF111114),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(34.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color(0xFF111114),
                            modifier = Modifier.size(50.dp),
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(60.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(46.dp))
                }
                ToggleButton(Icons.Rounded.Repeat, "Repeat", state.repeat, onToggleRepeat)
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.White.copy(alpha = 0.13f))
                    .padding(5.dp),
            ) {
                PlayerTab(Icons.Rounded.Lyrics, "Lyrics", state.nowPlayingShowLyrics) { onToggleShowLyrics(!state.nowPlayingShowLyrics) }
                PlayerTab(Icons.Rounded.Tune, "Tools", state.fx.hasAnyActiveFx || state.hasActiveSleepTimer, onOpenStudioTools)
                PlayerTab(
                    Icons.Rounded.Devices,
                    state.remoteTargetDeviceName?.substringBefore(" •") ?: "Devices",
                    state.remoteTargetDeviceName != null,
                    onOpenConnect,
                )
                PlayerTab(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", false, onOpenQueue)
            }
        }
    }
}

/** The cover from edge to edge, fading out at the bottom. */
@Composable
private fun CoverStage(url: String?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Reaches the title on tall screens, leaves room for the controls on short ones.
        val reach = min(maxWidth * 1.28f, LocalConfiguration.current.screenHeightDp.dp * 0.57f)
        Box(
            Modifier
                .fillMaxWidth()
                .height(reach)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(0.58f to Color.Black, 0.82f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            WovenArt(R.drawable.woven_weave, Modifier.fillMaxSize())
            Crossfade(url, animationSpec = tween(450), label = "cover") { cover ->
                // The small version is already on screen elsewhere: it shows while the large one loads.
                AsyncImage(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                AsyncImage(largeCoverUrl(cover), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            // Keeps the two top buttons and the clock readable on light covers.
            Box(Modifier.fillMaxWidth().height(130.dp).background(Brush.verticalGradient(listOf(Color(0x73000000), Color.Transparent))))
        }
    }
}

@Composable
private fun GlassButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.30f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

/** On or off without relying on colour alone: a dot sits under the active one. */
@Composable
private fun ToggleButton(icon: ImageVector, description: String, on: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(50.dp).clip(CircleShape).toggleable(value = on, role = Role.Switch) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = if (on) LoomColors.BrandPrimary else Color.White.copy(alpha = 0.78f), modifier = Modifier.size(26.dp))
        if (on) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).size(5.dp).background(LoomColors.BrandPrimary, CircleShape))
    }
}

@Composable
private fun RowScope.PlayerTab(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val ink = if (active) Color(0xFF111114) else Color.White
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(21.dp))
            .background(if (active) Color.White else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(23.dp))
        Text(
            text = label,
            fontFamily = LoomUiFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun ClassicLyricsPane(
    state: LoomUiState,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lyrics = state.currentLyrics
    if (state.lyricsLoading) {
        Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White)
        }
        return
    }
    if (lyrics == null || (lyrics.syncedLines.isEmpty() && lyrics.plainText.isNullOrBlank())) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = state.lyricsError ?: "No lyrics available for this track.",
                fontFamily = LoomUiFont,
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.65f),
            )
        }
        return
    }

    if (lyrics.syncedLines.isEmpty()) {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Text(
                    text = lyrics.plainText.orEmpty(),
                    fontFamily = LoomDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    lineHeight = 32.sp,
                    textAlign = TextAlign.Center,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
        }
        return
    }

    val effectiveMs = (state.positionMs - lyrics.offsetMs).coerceAtLeast(0L)
    val activeIdx = lyrics.syncedLines.indexOfLast { effectiveMs + 80L >= it.startMs }.coerceAtLeast(0)
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx) {
        val target = (activeIdx - 2).coerceAtLeast(0)
        listState.animateScrollToItem(target)
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(top = 48.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        itemsIndexed(lyrics.syncedLines) { idx, line ->
            val isActive = idx == activeIdx
            val isPast = idx < activeIdx
            val scale by animateFloatAsState(
                targetValue = if (isActive) 1.03f else 0.96f,
                animationSpec = spring(stiffness = 260f, dampingRatio = 0.78f),
                label = "lyric-scale",
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSeek(line.startMs) }
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (line.isInstrumental) {
                    Text(
                        text = "•  •  •",
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        textAlign = TextAlign.Center,
                        color = if (isActive) Color.White else Color.White.copy(alpha = 0.30f),
                    )
                } else {
                    Text(
                        text = buildLineAnnotatedString(line, effectiveMs, isActive, isPast),
                        fontFamily = LoomDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        lineHeight = 34.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private fun buildLineAnnotatedString(
    line: ApiLyricLine,
    effectiveMs: Long,
    isActive: Boolean,
    isPast: Boolean,
) = buildAnnotatedString {
    if (!isActive || line.words.isEmpty()) {
        val alpha = when {
            isActive -> 1.0f
            isPast -> 0.42f
            else -> 0.36f
        }
        withStyle(SpanStyle(color = Color.White.copy(alpha = alpha))) {
            append(line.text)
        }
        return@buildAnnotatedString
    }

    // Smooth word / syllable progressive illumination
    line.words.forEachIndexed { wi, word ->
        if (wi > 0) append(" ")
        if (word.syllables.isNotEmpty()) {
            word.syllables.forEach { syl ->
                val dur = (syl.endMs - syl.startMs).coerceAtLeast(60L).toFloat()
                val p = ((effectiveMs - syl.startMs).toFloat() / dur).coerceIn(0f, 1f)
                val alpha = 0.38f + 0.62f * p
                withStyle(SpanStyle(color = Color.White.copy(alpha = alpha))) {
                    append(syl.text)
                }
            }
        } else {
            val dur = (word.endMs - word.startMs).coerceAtLeast(100L).toFloat()
            val p = ((effectiveMs - word.startMs).toFloat() / dur).coerceIn(0f, 1f)
            val alpha = 0.38f + 0.62f * p
            withStyle(SpanStyle(color = Color.White.copy(alpha = alpha))) {
                append(word.text)
            }
        }
    }
}

@Composable
fun FluidAuroraBackdrop(
    palette: ExtractedPalette,
    timeSec: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.background(palette.baseColor)) {
        val w = size.width
        val h = size.height
        val accents = palette.accents
        val c0 = accents.getOrElse(0) { LoomColors.BrandPrimary }
        val c1 = accents.getOrElse(1) { Color(0xFF7B61FF) }
        val c2 = accents.getOrElse(2) { Color(0xFF3A86FF) }
        val c3 = accents.getOrElse(3) { Color(0xFFE07A5F) }

        val orbs = listOf(
            Triple(Offset(w * (0.25f + 0.22f * sin(timeSec * 0.38f)), h * (0.22f + 0.16f * cos(timeSec * 0.31f))), maxOf(w, h) * 0.72f, c0.copy(alpha = 0.58f)),
            Triple(Offset(w * (0.78f + 0.20f * cos(timeSec * 0.34f + 1.4f)), h * (0.34f + 0.20f * sin(timeSec * 0.28f + 0.8f))), maxOf(w, h) * 0.68f, c1.copy(alpha = 0.52f)),
            Triple(Offset(w * (0.32f + 0.24f * cos(timeSec * 0.29f + 2.6f)), h * (0.76f + 0.16f * sin(timeSec * 0.36f + 1.9f))), maxOf(w, h) * 0.74f, c2.copy(alpha = 0.50f)),
            Triple(Offset(w * (0.76f + 0.18f * sin(timeSec * 0.42f + 3.8f)), h * (0.78f + 0.15f * cos(timeSec * 0.33f + 2.1f))), maxOf(w, h) * 0.66f, c3.copy(alpha = 0.48f)),
        )

        orbs.forEach { (center, radius, color) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color, color.copy(alpha = color.alpha * 0.35f), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        // Subtle legibility veil
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0x22050408), Color(0x44050408))
            )
        )
    }
}
