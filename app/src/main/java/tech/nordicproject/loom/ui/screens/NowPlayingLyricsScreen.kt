package tech.nordicproject.loom.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Devices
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import tech.nordicproject.loom.ui.components.LoomCoverImage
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
) {
    val track = state.currentTrack ?: return
    val palette = rememberCoverPalette(track.coverUrl)
    val isLiked = track.id in state.likedIds

    var animTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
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
        // Layer 1: Living 120fps Fluid Album-Art Aurora Mesh
        FluidAuroraBackdrop(palette = palette, timeSec = animTime, modifier = Modifier.fillMaxSize())

        // Layer 2: Foreground Player & Classic Lyrics Stage (NO Visual Lyrics switcher here!)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
        ) {
            // Top bar: Back pill + cleanly separated Lyrics & Studio Tools buttons (ZERO overlap!)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Back", fontFamily = LoomUiFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Color.White)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (state.nowPlayingShowLyrics) LoomColors.BrandPrimary
                                else Color.White.copy(alpha = 0.14f)
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                            .clickable { onToggleShowLyrics(!state.nowPlayingShowLyrics) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Lyrics, "Lyrics", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (state.fx.hasAnyActiveFx) LoomColors.BrandPrimary
                                else Color.White.copy(alpha = 0.14f)
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenStudioTools),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Tune, "Studio Tools", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Main Stage: Artwork OR Classic Synced Lyrics
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = state.nowPlayingShowLyrics,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "now-playing-stage",
                ) { showLyrics ->
                    if (!showLyrics) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LoomCoverImage(
                                url = track.coverUrl,
                                size = 300.dp,
                                radius = 24.dp,
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .aspectRatio(1f)
                                    .shadow(28.dp, RoundedCornerShape(24.dp)),
                            )
                            Spacer(Modifier.height(26.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        fontFamily = LoomDisplayFont,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 23.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    val artistList = track.artists.ifEmpty { listOf("Unknown artist") }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        artistList.forEachIndexed { idx, artName ->
                                            if (idx > 0) {
                                                Text(
                                                    text = ", ",
                                                    fontFamily = LoomUiFont,
                                                    fontSize = 15.sp,
                                                    color = Color.White.copy(alpha = 0.72f),
                                                )
                                            }
                                            Text(
                                                text = artName,
                                                fontFamily = LoomUiFont,
                                                fontSize = 15.sp,
                                                color = Color.White.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.clickable(enabled = artName != "Unknown artist") {
                                                    onArtistClick(artName)
                                                },
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = onToggleLike) {
                                    Icon(
                                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Like",
                                        tint = if (isLiked) LoomColors.BrandPrimary else Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        ClassicLyricsPane(
                            state = state,
                            onSeek = onSeek,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Sleek Custom Loom Studio Seekbar (smooth pill track + circular thumb, zero M3 vertical bar!)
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
                Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
                    val trackH = if (dragging) 7.dp.toPx() else 5.dp.toPx()
                    val cy = size.height * 0.5f
                    val radius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                    // Inactive track
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.22f),
                        topLeft = Offset(0f, cy - trackH * 0.5f),
                        size = Size(size.width, trackH),
                        cornerRadius = radius,
                    )
                    // Active progress track
                    val fillW = (size.width * currentFraction).coerceIn(0f, size.width)
                    if (fillW > 0f) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(0f, cy - trackH * 0.5f),
                            size = Size(fillW, trackH),
                            cornerRadius = radius,
                        )
                    }
                    // Clean circular glowing thumb
                    val thumbR = if (dragging) 8.dp.toPx() else 6.dp.toPx()
                    val thumbX = fillW.coerceIn(thumbR, (size.width - thumbR).coerceAtLeast(thumbR))
                    drawCircle(
                        color = Color.White.copy(alpha = 0.26f),
                        radius = thumbR * 1.55f,
                        center = Offset(thumbX, cy),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = thumbR,
                        center = Offset(thumbX, cy),
                    )
                }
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

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        "Shuffle",
                        tint = if (state.shuffle) LoomColors.BrandPrimary else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(onClick = onPrev) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.audioLoading) {
                        CircularProgressIndicator(
                            color = Color(0xFF111114),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color(0xFF111114),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = onToggleRepeat) {
                    Icon(
                        Icons.Rounded.Repeat,
                        "Repeat",
                        tint = if (state.repeat) LoomColors.BrandPrimary else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Bottom utility row: Studio Tools • Connect Devices • Queue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onOpenStudioTools)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Tune, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Tools", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
                val remoteName = state.remoteTargetDeviceName
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (remoteName != null) LoomColors.BrandPrimary
                            else Color.White.copy(alpha = 0.12f)
                        )
                        .clickable(onClick = onOpenConnect)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Devices, "Connect", tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = remoteName?.substringBefore(" •") ?: "Devices",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onOpenQueue)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Queue (${state.queue.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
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
