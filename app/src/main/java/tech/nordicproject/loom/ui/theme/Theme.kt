package tech.nordicproject.loom.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R

data class LoomAccentPreset(
    val name: String,
    val argb: Long,
) {
    val color: Color get() = Color(argb)
}

val LOOM_ACCENT_PRESETS: List<LoomAccentPreset> = listOf(
    LoomAccentPreset("Loom Peach", 0xFFEE7D52L),
    LoomAccentPreset("Electric Indigo", 0xFF6366F1L),
    LoomAccentPreset("Emerald Mint", 0xFF10B981L),
    LoomAccentPreset("Rose Crimson", 0xFFF43F5EL),
    LoomAccentPreset("Cobalt Sky", 0xFF3B82F6L),
    LoomAccentPreset("Amber Gold", 0xFFF59E0BL),
    LoomAccentPreset("Amethyst", 0xFFA855F7L),
    LoomAccentPreset("Coral Sunset", 0xFFFB7185L),
)

private val Ink = Color(0xFF2A0F04)

private fun contrast(a: Color, b: Color): Float {
    val (x, y) = a.luminance() to b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

/** Pushes [accent] away from [background] until it reaches the wanted contrast ratio. */
private fun readable(accent: Color, background: Color, ratio: Float, dark: Boolean): Color {
    val target = if (dark) Color.White else Color.Black
    var c = accent
    var step = 0f
    while (step <= 0.7f && contrast(c, background) < ratio) {
        c = mix(accent, target, step)
        step += 0.02f
    }
    return c
}

/** Plain sRGB blend, so tones match the desktop and web apps. */
private fun mix(a: Color, b: Color, t: Float) = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
)

object LoomColors {
    var IsDark by mutableStateOf(false)
        internal set

    var BgWhite by mutableStateOf(Color(0xFFFFFFFF))
        internal set
    var BgAlabaster by mutableStateOf(Color(0xFFF6F6F8))
        internal set
    var BgSubtle by mutableStateOf(Color(0xFFF0F0F3))
        internal set
    var BgHover by mutableStateOf(Color(0xFFE8E8EE))
        internal set

    var BorderSubtle by mutableStateOf(Color(0xFFECECF0))
        internal set
    var BorderDefault by mutableStateOf(Color(0xFFDFDFE6))
        internal set
    var BorderStrong by mutableStateOf(Color(0xFFCCCCD6))
        internal set

    var BrandPrimary by mutableStateOf(Color(0xFFEE7D52))
        internal set
    var BrandHover by mutableStateOf(Color(0xFFDF6A3E))
        internal set
    var BrandPeach by mutableStateOf(Color(0xFFFFE3CC))
        internal set
    var BrandTint by mutableStateOf(Color(0xFFFFF3EC))
        internal set

    var TextPrimary by mutableStateOf(Color(0xFF111114))
        internal set
    var TextSecondary by mutableStateOf(Color(0xFF55555E))
        internal set
    var TextMuted by mutableStateOf(Color(0xFF6C6C78))
        internal set

    /** Label or icon on a solid accent surface: warm ink, or white on the darkest accents. */
    var OnAccent by mutableStateOf(Ink)
        internal set
    /** Small accent text that stays readable on the page and on [BrandTint]. */
    var AccentInk by mutableStateOf(Color(0xFFB0421B))
        internal set
    /** Accent for large headings. */
    var AccentDisplay by mutableStateOf(Color(0xFFE2683B))
        internal set

    /** The accent dyed almost black: second cloth colour. */
    var AccentDeep by mutableStateOf(Color(0xFF431F12))
        internal set
    /** Undyed thread, for woven artwork on a coloured cloth. */
    val Thread = Color(0xFFFFF1E2)

    val Danger = Color(0xFFDC2626)
    var DangerBg by mutableStateOf(Color(0xFFFEF2F2))
        internal set
    val Success = Color(0xFF16A34A)
    var SuccessBg by mutableStateOf(Color(0xFFDCFCE7))
        internal set
    val DiscordBg = Color(0xFF5865F2)

