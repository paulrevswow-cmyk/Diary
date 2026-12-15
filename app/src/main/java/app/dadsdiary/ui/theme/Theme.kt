package app.dadsdiary.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

private val Blue = Color(0xFF1F5F8B)

private val colors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E6F5),
    onPrimaryContainer = Color(0xFF0B2B42),
    background = Color.White,
    surface = Color.White,
    onBackground = Color(0xFF111111),
    onSurface = Color(0xFF111111),
)

// Everything a size or two larger than Material's defaults, for easy reading.
// These are sp, so the phone's own font-size setting still scales them further.
private val base = Typography()
private val typography = Typography(
    headlineMedium = base.headlineMedium.copy(fontSize = 32.sp, lineHeight = 40.sp),
    titleLarge = base.titleLarge.copy(fontSize = 26.sp, lineHeight = 32.sp),
    titleMedium = base.titleMedium.copy(fontSize = 22.sp, lineHeight = 28.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 20.sp, lineHeight = 30.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 18.sp, lineHeight = 26.sp),
    labelLarge = base.labelLarge.copy(fontSize = 20.sp, lineHeight = 26.sp),
    labelMedium = base.labelMedium.copy(fontSize = 16.sp, lineHeight = 22.sp),
)

/** [textScale] is the app's own text-size setting, on top of the phone's font size. */
@Composable
fun DiaryTheme(textScale: Float = 1f, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * textScale)) {
        MaterialTheme(colorScheme = colors, typography = typography, content = content)
    }
}
