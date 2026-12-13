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
import androidx.compose.ui.graphics.lerp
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

object LoomColors {
    var IsDark by mutableStateOf(false)
        internal set

    var BgWhite by mutableStateOf(Color(0xFFFFFFFF))
        internal set
    var BgAlabaster by mutableStateOf(Color(0xFFF7F7F9))
        internal set
    var BgSubtle by mutableStateOf(Color(0xFFF1F1F4))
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
    var TextMuted by mutableStateOf(Color(0xFF8A8A96))
        internal set
    val TextOnBrand = Color(0xFFFFFFFF)

    val Danger = Color(0xFFDC2626)
    var DangerBg by mutableStateOf(Color(0xFFFEF2F2))
        internal set
    val Success = Color(0xFF16A34A)
    var SuccessBg by mutableStateOf(Color(0xFFDCFCE7))
        internal set
    val DiscordBg = Color(0xFF5865F2)

    internal fun apply(darkTheme: Boolean, accentHex: Long) {
        val accent = Color(accentHex)
        val surfaceBase = if (darkTheme) Color(0xFF16161E) else Color(0xFFFFFFFF)

        IsDark = darkTheme
        BrandPrimary = accent
        BrandHover = lerp(accent, Color.Black, 0.14f)
        BrandPeach = lerp(accent, surfaceBase, if (darkTheme) 0.52f else 0.68f)
        BrandTint = lerp(accent, surfaceBase, if (darkTheme) 0.80f else 0.88f)

        if (darkTheme) {
            BgWhite = Color(0xFF0E0E13)
            BgAlabaster = Color(0xFF16161E)
            BgSubtle = Color(0xFF1E1E28)
            BgHover = Color(0xFF282836)
            BorderSubtle = Color(0xFF22222E)
            BorderDefault = Color(0xFF2D2D3B)
            BorderStrong = Color(0xFF3E3E50)
            TextPrimary = Color(0xFFF5F5FA)
            TextSecondary = Color(0xFFA4A4B4)
            TextMuted = Color(0xFF767686)
            DangerBg = Color(0xFF2D1418)
            SuccessBg = Color(0xFF123020)
        } else {
            BgWhite = Color(0xFFFFFFFF)
            BgAlabaster = Color(0xFFF7F7F9)
            BgSubtle = Color(0xFFF1F1F4)
            BgHover = Color(0xFFE8E8EE)
            BorderSubtle = Color(0xFFECECF0)
            BorderDefault = Color(0xFFDFDFE6)
            BorderStrong = Color(0xFFCCCCD6)
            TextPrimary = Color(0xFF111114)
            TextSecondary = Color(0xFF55555E)
            TextMuted = Color(0xFF8A8A96)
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
            onPrimary = LoomColors.TextOnBrand,
            primaryContainer = LoomColors.BrandTint,
            onPrimaryContainer = LoomColors.BrandPrimary,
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
            onPrimary = LoomColors.TextOnBrand,
            primaryContainer = LoomColors.BrandTint,
            onPrimaryContainer = LoomColors.BrandPrimary,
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