    internal fun apply(darkTheme: Boolean, accentHex: Long) {
        val accent = Color(accentHex)
        val surfaceBase = if (darkTheme) Color(0xFF17171D) else Color(0xFFFFFFFF)

        IsDark = darkTheme
        BrandPrimary = accent
        BrandHover = mix(accent, Color.Black, 0.14f)
        AccentDeep = mix(accent, Color(0xFF1A0E0A), 0.80f)
        BrandPeach = mix(accent, surfaceBase, if (darkTheme) 0.52f else 0.68f)
        BrandTint = mix(accent, surfaceBase, if (darkTheme) 0.80f else 0.88f)
        OnAccent = if (contrast(accent, Ink) >= contrast(accent, Color.White)) Ink else Color.White
        AccentInk = readable(accent, BrandTint, 4.5f, darkTheme)
        AccentDisplay = readable(accent, surfaceBase, 3.3f, darkTheme)

        if (darkTheme) {
            BgWhite = Color(0xFF17171D)
            BgAlabaster = Color(0xFF1F1F27)
            BgSubtle = Color(0xFF282832)
            BgHover = Color(0xFF32323E)
            BorderSubtle = Color(0xFF2A2A34)
            BorderDefault = Color(0xFF363642)
            BorderStrong = Color(0xFF464656)
            TextPrimary = Color(0xFFF5F5FA)
            TextSecondary = Color(0xFFA4A4B4)
            TextMuted = Color(0xFF9393A3)
            DangerBg = Color(0xFF2D1418)
            SuccessBg = Color(0xFF123020)
        } else {
            BgWhite = Color(0xFFFFFFFF)
            BgAlabaster = Color(0xFFF6F6F8)
            BgSubtle = Color(0xFFF0F0F3)
            BgHover = Color(0xFFE8E8EE)
            BorderSubtle = Color(0xFFECECF0)
            BorderDefault = Color(0xFFDFDFE6)
            BorderStrong = Color(0xFFCCCCD6)
            TextPrimary = Color(0xFF111114)
            TextSecondary = Color(0xFF55555E)
            TextMuted = Color(0xFF6C6C78)
            DangerBg = Color(0xFFFEF2F2)
            SuccessBg = Color(0xFFDCFCE7)
        }
    }
}

val LoomDisplayFont = FontFamily(
    Font(R.font.bricolage_grotesque_semibold, FontWeight.SemiBold),
    Font(R.font.bricolage_grotesque_bold, FontWeight.Bold),
    Font(R.font.bricolage_grotesque_extrabold, FontWeight.ExtraBold),
)

val LoomUiFont = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
)

private fun buildTypography(): Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = LoomDisplayFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        color = LoomColors.TextPrimary,
    ),
    headlineMedium = TextStyle(
        fontFamily = LoomDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        color = LoomColors.TextPrimary,
    ),
    headlineSmall = TextStyle(
        fontFamily = LoomDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = LoomColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = LoomDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = LoomColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = LoomUiFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = LoomColors.TextPrimary,
    ),
    bodyLarge = TextStyle(
        fontFamily = LoomUiFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = LoomColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = LoomUiFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = LoomColors.TextSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = LoomUiFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = LoomUiFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = LoomUiFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
    ),
)

@Composable
fun LoomTheme(
    darkTheme: Boolean = false,
    accentHex: Long = 0xFFEE7D52L,
    content: @Composable () -> Unit,
) {
    LoomColors.apply(darkTheme, accentHex)

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = LoomColors.BrandPrimary,
            onPrimary = LoomColors.OnAccent,
            primaryContainer = LoomColors.BrandTint,
            onPrimaryContainer = LoomColors.AccentInk,
            secondary = LoomColors.TextPrimary,
            onSecondary = LoomColors.BgWhite,
            background = LoomColors.BgWhite,
            onBackground = LoomColors.TextPrimary,
            surface = LoomColors.BgWhite,
            onSurface = LoomColors.TextPrimary,
            surfaceVariant = LoomColors.BgAlabaster,
            onSurfaceVariant = LoomColors.TextSecondary,
            outline = LoomColors.BorderDefault,
            outlineVariant = LoomColors.BorderSubtle,
            error = LoomColors.Danger,
        )
    } else {
        lightColorScheme(
            primary = LoomColors.BrandPrimary,
            onPrimary = LoomColors.OnAccent,
            primaryContainer = LoomColors.BrandTint,
            onPrimaryContainer = LoomColors.AccentInk,
            secondary = LoomColors.TextPrimary,
            onSecondary = LoomColors.BgWhite,
            background = LoomColors.BgWhite,
            onBackground = LoomColors.TextPrimary,
            surface = LoomColors.BgWhite,
            onSurface = LoomColors.TextPrimary,
            surfaceVariant = LoomColors.BgAlabaster,
            onSurfaceVariant = LoomColors.TextSecondary,
            outline = LoomColors.BorderDefault,
            outlineVariant = LoomColors.BorderSubtle,
            error = LoomColors.Danger,
        )
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = buildTypography(),
        content = content,
    )
}
