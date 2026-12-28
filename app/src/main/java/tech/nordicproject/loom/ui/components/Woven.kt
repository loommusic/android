package tech.nordicproject.loom.ui.components

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.nordicproject.loom.R
import tech.nordicproject.loom.data.ApiTrack
import tech.nordicproject.loom.ui.theme.LoomColors

val DAILY_MIX_ART = listOf(
    R.drawable.woven_mix1,
    R.drawable.woven_mix2,
    R.drawable.woven_mix3,
    R.drawable.woven_mix4,
    R.drawable.woven_mix5,
)

private data class ArtKey(val res: Int, val width: Int, val height: Int)

private val artCache = object : LruCache<ArtKey, ImageBitmap>(24 * 1024) {
    override fun sizeOf(key: ArtKey, value: ImageBitmap) = value.width * value.height * 4 / 1024
}

/**
 * Crops the artwork to the box and shrinks it to its exact pixel size, halving first: the weave is
 * so fine that a single-pass GPU downscale would turn it into moiré.
 */
private fun loadArt(resources: Resources, key: ArtKey): ImageBitmap {
    val source = BitmapFactory.decodeResource(
        resources,
        key.res,
        BitmapFactory.Options().apply { inScaled = false },
    )
    val fit = max(key.width.toFloat() / source.width, key.height.toFloat() / source.height)
    val cropW = (key.width / fit).roundToInt().coerceIn(1, source.width)
    val cropH = (key.height / fit).roundToInt().coerceIn(1, source.height)
    var art = Bitmap.createBitmap(source, (source.width - cropW) / 2, (source.height - cropH) / 2, cropW, cropH)
    while (art.width >= key.width * 2 && art.height >= key.height * 2) {
        art = Bitmap.createScaledBitmap(art, art.width / 2, art.height / 2, true)
    }
    return Bitmap.createScaledBitmap(art, key.width, key.height, true).asImageBitmap()
}

/**
 * Woven artwork filling its box.
 *
 * [threads] colours an artwork made of shade + transparency (hero, band): one colour, or several
 * blended from left to right. Leave it empty for the others: overlays need a solid background
 * behind them, mixes and genres keep their own colours.
 */
@Composable
fun WovenArt(
    @DrawableRes res: Int,
    modifier: Modifier = Modifier,
    threads: List<Color> = emptyList(),
) {
    val resources = LocalContext.current.resources
    var box by remember { mutableStateOf(IntSize.Zero) }
    val key = ArtKey(res, box.width, box.height)
    val art by produceState(artCache.get(key), key) {
        value = artCache.get(key)
        if (value == null && key.width > 0 && key.height > 0) {
            value = withContext(Dispatchers.Default) { loadArt(resources, key) }.also { artCache.put(key, it) }
        }
    }
    Box(
        modifier = modifier
            .onSizeChanged { box = it }
            .graphicsLayer {
                if (threads.isNotEmpty()) compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawBehind {
                val bitmap = art ?: return@drawBehind
                drawImage(bitmap)
                if (threads.size == 1) {
                    drawRect(threads.first(), blendMode = BlendMode.Modulate)
                } else if (threads.isNotEmpty()) {
                    drawRect(Brush.horizontalGradient(threads), blendMode = BlendMode.Modulate)
                }
            },
    )
}

/** The band behind a playlist or album header takes the colours of its covers. */
@Composable
fun rememberBandColors(coverUrls: List<String>): List<Color> {
    val accent = LoomColors.BrandPrimary
    val palettes = coverUrls.filter { it.isNotBlank() }.distinct().take(4).map { rememberCoverPaletteOrNull(it) }
    val colors = palettes.mapNotNull { it?.accents?.firstOrNull() }
    return when (colors.size) {
        0 -> listOf(accent)
        else -> colors
    }
}

/** Progress drawn as a thread: it waves while music plays and pulls taut when it stops. */
@Composable
fun LoomThread(
    fraction: Float,
    moving: Boolean,
    modifier: Modifier = Modifier,
    amplitude: Dp = if (moving) 4.dp else 0.dp,
    color: Color = LoomColors.BrandPrimary,
    restColor: Color? = LoomColors.BgHover,
    knobRadius: Dp = 0.dp,
) {
    // The transition only exists while moving, so a paused thread costs no frames.
    val phase = if (moving) {
        rememberInfiniteTransition(label = "thread").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
            label = "thread-phase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val path = remember { Path() }
    Canvas(modifier) {
        val y = size.height / 2f
        val end = size.width * fraction.coerceIn(0f, 1f)
        if (restColor != null && end < size.width) {
            drawLine(restColor, Offset(end, y), Offset(size.width, y), 2.dp.toPx(), StrokeCap.Round)
        }
        if (end > 1f) {
            val wave = 26.dp.toPx()
            val taper = 14.dp.toPx()
            val amp = amplitude.toPx()
            val step = 2.dp.toPx()
            path.rewind()
            path.moveTo(0f, y)
            var x = 0f
            while (x < end) {
                x = min(x + step, end)
                // Taut at both ends so the thread leaves its anchor and meets the knob.
                val ease = (min(x, end - x) / taper).coerceIn(0f, 1f)
                val angle = (x / wave - phase.value) * 2f * PI.toFloat()
                path.lineTo(x, y + sin(angle) * amp * ease)
            }
            drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
        if (knobRadius > 0.dp) {
            val r = knobRadius.toPx()
            drawCircle(color, r, Offset(end.coerceIn(r, max(r, size.width - r)), y))
        }
    }
}

data class DailyMix(val number: Int, val artists: String, val tracks: List<ApiTrack>)

/** Up to five mixes from the listener's own pool. They stay put all day, whatever gets played. */
object DailyMixes {
    private const val MIN_TRACKS = 4
    private const val DAY_MS = 86_400_000L
    private var cached: Pair<Any, List<DailyMix>>? = null

    fun of(recommendations: List<ApiTrack>, recent: List<ApiTrack>, liked: List<ApiTrack>): List<DailyMix> {
        val day = System.currentTimeMillis() / DAY_MS
        val key = listOf(day, recommendations.map { it.id }, recent.isEmpty(), liked.isEmpty())
        cached?.let { (k, mixes) -> if (k == key) return mixes }
        return build(recommendations + recent + liked, day).also { cached = key to it }
    }

    private fun build(pool: List<ApiTrack>, day: Long): List<DailyMix> {
        val tracks = pool.distinctBy { it.id }
        // An artist never spans two mixes.
        val byArtist = tracks.groupBy { it.artists.firstOrNull() ?: "Unknown artist" }
            .toList()
            .sortedByDescending { it.second.size }
        val count = minOf(tracks.size / MIN_TRACKS, byArtist.size, DAILY_MIX_ART.size)
        if (count == 0) return emptyList()
        val bins = List(count) { mutableListOf<Pair<String, List<ApiTrack>>>() }
        byArtist.forEach { group -> bins.minBy { bin -> bin.sumOf { it.second.size } }.add(group) }
        return bins.mapIndexed { i, bin ->
            DailyMix(
                number = i + 1,
                artists = bin.take(3).joinToString(", ") { it.first },
                tracks = bin.flatMap { it.second }.shuffled(kotlin.random.Random(day * 31 + i)),
            )
        }
    }
}
