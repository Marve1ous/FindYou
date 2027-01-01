package com.example.hp.findyou.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Day = lightColorScheme(
    background = Color(0xFFFAF9F4),
    onBackground = Color(0xFF162F2C),
    surface = Color.White,
    onSurface = Color(0xFF162F2C),
    onSurfaceVariant = Color(0xFF435C57),
    outline = Color(0xFF657A76),
    primary = Color(0xFF006454),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F1E7),
    onPrimaryContainer = Color(0xFF004738),
    secondaryContainer = Color(0xFFDEECFF),
    onSecondaryContainer = Color(0xFF113F70),
    tertiaryContainer = Color(0xFFFFEDBF),
    onTertiaryContainer = Color(0xFF643C00),
    errorContainer = Color(0xFFFFE3D8),
    onErrorContainer = Color(0xFF81290F),
)

private val Night = darkColorScheme(
    background = Color(0xFF101C1A),
    onBackground = Color(0xFFF0FAF4),
    surface = Color(0xFF192924),
    onSurface = Color(0xFFF0FAF4),
    onSurfaceVariant = Color(0xFFBED1CA),
    outline = Color(0xFF94ADA4),
    primary = Color(0xFF84E5C6),
    onPrimary = Color(0xFF003529),
    primaryContainer = Color(0xFF15493C),
    onPrimaryContainer = Color(0xFFD5F1E7),
    secondaryContainer = Color(0xFF1F3E60),
    onSecondaryContainer = Color(0xFFDCEBFF),
    tertiaryContainer = Color(0xFF493715),
    onTertiaryContainer = Color(0xFFFFEDBF),
    errorContainer = Color(0xFF602D1B),
    onErrorContainer = Color(0xFFFFE3D8),
)

@Composable
fun FindYouTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Day, content = content)
}
