package com.mdhaarishussain.findyourshot

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Material 3, always dark so that the scene is the brightest thing on the screen, with one warm colour that only ever means "the photo". */
val Marker = Color(0xFFFFC145)
private val Night = Color(0xFF11120F)

private val colours = darkColorScheme(
    primary = Marker, onPrimary = Color(0xFF2A1D00), primaryContainer = Color(0xFF4A3600), onPrimaryContainer = Color(0xFFFFDF9E),
    secondary = Color(0xFFD3D1C4), onSecondary = Color(0xFF2B2B22), secondaryContainer = Color(0xFF2E2F29), onSecondaryContainer = Color(0xFFEDEBDF),
    background = Night, onBackground = Color(0xFFEDEBE3), surface = Night, onSurface = Color(0xFFEDEBE3), onSurfaceVariant = Color(0xFFB9B7AC),
    surfaceVariant = Color(0xFF2E2F29), surfaceContainerLowest = Color(0xFF0B0C0A), surfaceContainerLow = Color(0xFF191A16), surfaceContainer = Color(0xFF1E1F1B), surfaceContainerHigh = Color(0xFF282923), surfaceContainerHighest = Color(0xFF33342E),
    outline = Color(0xFF8B8A80), outlineVariant = Color(0xFF3E3F38), error = Color(0xFFFFB4A8), inverseSurface = Color(0xFF33342E), inverseOnSurface = Color(0xFFEDEBE3), inversePrimary = Marker,
)

private val type = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-.5).sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-.2).sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun FindYourShotTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colours, typography = type, shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(22.dp)), content = content)
