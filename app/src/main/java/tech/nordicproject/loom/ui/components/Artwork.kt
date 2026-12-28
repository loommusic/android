package tech.nordicproject.loom.ui.components

import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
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
import tech.nordicproject.loom.ui.theme.LoomUiFont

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
            .background(LoomColors.BrandPrimary),
        contentAlignment = Alignment.Center,
    ) {
        // Plain weave while the cover loads, or when there is none.
        WovenArt(R.drawable.woven_weave, Modifier.fillMaxSize())
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(url)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(shape),
            )
        }
    }
}

/**
 * 2x2 cover mosaic for playlists with four covers or more, a single cover below that,
 * and a plain woven tile for empty playlists.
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
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                AsyncImage(
                    model = tileUrls[1],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                AsyncImage(
                    model = tileUrls[2],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                AsyncImage(
                    model = tileUrls[3],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
        return
    }
    LoomCoverImage(tileUrls.firstOrNull(), size, radius, modifier)
}

/** Liked Songs artwork: a heart woven in cream on the accent colour. */
@Composable
fun LoomLikedArt(
    size: Dp,
    radius: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    WovenArt(
        res = R.drawable.woven_liked,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(radius))
            .background(LoomColors.BrandPrimary),
    )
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
            // Darker cloth than the accent, so the initial stays readable.
            .background(lerp(LoomColors.BrandPrimary, Color.Black, 0.42f)),
        contentAlignment = Alignment.Center,
    ) {
        WovenArt(R.drawable.woven_weave, Modifier.fillMaxSize())
        // The initial always sits behind the picture, so the avatar is never an empty circle
        Text(
            text = initial,
            fontFamily = LoomDisplayFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.5f).sp,
            color = Color.White,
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
            fontSize = 25.sp,
            letterSpacing = (-0.5).sp,
            color = LoomColors.TextPrimary,
        )
        Text(
            text = accent,
            fontFamily = LoomDisplayFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 25.sp,
            letterSpacing = (-0.5).sp,
            color = LoomColors.AccentDisplay,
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
fun rememberCoverPalette(coverUrl: String?): ExtractedPalette =
    rememberCoverPaletteOrNull(coverUrl) ?: ExtractedPalette()

/** Null until the cover has been read. */
@Composable
fun rememberCoverPaletteOrNull(coverUrl: String?): ExtractedPalette? {
    val context = LocalContext.current
    var palette by remember(coverUrl) { mutableStateOf<ExtractedPalette?>(null) }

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

/** Solid accent button. Its content must use [LoomColors.OnAccent]. */
@Composable
fun LoomPrimaryButton(
    modifier: Modifier = Modifier,
    radius: Dp = 10.dp,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(LoomColors.BrandPrimary)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Square grey button holding a single icon. */
@Composable
fun LoomIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = LoomColors.TextPrimary,
    background: Color = LoomColors.BgSubtle,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Page title in two tones: ink, then the accent word. */
@Composable
fun PageTitle(lead: String, accent: String, modifier: Modifier = Modifier, size: TextUnit = 40.sp) {
    Text(
        text = buildAnnotatedString {
            append(lead)
            if (accent.isNotEmpty()) {
                if (lead.isNotEmpty() && !lead.endsWith("\n")) append(" ")
                withStyle(SpanStyle(color = LoomColors.AccentDisplay)) { append(accent) }
            }
        },
        fontFamily = LoomDisplayFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = size,
        lineHeight = size * 1.02f,
        letterSpacing = size * -0.025f,
        color = LoomColors.TextPrimary,
        modifier = modifier,
    )
}

/** Artwork with a title and one muted line, used by every horizontal shelf. */
@Composable
fun ShelfCard(
    title: String,
    subtitle: String,
    width: Dp,
    onClick: () -> Unit,
    artwork: @Composable () -> Unit,
) {
    Column(modifier = Modifier.width(width).clickable(onClick = onClick)) {
        artwork()
        Text(
            text = title,
            fontFamily = LoomUiFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = LoomColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 9.dp),
        )
        Text(
            text = subtitle,
            fontFamily = LoomUiFont,
            fontSize = 12.5.sp,
            color = LoomColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Woven band in the cover colours with the artwork ringed over it, for playlists and albums. */
@Composable
fun WovenHeader(
    bandColors: List<Color>,
    title: String,
    onBack: () -> Unit,
    artwork: @Composable () -> Unit,
    topActions: @Composable RowScope.() -> Unit = {},
    details: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        WovenArt(R.drawable.woven_band, Modifier.fillMaxWidth().height(190.dp), threads = bandColors)
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LoomIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, background = LoomColors.BgWhite)
                Spacer(Modifier.weight(1f))
                topActions()
            }
            Row(
                modifier = Modifier.padding(top = 26.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(
                    Modifier
                        .shadow(18.dp, RoundedCornerShape(14.dp))
                        .background(LoomColors.BgWhite, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                ) {
                    artwork()
                }
                Column(Modifier.weight(1f).padding(start = 14.dp, bottom = 4.dp)) {
                    PageTitle(title, "", size = if (title.length > 12) 26.sp else 36.sp)
                    details()
                }
            }
        }
    }
}
