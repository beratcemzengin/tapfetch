package app.tapfetch.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Her iki temada aynı kalan marka renkleri: logo ve ana kart. */
object Brand {
    val Cobalt = Color(0xFF2B4BFF)
    val Mint = Color(0xFF35E0A1)
    val Ink = Color(0xFF10131C)
}

private val LightColors = lightColorScheme(
    primary = Brand.Cobalt,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDFE4FF),
    onPrimaryContainer = Color(0xFF0A1C80),
    secondaryContainer = Color(0xFFDFE4FF),
    onSecondaryContainer = Color(0xFF0A1C80),
    tertiary = Color(0xFF007A52),
    background = Color(0xFFF3F5FA),
    onBackground = Brand.Ink,
    surface = Color(0xFFF3F5FA),
    onSurface = Brand.Ink,
    onSurfaceVariant = Color(0xFF555C70),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceVariant = Color(0xFFE3E7F1),
    outline = Color(0xFF7A8196),
    outlineVariant = Color(0xFFD3D8E5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA3B2FF),
    onPrimary = Color(0xFF0A1C80),
    primaryContainer = Color(0xFF243069),
    onPrimaryContainer = Color(0xFFDFE4FF),
    secondaryContainer = Color(0xFF243069),
    onSecondaryContainer = Color(0xFFDFE4FF),
    tertiary = Brand.Mint,
    background = Color(0xFF0D1018),
    onBackground = Color(0xFFE9ECF5),
    surface = Color(0xFF0D1018),
    onSurface = Color(0xFFE9ECF5),
    onSurfaceVariant = Color(0xFFA5ACC0),
    surfaceContainer = Color(0xFF181C28),
    surfaceContainerHigh = Color(0xFF202534),
    surfaceVariant = Color(0xFF2A3042),
    outline = Color(0xFF7A8196),
    outlineVariant = Color(0xFF30374A),
)

private val TapFetchTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 34.sp,
            lineHeight = 38.sp,
            letterSpacing = (-1).sp,
        ),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val TapFetchShapes = Shapes(
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TapFetchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = TapFetchTypography,
        shapes = TapFetchShapes,
        content = content,
    )
}
