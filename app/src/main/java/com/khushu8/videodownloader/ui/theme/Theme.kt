package com.khushu8.videodownloader.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khushu8.videodownloader.data.AppSettings
import com.khushu8.videodownloader.data.ThemeMode

val Violet = Color(0xFF6A3DF5)
val Orchid = Color(0xFFB44CE0)
val Coral = Color(0xFFFF5C8A)

/** The signature violet → pink gradient used on the title, icon and download button. */
val BrandGradient = Brush.linearGradient(listOf(Violet, Orchid, Coral))

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B3BE0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DEFF),
    onPrimaryContainer = Color(0xFF1C0062),
    secondary = Color(0xFFC2306A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E2),
    onSecondaryContainer = Color(0xFF3E001D),
    tertiary = Color(0xFF00838F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB2EBF2),
    onTertiaryContainer = Color(0xFF002022),
    background = Color(0xFFFCF8FF),
    onBackground = Color(0xFF1C1A22),
    surface = Color(0xFFFCF8FF),
    onSurface = Color(0xFF1C1A22),
    surfaceVariant = Color(0xFFE6E0EE),
    onSurfaceVariant = Color(0xFF48454F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F2FC),
    surfaceContainer = Color(0xFFF1ECF7),
    surfaceContainerHigh = Color(0xFFEBE6F2),
    surfaceContainerHighest = Color(0xFFE5E0EC),
    outline = Color(0xFF797580),
    outlineVariant = Color(0xFFCAC4D0),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFCBBEFF),
    onPrimary = Color(0xFF30138F),
    primaryContainer = Color(0xFF4529C4),
    onPrimaryContainer = Color(0xFFE6DEFF),
    secondary = Color(0xFFFFB1C8),
    onSecondary = Color(0xFF5E1133),
    secondaryContainer = Color(0xFF7D294A),
    onSecondaryContainer = Color(0xFFFFD9E2),
    tertiary = Color(0xFF80DEEA),
    onTertiary = Color(0xFF00363B),
    tertiaryContainer = Color(0xFF004F56),
    onTertiaryContainer = Color(0xFFB2EBF2),
    background = Color(0xFF131118),
    onBackground = Color(0xFFE6E1E9),
    surface = Color(0xFF131118),
    onSurface = Color(0xFFE6E1E9),
    surfaceVariant = Color(0xFF48454F),
    onSurfaceVariant = Color(0xFFCAC4D0),
    surfaceContainerLowest = Color(0xFF0E0C12),
    surfaceContainerLow = Color(0xFF1B1920),
    surfaceContainer = Color(0xFF1F1D25),
    surfaceContainerHigh = Color(0xFF2A2730),
    surfaceContainerHighest = Color(0xFF35323B),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF48454F),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun isAppInDarkTheme(settings: AppSettings): Boolean = when (settings.theme) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun VideoDownloaderTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = isAppInDarkTheme(settings)
    val context = LocalContext.current
    var scheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    if (dark && settings.pureBlack) {
        scheme = scheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0B0B0E),
            surfaceContainer = Color(0xFF111115),
            surfaceContainerHigh = Color(0xFF19191E),
            surfaceContainerHighest = Color(0xFF222228),
        )
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
}
