package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

private val LightColorScheme = lightColorScheme(
    primary = RoyalPurple,
    onPrimary = Color.White,
    primaryContainer = SoftLavender,
    onPrimaryContainer = RoyalIndigo,
    secondary = RoyalIndigo,
    onSecondary = Color.White,
    secondaryContainer = PaleIris,
    onSecondaryContainer = RoyalIndigo,
    tertiary = AccentTeal,
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF9FD),
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE7E5F2),
    surfaceContainerHighest = Color(0xFFDFDCEC),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = OverdueRose,
    onError = Color.White,
    errorContainer = OverdueRoseContainer,
    onErrorContainer = Color(0xFF881337),
)

private val DarkColorScheme = darkColorScheme(
    primary = VividViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF332675),
    onPrimaryContainer = SoftLavender,
    secondary = Color(0xFFA79CFF),
    onSecondary = DeepObsidian,
    secondaryContainer = ElevatedNight,
    onSecondaryContainer = DarkOnSurface,
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF042F2E),
    background = DeepObsidian,
    onBackground = DarkOnSurface,
    surface = TwilightSlate,
    onSurface = DarkOnSurface,
    surfaceVariant = ElevatedNight,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0B081E),
    surfaceContainerLow = Color(0xFF141030),
    surfaceContainer = TwilightSlate,
    surfaceContainerHigh = ElevatedNight,
    surfaceContainerHighest = Color(0xFF2B245A),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = OverdueRoseDarkContainer,
    onErrorContainer = Color(0xFFFFD6DD),
)

val InvoiceProShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun InvoiceProTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = InvoiceProShapes,
        content = content,
    )
}
