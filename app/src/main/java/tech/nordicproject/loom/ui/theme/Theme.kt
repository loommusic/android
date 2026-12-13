package tech.nordicproject.loom.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import tech.nordicproject.loom.R

object LoomColors {
    val BgWhite = Color(0xFFFFFFFF)
    val BgAlabaster = Color(0xFFF7F7F9)
    val BgSubtle = Color(0xFFF1F1F4)
    val BgHover = Color(0xFFE8E8EE)

    val BorderSubtle = Color(0xFFECECF0)
    val BorderDefault = Color(0xFFDFDFE6)
    val BorderStrong = Color(0xFFCCCCD6)

    val BrandPrimary = Color(0xFFEE7D52)
    val BrandHover = Color(0xFFDF6A3E)
    val BrandPeach = Color(0xFFFFE3CC)
    val BrandTint = Color(0xFFFFF3EC)

    val TextPrimary = Color(0xFF111114)
    val TextSecondary = Color(0xFF55555E)
    val TextMuted = Color(0xFF8A8A96)
    val TextOnBrand = Color(0xFFFFFFFF)

    val Danger = Color(0xFFDC2626)
    val DangerBg = Color(0xFFFEF2F2)
    val Success = Color(0xFF16A34A)
    val SuccessBg = Color(0xFFDCFCE7)
    val DiscordBg = Color(0xFF5865F2)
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

private val LoomLightScheme = lightColorScheme(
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

private val LoomTypography = Typography(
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
fun LoomTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LoomLightScheme,
        typography = LoomTypography,
        content = content,
    )
}
