package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color(0xFFFFFDF8),
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = GoldAccent,
    onSecondary = Color(0xFF1F1400),
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = SlateSecondary,
    onTertiary = Color(0xFFFFFDF8),
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = OnSlateContainer,
    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    outlineVariant = OutlineGoldLight,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorCrimsonBg,
    onErrorContainer = ErrorCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = NavyPrimaryDark,
    onPrimary = OnNavyPrimaryDark,
    primaryContainer = NavyContainerDark,
    onPrimaryContainer = OnNavyContainerDark,
    secondary = GoldAccentDark,
    onSecondary = OnGoldDark,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = OnGoldContainerDark,
    tertiary = Color(0xFFA9C3E8),
    onTertiary = Color(0xFF0E2340),
    tertiaryContainer = Color(0xFF223756),
    onTertiaryContainer = Color(0xFFDDE9FA),
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark,
    outlineVariant = OutlineGoldDark,
    error = Color(0xFFFF8A80),
    onError = Color(0xFF490000),
    errorContainer = Color(0xFF691212),
    onErrorContainer = Color(0xFFFFDAD6)
)

val HireAdvocateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun HireAdvocateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    languageCode: String = "EN",
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val typography = remember(languageCode) { buildHireAdvocateTypography(languageCode) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = HireAdvocateShapes,
        content = content
    )
}
