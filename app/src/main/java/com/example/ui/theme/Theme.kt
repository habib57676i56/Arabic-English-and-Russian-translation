package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CinemaDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = MidnightNavy,
    primaryContainer = CyanMuted,
    onPrimaryContainer = IceWhite,
    secondary = WarmAmber,
    onSecondary = MidnightNavy,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = WarmAmber,
    tertiary = EmeraldReady,
    onTertiary = MidnightNavy,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = IceWhite,
    error = RoseError,
    onError = MidnightNavy,
    errorContainer = RoseContainer,
    onErrorContainer = RoseError,
    background = MidnightNavy,
    onBackground = IceWhite,
    surface = DeepSlate,
    onSurface = IceWhite,
    surfaceVariant = CardNavy,
    onSurfaceVariant = SoftSilver,
    surfaceContainer = CardNavy,
    surfaceContainerHigh = ElevatedNavy,
    outline = BorderNavy,
    outlineVariant = ElevatedNavy
)

private val ColorCyanSoft = androidx.compose.ui.graphics.Color(0xFFCFFAFE)
private val ColorAmberSoft = androidx.compose.ui.graphics.Color(0xFFFEF3C7)

private val StudioLightColorScheme = lightColorScheme(
    primary = DeepCyan,
    onPrimary = StudioWhite,
    primaryContainer = ColorCyanSoft,
    onPrimaryContainer = InkDark,
    secondary = DeepAmber,
    onSecondary = StudioWhite,
    secondaryContainer = ColorAmberSoft,
    onSecondaryContainer = InkDark,
    tertiary = EmeraldReady,
    onTertiary = StudioWhite,
    background = StudioPaper,
    onBackground = InkDark,
    surface = StudioWhite,
    onSurface = InkDark,
    surfaceVariant = StudioSurfaceAlt,
    onSurfaceVariant = InkMuted,
    outline = StudioSurfaceAlt
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OsamaTranslateTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CinemaDarkColorScheme else StudioLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
