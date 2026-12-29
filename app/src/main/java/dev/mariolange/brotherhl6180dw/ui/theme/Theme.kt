package dev.mariolange.brotherhl6180dw.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Semantic accent colors for printer telemetry indicators.
 */
object StatusColors {
    val Ready = Color(0xFF2ECC71)
    val Busy = Color(0xFFF1C40F)
}

private val BrotherDarkColorScheme = darkColorScheme(
    primary = Color(0xFF2C3E50),
    secondary = Color(0xFF34495E),
    tertiary = Color(0xFF1ABC9C),
    background = Color(0xFF17202A),
    surface = Color(0xFF1C2833),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFFEBEDEF),
    onSurface = Color(0xFFEBEDEF)
)

/**
 * Application Material 3 dark theme used across the settings UI.
 */
@Composable
fun BrotherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BrotherDarkColorScheme,
        content = content
    )
}
