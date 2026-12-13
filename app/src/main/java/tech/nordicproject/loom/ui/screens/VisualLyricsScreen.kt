package tech.nordicproject.loom.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R
import tech.nordicproject.loom.data.ApiLyrics
import tech.nordicproject.loom.data.VisualLyricsMode
import tech.nordicproject.loom.data.VisualWord
import tech.nordicproject.loom.state.LoomUiState
import tech.nordicproject.loom.ui.components.ExtractedPalette
import tech.nordicproject.loom.ui.components.LoomCoverImage
import tech.nordicproject.loom.ui.components.rememberCoverPalette
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomUiFont
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TUNNEL_Z_STEP = 3.2f
private const val TUNNEL_FOCAL = 2.5f

private fun flattenVisualWords(lyrics: ApiLyrics): List<VisualWord> {
    val out = mutableListOf<VisualWord>()
    lyrics.syncedLines.forEachIndexed { lineIdx, line ->
        if (line.isInstrumental || line.words.isEmpty()) return@forEachIndexed
        val lineEnd = (line.endMs ?: (line.startMs + 3000L)).toDouble()
        line.words.forEachIndexed { wi, w ->
            val trimmed = w.text.trim()
            if (trimmed.isEmpty()) return@forEachIndexed
            val start = w.startMs.toDouble()
            val nextStart = line.words.getOrNull(wi + 1)?.startMs?.toDouble() ?: lineEnd
            val end = if (w.endMs > w.startMs) w.endMs.toDouble() else maxOf(nextStart, start + 220.0)
            val syls = if (w.syllables.isNotEmpty()) {
                w.syllables.map { Triple(it.text, it.startMs.toDouble(), maxOf(it.endMs, it.startMs + 50L).toDouble()) }
            } else {
                listOf(Triple(trimmed, start, end))
            }
            out.add(VisualWord(trimmed, start, end, lineIdx, syls))
        }
    }
    return out
}

private fun wordWorldPos(idx: Int): Triple<Float, Float, Float> {
    val fi = idx.toFloat()
    val wx = sin(fi * 0.85f) * 1.65f + cos(fi * 1.93f) * 0.55f
    val wy = cos(fi * 0.62f) * 0.95f - sin(fi * 1.47f) * 0.40f
    val wz = fi * TUNNEL_Z_STEP
    return Triple(wx, wy, wz)
}

private fun smoothstep(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

@Composable
fun VisualLyricsScreen(
    state: LoomUiState,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onSelectMode: (VisualLyricsMode) -> Unit,
) {
    val track = state.currentTrack ?: return
    val lyrics = state.currentLyrics ?: return
    val mode = state.visualMode
    val light = mode.isLightCanvas
    val palette = rememberCoverPalette(track.coverUrl)
    val words = remember(lyrics) { flattenVisualWords(lyrics) }

    var animTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) animTime += ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
            }
        }
    }

    val effectiveMs = (state.positionMs - lyrics.offsetMs).coerceAtLeast(0L).toDouble()

    Box(modifier = Modifier.fillMaxSize()) {
        // Layer 1: Full-Viewport Kinetic Visual Lyrics Canvas (Tunnel OR Book)
        when (mode) {
            VisualLyricsMode.Tunnel -> TunnelVisualCanvas(
                words = words,
                effectiveMs = effectiveMs,
                timeSec = animTime,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )
            VisualLyricsMode.Book -> BookVisualCanvas(
                words = words,
                effectiveMs = effectiveMs,
                timeSec = animTime,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Layer 2: Minimal Top Back Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (light) Color(0x16111218) else Color(0x22FFFFFF))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    "Back",
                    tint = if (light) LoomColors.TextPrimary else Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Back",
                    fontFamily = LoomUiFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                    color = if (light) LoomColors.TextPrimary else Color.White,
                )
            }
        }

        // Layer 3: Floating Bottom HUD (Mini Track + Play/Pause + Tunnel / Book Switcher ONLY!)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp, start = 16.dp, end = 16.dp),
        ) {
            val hudBg = if (light) Color(0xE0FFFFFF) else Color(0xCC14151C)
            val hudBorder = if (light) Color(0x1A111218) else Color(0x22FFFFFF)
            val hudText = if (light) LoomColors.TextPrimary else Color.White
            val hudMuted = if (light) LoomColors.TextSecondary else Color(0xAAFFFFFF)

            Row(
                modifier = Modifier
                    .shadow(16.dp, CircleShape)
                    .clip(CircleShape)
                    .background(hudBg)
                    .border(1.dp, hudBorder, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LoomCoverImage(track.coverUrl, size = 28.dp, radius = 8.dp)
                Text(
                    text = track.title,
                    fontFamily = LoomUiFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = hudText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 110.dp),
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(LoomColors.BrandPrimary)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Box(modifier = Modifier.width(1.dp).height(18.dp).background(hudBorder))
                VisualLyricsMode.entries.forEach { m ->
                    val active = mode == m
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) LoomColors.BrandPrimary else Color.Transparent)
                            .clickable { onSelectMode(m) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = m.label,
                            fontFamily = LoomUiFont,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = if (active) Color.White else hudMuted,
                        )
                    }
                }
            }
        }
    }
}

