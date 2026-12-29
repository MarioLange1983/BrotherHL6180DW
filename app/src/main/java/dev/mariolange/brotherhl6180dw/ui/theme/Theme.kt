package dev.mariolange.brotherhl6180dw.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Hardware-grounded color tokens inspired by the Brother HL-6180DW monochrome laser chassis,
 * uncoated office paper, recessed LCD console, and Brother industrial cobalt accent.
 */
@Immutable
data class BrotherColors(
    val chassis: Color = Color(0xFF14171B),
    val panel: Color = Color(0xFF1D2228),
    val controlWell: Color = Color(0xFF101317),
    val bezel: Color = Color(0xFF2C333C),
    val paperInk: Color = Color(0xFFF2F1EC),
    val mutedSteel: Color = Color(0xFF949EA8),
    val cobalt: Color = Color(0xFF1E6FD9),
    val cobaltMuted: Color = Color(0xFF18365C),
    val ledReady: Color = Color(0xFF27AE60),
    val ledBusy: Color = Color(0xFFE6A23C),
    val ledFault: Color = Color(0xFFE05252)
)

/** Convenience semantic aliases for printer status telemetry. */
object StatusColors {
    val Ready = Color(0xFF27AE60)
    val Busy = Color(0xFFE6A23C)
    val Fault = Color(0xFFE05252)
}

val LocalBrotherColors = staticCompositionLocalOf { BrotherColors() }

private val DefaultBrotherColors = BrotherColors()

private val BrotherDarkColorScheme = darkColorScheme(
    primary = DefaultBrotherColors.cobalt,
    onPrimary = DefaultBrotherColors.paperInk,
    primaryContainer = DefaultBrotherColors.cobaltMuted,
    onPrimaryContainer = DefaultBrotherColors.paperInk,
    secondary = DefaultBrotherColors.panel,
    onSecondary = DefaultBrotherColors.paperInk,
    tertiary = DefaultBrotherColors.cobalt,
    onTertiary = DefaultBrotherColors.paperInk,
    background = DefaultBrotherColors.chassis,
    onBackground = DefaultBrotherColors.paperInk,
    surface = DefaultBrotherColors.panel,
    onSurface = DefaultBrotherColors.paperInk,
    surfaceVariant = DefaultBrotherColors.controlWell,
    onSurfaceVariant = DefaultBrotherColors.mutedSteel,
    outline = DefaultBrotherColors.bezel,
    outlineVariant = DefaultBrotherColors.bezel,
    error = DefaultBrotherColors.ledFault,
    onError = DefaultBrotherColors.paperInk
)

/**
 * Application Material 3 dark theme providing both Material tokens and [LocalBrotherColors].
 */
@Composable
fun BrotherTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBrotherColors provides DefaultBrotherColors) {
        MaterialTheme(
            colorScheme = BrotherDarkColorScheme,
            typography = BrotherTypography,
            content = content
        )
    }
}
