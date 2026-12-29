package com.saferqr.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SafeGreen = Color(0xFF10B981)
val CautionAmber = Color(0xFFF59E0B)
val DangerRed = Color(0xFFEF4444)
val TrackerPurple = Color(0xFFA78BFA)

private val SaferQrDarkColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF06202E),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF042F22),
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFFA78BFA),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    error = DangerRed,
    onError = Color(0xFFFFFFFF),
)

@Composable
fun SaferQrTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SaferQrDarkColorScheme,
        content = content,
    )
}
