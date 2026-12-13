package tech.nordicproject.loom.ui.components

import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tech.nordicproject.loom.R
import tech.nordicproject.loom.data.ApiPlaylist
import tech.nordicproject.loom.data.UserProfile
import tech.nordicproject.loom.ui.theme.LoomColors
import tech.nordicproject.loom.ui.theme.LoomDisplayFont

@Composable
fun LoomCoverImage(
    url: String?,
    size: Dp,
    radius: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(LoomColors.BgSubtle),
        contentAlignment = Alignment.Center,
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(url)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.playlist_empty),
                error = painterResource(R.drawable.playlist_empty),
                modifier = Modifier.fillMaxSize().clip(shape),
            )
        } else {
            Image(
                painter = painterResource(R.drawable.playlist_empty),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(shape),
            )
        }
    }
}

/**
 * Spotify-style 2x2 rounded cover mosaic for playlists with >=4 tracks, single cover for 1-3,
 * and our fine film-grain artwork (`playlist_empty.jpg`) for empty playlists.
 */
@Composable
fun LoomPlaylistArt(
    playlist: ApiPlaylist,
    tileUrls: List<String>,
    size: Dp,
    radius: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(radius)
    if (!playlist.coverUrl.isNullOrBlank()) {
        LoomCoverImage(playlist.coverUrl, size, radius, modifier)
        return
    }
    if (tileUrls.size >= 4) {
        Column(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(LoomColors.BgSubtle),
        ) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                AsyncImage(
                    model = tileUrls[0],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.playlist_empty),
                    error = painterResource(R.drawable.playlist_empty),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                AsyncImage(
                    model = tileUrls[1],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.playlist_empty),
                    error = painterResource(R.drawable.playlist_empty),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                AsyncImage(
                    model = tileUrls[2],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.playlist_empty),
                    error = painterResource(R.drawable.playlist_empty),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                AsyncImage(
                    model = tileUrls[3],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.playlist_empty),
                    error = painterResource(R.drawable.playlist_empty),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
        return
    }
    LoomCoverImage(tileUrls.firstOrNull(), size, radius, modifier)
}

/** True 1:1 square Liked Songs artwork using ContentScale.Crop + crisp white heart. */
@Composable
fun LoomLikedArt(
    size: Dp,
    radius: Dp = 16.dp,
    heartSize: Dp = (size * 0.4f),
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.liked_gradient),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(shape),
        )
        Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(heartSize),
        )
    }
}

@Composable
fun LoomUserAvatar(
    user: UserProfile?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val initial = (user?.displayName?.firstOrNull()
        ?: user?.username?.firstOrNull()
        ?: 'L').uppercaseChar().toString()
    val rawUrl = user?.avatarUrl?.takeIf { it.isNotBlank() }

    // Decode data:image/...;base64,... URLs natively (Coil 2.x doesn't decode data: URIs by default!)
    val dataBitmap = remember(rawUrl) {
        if (rawUrl != null && rawUrl.startsWith("data:")) {
            runCatching {
                val b64 = rawUrl.substringAfter(";base64,", "")
                if (b64.isNotEmpty()) {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                } else null
            }.getOrNull()
        } else null
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(LoomColors.BrandTint)
            .border(1.5.dp, LoomColors.BorderDefault, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // Fallback initial always sits behind image so avatar is NEVER an empty circle
        Text(
            text = initial,
            fontFamily = LoomDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
            color = LoomColors.BrandPrimary,
        )
        if (dataBitmap != null) {
            Image(
                bitmap = dataBitmap,
                contentDescription = "Profile picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else if (rawUrl != null && !rawUrl.startsWith("data:")) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(rawUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "Profile picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        }
    }
}

@Composable
fun SectionHeading(
    lead: String,
    accent: String,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = "$lead ",
            fontFamily = LoomDisplayFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 21.sp,
            color = LoomColors.TextPrimary,
        )
        Text(
            text = accent,
            fontFamily = LoomDisplayFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 21.sp,
            color = LoomColors.BrandPrimary,
        )
    }
}

/**
 * Extracts 4 vibrant album-art palette colors asynchronously using AndroidX Palette
 * to drive our living 120fps Aurora Lyrics backdrop & 360° Tunnel Ambilight perimeter glow!
 */
data class ExtractedPalette(
    val baseColor: Color = Color(0xFF14131B),
    val accents: List<Color> = listOf(
        Color(0xFFEE7D52),
        Color(0xFF9B6EF3),
        Color(0xFF42A5F5),
        Color(0xFFF5A623),
    ),
)

@Composable
fun rememberCoverPalette(coverUrl: String?): ExtractedPalette {
    val context = LocalContext.current
    var palette by remember(coverUrl) { mutableStateOf(ExtractedPalette()) }

    LaunchedEffect(coverUrl) {
        if (coverUrl.isNullOrBlank()) return@LaunchedEffect
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val loader = ImageLoader(context)
                val req = ImageRequest.Builder(context)
                    .data(coverUrl)
                    .allowHardware(false)
                    .size(128, 128)
                    .build()
                val res = loader.execute(req) as? SuccessResult ?: return@runCatching null
                val bmp = (res.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                val p = Palette.from(bmp).maximumColorCount(12).generate()
                val raw = listOfNotNull(
                    p.vibrantSwatch?.rgb,
                    p.lightVibrantSwatch?.rgb,
                    p.mutedSwatch?.rgb,
                    p.darkVibrantSwatch?.rgb,
                    p.dominantSwatch?.rgb,
                ).distinct()
                val accents = if (raw.isNotEmpty()) {
                    List(4) { i -> Color(raw[i % raw.size]) }
                } else {
                    ExtractedPalette().accents
                }
                val dom = p.darkMutedSwatch?.rgb ?: p.darkVibrantSwatch?.rgb ?: p.dominantSwatch?.rgb
                val base = if (dom != null) {
                    val c = Color(dom)
                    Color(
                        red = (c.red * 0.24f).coerceIn(0.04f, 0.22f),
                        green = (c.green * 0.24f).coerceIn(0.04f, 0.22f),
                        blue = (c.blue * 0.28f).coerceIn(0.06f, 0.26f),
                        alpha = 1f,
                    )
                } else {
                    Color(0xFF14131B)
                }
                ExtractedPalette(baseColor = base, accents = accents)
            }.getOrNull()
        }
        if (extracted != null) palette = extracted
    }
    return palette
}

/** Domed squircle primary button matching desktop Loom's tactile 3D top-lit button aesthetic. */
@Composable
fun DomedPrimarySurface(
    modifier: Modifier = Modifier,
    radius: Dp = 14.dp,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val topHighlight = androidx.compose.ui.graphics.lerp(LoomColors.BrandPrimary, Color.White, 0.22f)
    val base = modifier
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(topHighlight, LoomColors.BrandPrimary, LoomColors.BrandHover)
            )
        )
        .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
    val clickableMod = if (onClick != null) base.clickable(enabled = enabled, onClick = onClick) else base
    Box(
        modifier = clickableMod.padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
