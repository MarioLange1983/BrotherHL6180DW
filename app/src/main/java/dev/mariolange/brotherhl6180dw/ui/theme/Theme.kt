package dev.mariolange.brotherhl6180dw.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Hardware-grounded color tokens inspired by the Brother HL-6180DW monochrome laser chassis,
 * uncoated office paper, recessed LCD console, and Brother industrial cobalt accent.
 *
 * Adapts automatically between dark (matte slate chassis) and light (uncoated A4 paper + toner ink)
 * appearances based on the Android system theme.
 */
@Immutable
data class BrotherColors(
    val chassis: Color,
    val panel: Color,
    val controlWell: Color,
    val bezel: Color,
    val paperInk: Color,
    val mutedSteel: Color,
    val cobalt: Color,
    val onAccent: Color,
    val cobaltMuted: Color,
    val ledReady: Color,
    val ledBusy: Color,
    val ledFault: Color
)

private val DarkBrotherColors = BrotherColors(
    chassis = Color(0xFF14171B),
    panel = Color(0xFF1D2228),
    controlWell = Color(0xFF101317),
    bezel = Color(0xFF2C333C),
    paperInk = Color(0xFFF2F1EC),
    mutedSteel = Color(0xFF949EA8),
    cobalt = Color(0xFF1E6FD9),
    onAccent = Color(0xFFF2F1EC),
    cobaltMuted = Color(0xFF18365C),
    ledReady = Color(0xFF27AE60),
    ledBusy = Color(0xFFE6A23C),
    ledFault = Color(0xFFE05252)
)

private val LightBrotherColors = BrotherColors(
    chassis = Color(0xFFF2F1EC),
    panel = Color(0xFFFFFFFF),
    controlWell = Color(0xFFE6E8E4),
    bezel = Color(0xFFCFD4DC),
    paperInk = Color(0xFF14181F),
    mutedSteel = Color(0xFF525C68),
    cobalt = Color(0xFF1459B8),
    onAccent = Color(0xFFFFFFFF),
    cobaltMuted = Color(0xFFDCE8FA),
    ledReady = Color(0xFF1E8E4E),
    ledBusy = Color(0xFFB8750A),
    ledFault = Color(0xFFC93636)
)

val LocalBrotherColors = staticCompositionLocalOf { DarkBrotherColors }

private val BrotherDarkColorScheme = darkColorScheme(
    primary = DarkBrotherColors.cobalt,
    onPrimary = DarkBrotherColors.onAccent,
    primaryContainer = DarkBrotherColors.cobaltMuted,
    onPrimaryContainer = DarkBrotherColors.paperInk,
    secondary = DarkBrotherColors.panel,
    onSecondary = DarkBrotherColors.paperInk,
    tertiary = DarkBrotherColors.cobalt,
    onTertiary = DarkBrotherColors.onAccent,
    background = DarkBrotherColors.chassis,
    onBackground = DarkBrotherColors.paperInk,
    surface = DarkBrotherColors.panel,
    onSurface = DarkBrotherColors.paperInk,
    surfaceVariant = DarkBrotherColors.controlWell,
    onSurfaceVariant = DarkBrotherColors.mutedSteel,
    outline = DarkBrotherColors.bezel,
    outlineVariant = DarkBrotherColors.bezel,
    error = DarkBrotherColors.ledFault,
    onError = DarkBrotherColors.onAccent
)

private val BrotherLightColorScheme = lightColorScheme(
    primary = LightBrotherColors.cobalt,
    onPrimary = LightBrotherColors.onAccent,
    primaryContainer = LightBrotherColors.cobaltMuted,
    onPrimaryContainer = LightBrotherColors.paperInk,
    secondary = LightBrotherColors.panel,
    onSecondary = LightBrotherColors.paperInk,
    tertiary = LightBrotherColors.cobalt,
    onTertiary = LightBrotherColors.onAccent,
    background = LightBrotherColors.chassis,
    onBackground = LightBrotherColors.paperInk,
    surface = LightBrotherColors.panel,
    onSurface = LightBrotherColors.paperInk,
    surfaceVariant = LightBrotherColors.controlWell,
    onSurfaceVariant = LightBrotherColors.mutedSteel,
    outline = LightBrotherColors.bezel,
    outlineVariant = LightBrotherColors.bezel,
    error = LightBrotherColors.ledFault,
    onError = LightBrotherColors.onAccent
)

/**
 * Application Material 3 theme following the Android system light/dark setting by default.
 */
@Composable
fun BrotherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkBrotherColors else LightBrotherColors
    val colorScheme = if (darkTheme) BrotherDarkColorScheme else BrotherLightColorScheme

    CompositionLocalProvider(LocalBrotherColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BrotherTypography,
            content = content
        )
    }
}