// ─── Mode 1: 3D TUNNEL (True Fixed-World 3D Camera Fly-Through + 360° Perimeter Ambilight) ──

@Composable
private fun TunnelVisualCanvas(
    words: List<VisualWord>,
    effectiveMs: Double,
    timeSec: Float,
    palette: ExtractedPalette,
    modifier: Modifier = Modifier,
) {
    if (words.isEmpty()) {
        Box(modifier.background(Color(0xFF020204)), contentAlignment = Alignment.Center) {
            Text("•  •  •", fontFamily = FontFamily.Serif, fontSize = 28.sp, color = Color.White.copy(alpha = 0.35f))
        }
        return
    }

    val curIdx = words.indexOfLast { effectiveMs + 40.0 >= it.startMs }.takeIf { it >= 0 }
    val cur = curIdx ?: 0

    val (camX, camY, camZ) = if (curIdx == null) {
        val firstStart = words[0].startMs.coerceAtLeast(1.0)
        val approach = (effectiveMs / firstStart).coerceIn(0.0, 1.0).toFloat()
        val (wx0, wy0, wz0) = wordWorldPos(0)
        Triple(wx0, wy0, wz0 - TUNNEL_FOCAL - (1f - smoothstep(approach)) * 6f)
    } else {
        val wCur = words[cur]
        val (wxC, wyC, wzC) = wordWorldPos(cur)
        val ageMs = (effectiveMs - wCur.startMs).coerceAtLeast(0.0).toFloat()
        val transDur = if (cur > 0) {
            (wCur.startMs - words[cur - 1].startMs).coerceIn(140.0, 320.0).toFloat().coerceAtMost(260f)
        } else 240f
        val arrive = (ageMs / transDur).coerceIn(0f, 1f)
        val ease = 1f - (1f - arrive).pow(3)
        val (wxP, wyP, wzP) = if (cur > 0) wordWorldPos(cur - 1) else Triple(wxC, wyC, wzC - TUNNEL_Z_STEP)
        val durMs = (wCur.endMs - wCur.startMs).coerceAtLeast(180.0).toFloat()
        val microDriftZ = (ageMs / durMs).coerceIn(0f, 1f) * 0.28f
        Triple(
            wxP + (wxC - wxP) * ease,
            wyP + (wyC - wyP) * ease,
            (wzP + (wzC - wzP) * ease) - TUNNEL_FOCAL + microDriftZ,
        )
    }

    val hitPulse = curIdx?.let { ci ->
        val ageS = ((effectiveMs - words[ci].startMs).coerceAtLeast(0.0) / 1000.0).toFloat()
        exp(-ageS * 8f)
    } ?: 0f

    BoxWithConstraints(modifier = modifier.background(Color(0xFF020204))) {
        val density = LocalDensity.current
        val vwPx = with(density) { maxWidth.toPx() }
        val vhPx = with(density) { maxHeight.toPx() }
        val scale = (minOf(vwPx / 540f, vhPx / 900f)).coerceIn(0.75f, 1.45f)

        // 360-degree GPU-native Perimeter Ambilight Glow + 3D Dust Motes (ZERO atlas artifacts!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val c0 = palette.accents.getOrElse(0) { LoomColors.BrandPrimary }
            val c1 = palette.accents.getOrElse(1) { c0 }
            val c2 = palette.accents.getOrElse(2) { c0 }
            val c3 = palette.accents.getOrElse(3) { c1 }
            val t = timeSec * 0.95f

            val wTop = 0.18f + 0.10f * (sin(t * 0.72f) * 0.5f + 0.5f) + hitPulse * 0.06f
            val wRight = 0.24f + 0.12f * (sin(t * 0.72f + 1.57f) * 0.5f + 0.5f) + hitPulse * 0.08f
            val wBot = 0.24f + 0.12f * (sin(t * 0.72f + 3.14f) * 0.5f + 0.5f) + hitPulse * 0.08f
            val wLeft = 0.22f + 0.11f * (sin(t * 0.72f + 4.71f) * 0.5f + 0.5f) + hitPulse * 0.07f

            val bandV = (h * 0.11f).coerceIn(58f, 150f)
            val bandH = (w * 0.11f).coerceIn(54f, 145f)

            // Continuous 4-edge linear glows
            drawRect(Brush.verticalGradient(listOf(c0.copy(alpha = wTop), Color.Transparent), 0f, bandV), Offset.Zero, Size(w, bandV))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, c2.copy(alpha = wBot)), h - bandV, h), Offset(0f, h - bandV), Size(w, bandV))
            drawRect(Brush.horizontalGradient(listOf(c3.copy(alpha = wLeft), Color.Transparent), 0f, bandH), Offset.Zero, Size(bandH, h))
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, c1.copy(alpha = wRight)), w - bandH, w), Offset(w - bandH, 0f), Size(bandH, h))

            // 8 gliding analytical radial border waves hugging ONLY the outer rim
            val rV = (h * 0.18f).coerceIn(90f, 190f)
            val rH = (w * 0.20f).coerceIn(85f, 185f)
            val waves = listOf(
                Triple(Offset(w * (0.28f + 0.20f * sin(t * 0.52f)), 0f), rV, c0.copy(alpha = 0.42f)),
                Triple(Offset(w * (0.72f + 0.19f * cos(t * 0.46f + 2.1f)), 0f), rV, c1.copy(alpha = 0.38f)),
                Triple(Offset(w * (0.30f + 0.20f * cos(t * 0.48f + 1.4f)), h), rV, c2.copy(alpha = 0.46f)),
                Triple(Offset(w * (0.70f + 0.20f * sin(t * 0.54f + 3.6f)), h), rV, c3.copy(alpha = 0.44f)),
                Triple(Offset(0f, h * (0.28f + 0.20f * sin(t * 0.44f + 0.9f))), rH, c3.copy(alpha = 0.44f)),
                Triple(Offset(0f, h * (0.74f + 0.18f * cos(t * 0.50f + 3.1f))), rH, c0.copy(alpha = 0.40f)),
                Triple(Offset(w, h * (0.30f + 0.20f * cos(t * 0.47f + 2.5f))), rH, c1.copy(alpha = 0.46f)),
                Triple(Offset(w, h * (0.72f + 0.19f * sin(t * 0.43f + 4.8f))), rH, c2.copy(alpha = 0.42f)),
            )
            waves.forEach { (center, rad, col) ->
                drawCircle(
                    brush = Brush.radialGradient(listOf(col, Color.Transparent), center = center, radius = rad),
                    radius = rad,
                    center = center,
                )
            }

            // 3D Fixed-World Dust Motes projected through the exact same camera
            val camCell = floor(camZ / 2.2f).toInt()
            for (step in (camCell + 1)..(camCell + 12)) {
                for (sub in 0..1) {
                    val seed = step * 3.17f + sub * 19.4f
                    val pxW = sin(seed) * 5.2f
                    val pyW = cos(seed * 1.73f) * 3.8f
                    val pzW = step * 2.2f + sub * 1.1f
                    val dz = pzW - camZ
                    if (dz <= 0.6f) continue
                    val persp = TUNNEL_FOCAL / dz
                    val sx = w * 0.5f + (pxW - camX) * persp * (w * 0.16f)
                    val sy = h * 0.5f + (pyW - camY) * persp * (h * 0.16f)
                    if (sx < -10f || sx > w + 10f || sy < -10f || sy > h + 10f) continue
                    val sz = (2.8f * persp).coerceIn(1.5f, 5.5f)
                    val op = (TUNNEL_FOCAL / dz).coerceIn(0f, 0.34f) * ((dz - 0.6f) / 1.4f).coerceIn(0f, 1f)
                    drawCircle(Color.White.copy(alpha = op), radius = sz * 0.5f, center = Offset(sx, sy))
                }
            }
        }

        // Fixed-world 3D Words projected back-to-front (Painter's algorithm)
        val startI = (cur - 1).coerceAtLeast(0)
        val endI = (cur + 6).coerceAtMost(words.lastIndex)
        data class ProjectedWord(val dz: Float, val idx: Int, val sx: Float, val sy: Float, val fontSp: Float, val alpha: Float)
        val projected = mutableListOf<ProjectedWord>()

        for (idx in startI..endI) {
            val (wx, wy, wz) = wordWorldPos(idx)
            val dz = wz - camZ
            if (dz <= 0.35f || dz > TUNNEL_Z_STEP * 7.2f) continue
            val persp = TUNNEL_FOCAL / dz
            val sx = vwPx * 0.5f + (wx - camX) * persp * (vwPx * 0.18f)
            val sy = vhPx * 0.5f + (wy - camY) * persp * (vhPx * 0.16f)
            val charCount = words[idx].text.length.coerceAtLeast(1)
            val fitScale = (7.5f / charCount.toFloat()).coerceIn(0.40f, 1.0f)
            val fontSp = (54f * scale * persp * fitScale).coerceIn(11f, 88f)
            val isActive = idx == curIdx
            val op = when {
                !isActive && dz < 2.35f -> ((dz - 1.55f) / 0.80f).coerceIn(0f, 1f).pow(2) * 0.45f
                isActive -> 1f
                else -> (TUNNEL_FOCAL / dz).pow(1.65f).coerceIn(0f, 0.85f)
            }
            if (op >= 0.02f) {
                projected.add(ProjectedWord(dz, idx, sx, sy, fontSp, op))
            }
        }
        projected.sortByDescending { it.dz }

        projected.forEach { p ->
            val w = words[p.idx]
            val isActive = p.idx == curIdx
            val halfBoxW = (vwPx * 0.45f).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset((p.sx - halfBoxW).roundToInt(), (p.sy - p.fontSp * 1.4f).roundToInt()) }
                    .width(with(density) { (halfBoxW * 2).toDp() })
                    .graphicsLayer { alpha = p.alpha },
                contentAlignment = Alignment.Center,
            ) {
                if (isActive && w.syllables.size > 1) {
                    Text(
                        text = buildAnnotatedString {
                            w.syllables.forEach { (stxt, s0, _) ->
                                val lit = effectiveMs + 30.0 >= s0
                                withStyle(SpanStyle(color = if (lit) Color.White else Color(0x80FFFFFF))) {
                                    append(stxt)
                                }
                            }
                        },
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = p.fontSp.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else {
                    Text(
                        text = w.text,
                        fontFamily = FontFamily.Serif,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                        fontSize = p.fontSp.sp,
                        color = if (isActive) Color.White else Color(0xCCD8DAE8),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

// ─── Mode 2: VINTAGE BOOK (105ms Stop-Motion 12-Page Novel Flip + Stabilo Highlighter!) ───

private data class BookSpread(
    val topLines: List<String>,
    val centerLeft: String,
    val centerRight: String,
    val bottomLines: List<String>,
)

private val BOOK_SPREADS = listOf(
    BookSpread(
        listOf(
            "He walked along the wet avenue where sodium lamps painted thin",
            "ribbons of gold across the dark asphalt. Every doorway held the",
            "warm hum of late conversations drifting up from cellar kitchens,",
            "and somewhere beyond the viaduct a night train gathered speed",
            "toward the coast while paper leaves turned slowly in the gutter",
        ),
        "quietly along the stone embankment he paused beneath the",
        "and listened to the steady rain falling across the rooftops.",
        listOf(
            "In his coat pocket lay a folded timetable from the previous autumn,",
            "its ink smudged at the creases where his thumb had rested during",
            "the crossing. Nothing in the harbour looked the same after dusk,",
            "yet the iron bollards still smelled faintly of salt and wet rope",
            "as the ferry horn echoed once across the black channel waters.",
        ),
    ),
    BookSpread(
        listOf(
            "The library smelled faintly of cedar drawers and old linen bindings",
            "stacked three deep along the gallery rail. A ladder rested on brass",
            "rollers beside the tall arched window overlooking the glasshouse,",
            "where condensation traced slow silver threads down each pane",
            "while the curator arranged stamped index cards in timber trays",
        ),
        "resting behind glass cabinets preserved in silence among",
        "pages no one had opened since the long winter of the flood.",
        listOf(
            "the winter of the great flood. On the oak table lay a lens",
            "and a folded chart of the coastline marked with vermilion ink.",
            "Through the corridor came the muffled chime of the pendulum",
            "counting out the quarter hour, followed by soft floorboards",
            "as someone crossed the reading room toward the spiral stair.",
        ),
    ),
    BookSpread(
        listOf(
            "At daybreak the fishermen sorted coiled nets along the granite",
            "steps while the lighthouse lamp still revolved against the grey",
            "horizon. Gulls wheeled low over the breakwater, their cries lost",
            "in the steady rush of surf against the outer pilings. A kettle",
            "sang inside the boathouse where tide tables hung on an iron nail",
        ),
        "watching the pale lanterns drifting outward toward the",
        "before the morning wind rose across the quiet outer harbour.",
        listOf(
            "Two skiffs pushed clear of the slipway, oars dipping cleanly into",
            "the glassy swell as the town behind them woke window by window.",
            "Smoke curled straight upward from the bakery near the quay,",
            "and across the channel the low headland emerged out of silver",
            "haze like the hull of an anchored vessel waiting for the tide.",
        ),
    ),
    BookSpread(
        listOf(
            "Inside the watchmaker's workshop a dozen brass pendulums kept",
            "different versions of the evening, ticking in chorus behind",
            "the frosted shopfront glass. Tiny springs and ruby bearings shone",
            "on the green baize mat beneath the hooded lamp as rain drummed",
            "against the copper awning overhanging the narrow cobbled street",
        ),
        "each tiny brass gear measured carefully against",
        "a quiet rhythm echoing softly through the shadowed shopfront.",
        listOf(
            "He set down the tweezers and wound the silver pocket case three",
            "turns until the balance wheel caught with a crisp heartbeat.",
            "Across the square theatre doors opened onto damp pavement and",
            "umbrellas bloomed in clusters beneath the glowing marquee before",
            "scattering down side streets toward the waiting tramway shelter.",
        ),
    ),
    BookSpread(
        listOf(
            "She leaned her forehead against the cool carriage window as dark",
            "pines gave way to open fields silvered by frost. Somewhere ahead",
            "the dining car stewards were clearing porcelain cups from linen",
            "cloths while the locomotive climbed steadily through the pass",
            "and sparks vanished one by one into the clear mountain night",
        ),
        "turning her gaze back toward the glass remembering every",
        "spoken softly on the platform moments before the train left.",
        listOf(
            "By midnight the station platform lay deserted save for a single",
            "porter wheeling mail sacks beneath the cast-iron canopy. Cold air",
            "rushed through the open vestibule carrying the scent of woodsmoke",
            "and wet slate as the conductor raised his green lantern high",
            "and the long line of lit carriages began to glide forward again.",
        ),
    ),
    BookSpread(
        listOf(
            "On the third floor of the conservatory a grand piano stood open",
            "beside tall French doors draped in faded velvet curtains. Dust",
            "motes hung suspended in a slanted beam of late afternoon light",
            "while pages of hand-copied scores fluttered gently whenever a",
            "breeze crossed the courtyard from the stone fountain below",
        ),
        "fingers resting lightly over the keys holding the final",
        "until the tall vaulted room grew completely warm and still.",
        listOf(
            "Downstairs the iron gate clicked shut and footsteps faded along",
            "the gravel path lined with clipped boxwood hedges. She closed",
            "the fallboard softly, gathered her notebook from the music desk,",
            "and stood watching long amber shadows stretch across the parquet",
            "until the bell tower struck six over the quiet roofs of town.",
        ),
    ),
)

@Composable
private fun BookVisualCanvas(
    words: List<VisualWord>,
    effectiveMs: Double,
    timeSec: Float,
    modifier: Modifier = Modifier,
) {
    val curIdx = words.indexOfLast { effectiveMs + 40.0 >= it.startMs }.takeIf { it >= 0 }
    val activeWord = curIdx?.let { words[it].text } ?: "…"

    // Crisp 105ms (~9.5 flips/sec) stop-motion match-cut cadence with prime-step indexing
    val clockMs = if (effectiveMs > 1.0) effectiveMs else (timeSec * 1000.0)
    val timeFlip = floor(clockMs / 105.0).toInt()
    val wordSeed = curIdx ?: 0
    val flipId = timeFlip * 5 + wordSeed * 7
    val spread = BOOK_SPREADS[Math.floorMod(flipId, BOOK_SPREADS.size)]

    val bodyFontSize = 18.sp

    // Left-to-right Stabilo yellow highlighter swipe + snappy word impact
    val wordAgeMs = curIdx?.let { (effectiveMs - words[it].startMs).coerceAtLeast(0.0).toFloat() } ?: 999f
    val wordDurMs = curIdx?.let { (words[it].endMs - words[it].startMs).coerceIn(110.0, 420.0).toFloat() } ?: 200f
    val swipeRaw = (wordAgeMs / (wordDurMs * 0.55f).coerceIn(75f, 150f)).coerceIn(0f, 1f)
    val swipePct = 1f - (1f - swipeRaw).pow(3)
    val wordPop = 1f + 0.12f * exp(-wordAgeMs / 55f)

    val proseInk = Color(0xFF3D3A35)

    Box(modifier = modifier.background(Color(0xFFEFEAE0))) {
        // Layer 1: Authentic macro vintage book paper texture
        Image(
            painter = painterResource(R.drawable.book_paper),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Steady warm ambient paper wash + steady symmetric soft page-edge shadow (NO flashing!)
        Box(modifier = Modifier.fillMaxSize().background(Color(0x18FBF6EB)))
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(44.dp)
                .background(Brush.horizontalGradient(listOf(Color(0x1E1C1710), Color.Transparent))),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(44.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x1E1C1710)))),
        )

        // Layer 2: Uniform, perfectly aligned full-bleed novel page with Active Word LOCKED Dead-Center!
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val opacitiesTop = listOf(0.42f, 0.58f, 0.72f, 0.84f, 0.90f)
            spread.topLines.forEachIndexed { i, line ->
                Text(
                    text = line,
                    fontFamily = FontFamily.Serif,
                    fontSize = bodyFontSize,
                    color = proseInk.copy(alpha = opacitiesTop[i]),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                )
            }

            // Center Focus Row: edge-to-edge left prose + DEAD-CENTER HIGHLIGHTED WORD + edge-to-edge right prose
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = spread.centerLeft,
                    fontFamily = FontFamily.Serif,
                    fontSize = bodyFontSize,
                    color = proseInk.copy(alpha = 0.82f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                )

                // Dead-Center Word with Real Stabilo Chisel-Tip Yellow Highlighter Swipe (NO pill border!)
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.graphicsLayer {
                        scaleX = wordPop
                        scaleY = wordPop
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(vertical = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(swipePct.coerceAtLeast(0.08f))
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xD8FDE047), Color(0xE8FACC15))
                                    )
                                ),
                        )
                    }
                    val focusFontSp = (25f * (8.5f / activeWord.length.coerceAtLeast(1).toFloat()).coerceIn(0.56f, 1.0f)).sp
                    Text(
                        text = activeWord,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = focusFontSp,
                        color = Color(0xFF141210),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }

                Text(
                    text = spread.centerRight,
                    fontFamily = FontFamily.Serif,
                    fontSize = bodyFontSize,
                    color = proseInk.copy(alpha = 0.82f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                )
            }

            val opacitiesBot = listOf(0.90f, 0.84f, 0.72f, 0.58f, 0.42f)
            spread.bottomLines.forEachIndexed { i, line ->
                Text(
                    text = line,
                    fontFamily = FontFamily.Serif,
                    fontSize = bodyFontSize,
                    color = proseInk.copy(alpha = opacitiesBot[i]),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}
