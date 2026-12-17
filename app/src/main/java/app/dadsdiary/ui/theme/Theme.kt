package app.dadsdiary.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

/** Spy theme: dinner-jacket black with gold. All text pairs are well above 7:1 contrast. */
object Spy {
    val Black = Color(0xFF0E0F11)
    val Charcoal = Color(0xFF17181B)
    val Graphite = Color(0xFF222327)
    val Steel = Color(0xFF2E3035)
    val Gold = Color(0xFFD4AF37)
    val PaleGold = Color(0xFFF1D98A)
    val DeepGold = Color(0xFF3B321A)
    val Ivory = Color(0xFFF4F1EA)
    val Silver = Color(0xFFB9BCC2)
    val Signal = Color(0xFFC62828)  // "listening" red
    val Alert = Color(0xFFFF8A80)   // errors, readable on black

    // Bright mode, for reading outdoors: ivory paper with deep gold ink. Plain gold is too pale
    // to read on ivory, so text and buttons use a darker gold; the bright gold stays for fills.
    val Paper = Color(0xFFF6F2E7)
    val PaperShade = Color(0xFFEDE6D4)
    val PaperDeep = Color(0xFFE3DAC3)
    val Ink = Color(0xFF16171A)
    val InkSoft = Color(0xFF45474D)
    val DarkGold = Color(0xFF6B5000)
    val AlertInk = Color(0xFFB3261E)
}

/** The app's own text-size setting, for windows (dialogs) that don't inherit the scaled density. */
val LocalTextScale = staticCompositionLocalOf { 1f }

/** True in bright mode, for the few drawings that pick their own colours. */
val LocalBright = staticCompositionLocalOf { false }

private val darkColors = darkColorScheme(
    primary = Spy.Gold,
    onPrimary = Spy.Black,
    primaryContainer = Spy.DeepGold,
    onPrimaryContainer = Spy.PaleGold,
    secondary = Spy.PaleGold,
    onSecondary = Spy.Black,
    secondaryContainer = Spy.DeepGold,
    onSecondaryContainer = Spy.PaleGold,
    tertiary = Spy.Silver,
    background = Spy.Black,
    onBackground = Spy.Ivory,
    surface = Spy.Black,
    onSurface = Spy.Ivory,
    surfaceVariant = Spy.Graphite,
    onSurfaceVariant = Spy.Silver,
    surfaceContainerLowest = Spy.Black,
    surfaceContainerLow = Spy.Charcoal,
    surfaceContainer = Spy.Charcoal,
    surfaceContainerHigh = Spy.Graphite,
    surfaceContainerHighest = Spy.Steel,
    outline = Color(0xFF8C9097),
    outlineVariant = Color(0xFF3A3C42),
    error = Spy.Alert,
    onError = Spy.Black,
)

private val brightColors = lightColorScheme(
    primary = Spy.DarkGold,
    onPrimary = Color(0xFFFFF8E6),
    primaryContainer = Spy.PaleGold,
    onPrimaryContainer = Color(0xFF2A2000),
    secondary = Spy.DarkGold,
    onSecondary = Color(0xFFFFF8E6),
    secondaryContainer = Spy.PaleGold,
    onSecondaryContainer = Color(0xFF2A2000),
    tertiary = Spy.InkSoft,
    background = Spy.Paper,
    onBackground = Spy.Ink,
    surface = Spy.Paper,
    onSurface = Spy.Ink,
    surfaceVariant = Spy.PaperDeep,
    onSurfaceVariant = Spy.InkSoft,
    surfaceContainerLowest = Color(0xFFFFFDF8),
    surfaceContainerLow = Color(0xFFF1EBDD),
    surfaceContainer = Spy.PaperShade,
    surfaceContainerHigh = Spy.PaperDeep,
    surfaceContainerHighest = Color(0xFFD9CFB5),
    outline = Color(0xFF6F737A),
    outlineVariant = Color(0xFFCFC6B0),
    error = Spy.AlertInk,
    onError = Color.White,
)

// A size or two larger than Material's defaults, for easy reading; headings in a dressy serif.
// These are sp, so the phone's own font-size setting still scales them further.
private val base = Typography()
private val serif = FontFamily.Serif
private val typography = Typography(
    headlineMedium = base.headlineMedium.copy(fontSize = 32.sp, lineHeight = 40.sp, fontFamily = serif, fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp, fontFamily = serif, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontSize = 26.sp, lineHeight = 32.sp, fontFamily = serif, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontSize = 22.sp, lineHeight = 28.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 20.sp, lineHeight = 30.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 18.sp, lineHeight = 26.sp),
    labelLarge = base.labelLarge.copy(fontSize = 20.sp, lineHeight = 26.sp),
    labelMedium = base.labelMedium.copy(fontSize = 16.sp, lineHeight = 22.sp),
    labelSmall = base.labelSmall.copy(fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold),
)

/** [textScale] is the app's own text-size setting, on top of the phone's font size. */
@Composable
fun DiaryTheme(textScale: Float = 1f, bright: Boolean = false, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * textScale),
        LocalBright provides bright,
        LocalTextScale provides textScale,
    ) {
        MaterialTheme(colorScheme = if (bright) brightColors else darkColors, typography = typography, content = content)
    }
}
