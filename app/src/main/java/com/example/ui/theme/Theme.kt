package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class AppSemanticColors(
    val isDark: Boolean,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val gold: Color,
    val goldBright: Color,
    val goldBg: Color,
    val onGoldBg: Color,
    val goldBorder: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val success: Color,
    val successBg: Color,
    val escrow: Color,
    val escrowBg: Color,
    val warning: Color,
    val warningBg: Color,
    val error: Color,
    val errorBg: Color,
    val info: Color,
    val infoBg: Color,
    val teal: Color,
    val tealBg: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color
)

private val LightSemanticColors = AppSemanticColors(
    isDark = false,
    heroStart = HeroGradientStart,
    heroMid = HeroGradientMid,
    heroEnd = HeroGradientEnd,
    onHero = Color(0xFFFFFDF8),
    onHeroMuted = Color(0xFFD6DFED),
    gold = GoldAccent,
    goldBright = GoldBright,
    goldBg = GoldContainer,
    onGoldBg = OnGoldContainer,
    goldBorder = OutlineGoldLight,
    cardSurface = SurfaceWhite,
    cardElevated = SurfaceElevatedLight,
    cardBorder = OutlineLight,
    success = VerifiedGreen,
    successBg = VerifiedGreenBg,
    escrow = EscrowEmerald,
    escrowBg = EscrowEmeraldBg,
    warning = WarningAmber,
    warningBg = WarningAmberBg,
    error = ErrorCrimson,
    errorBg = ErrorCrimsonBg,
    info = InfoBlue,
    infoBg = InfoBlueBg,
    teal = IntegrityTeal,
    tealBg = IntegrityTealBg,
    shimmerBase = Color(0xFFECE5D7),
    shimmerHighlight = Color(0xFFFBF8F1)
)

private val DarkSemanticColors = AppSemanticColors(
    isDark = true,
    heroStart = Color(0xFF13294E),
    heroMid = Color(0xFF0B1933),
    heroEnd = Color(0xFF060E1F),
    onHero = Color(0xFFF7F4EC),
    onHeroMuted = Color(0xFFBAC8DD),
    gold = GoldAccentDark,
    goldBright = Color(0xFFF3CF7A),
    goldBg = GoldContainerDark,
    onGoldBg = OnGoldContainerDark,
    goldBorder = OutlineGoldDark,
    cardSurface = SurfaceDark,
    cardElevated = SurfaceElevatedDark,
    cardBorder = OutlineDark,
    success = VerifiedGreenDarkFg,
    successBg = VerifiedGreenDarkBg,
    escrow = EscrowEmeraldDarkFg,
    escrowBg = EscrowEmeraldDarkBg,
    warning = WarningAmberDarkFg,
    warningBg = WarningAmberDarkBg,
    error = ErrorCrimsonDarkFg,
    errorBg = ErrorCrimsonDarkBg,
    info = InfoBlueDarkFg,
    infoBg = InfoBlueDarkBg,
    teal = IntegrityTealDarkFg,
    tealBg = IntegrityTealDarkBg,
    shimmerBase = Color(0xFF16253C),
    shimmerHighlight = Color(0xFF223656)
)

@Immutable
object AppSpacing {
    val xxs: Dp = 4.dp
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 20.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
}

@Immutable
object AppRadius {
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 14.dp
    val lg: Dp = 18.dp
    val xl: Dp = 22.dp
    val pill: Dp = 50.dp
}

val LocalAppSemanticColors = staticCompositionLocalOf { LightSemanticColors }

val MaterialTheme.appColors: AppSemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalAppSemanticColors.current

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
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HireAdvocateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    languageCode: String = "EN",
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val typography = remember(languageCode) { buildHireAdvocateTypography(languageCode) }

    CompositionLocalProvider(LocalAppSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = HireAdvocateShapes,
            content = content
        )
    }
}
