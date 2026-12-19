package com.rus07.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rus07.app.data.ThemeMode

// Windows-phone crisp blue tile palette — refined with high-contrast surface hierarchy
// and semantic colors for quiz/progress states in both Light and Dark themes.
val RusBlue = Color(0xFF0078D7)
val RusDarkBlue = Color(0xFF003B73)
val RusBrightBlue = Color(0xFF33A3FF)
val RusTealAccent = Color(0xFF008272)
val RusSuccessLight = Color(0xFF1E7E34)
val RusSuccessDark = Color(0xFF4CAF50)
val RusErrorLight = Color(0xFFC62828)
val RusErrorDark = Color(0xFFEF5350)
val RusAmber = Color(0xFFD97706)
val RusViolet = Color(0xFF5B3EA8)
val RusRoyalGold = Color(0xFFB45309)

private val Ink = Color(0xFF0F2537)
private val LightBackground = Color(0xFFF1F6FB)
private val DarkBackground = Color(0xFF061524)

private val LightColors = lightColorScheme(
    primary = RusBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC7E4FF),
    onPrimaryContainer = Color(0xFF002E59),
    secondary = RusDarkBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9ECFC),
    onSecondaryContainer = Color(0xFF002D54),
    tertiary = Color(0xFF0B5AA0),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD0E7FB),
    onTertiaryContainer = Color(0xFF06325C),
    background = LightBackground,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE3EEF8),
    onSurfaceVariant = Color(0xFF3F5C75),
    outline = Color(0xFFB5CBE0),
    outlineVariant = Color(0xFFD6E5F2)
)

private val DarkColors = darkColorScheme(
    primary = RusBrightBlue,
    onPrimary = Color(0xFF002644),
    primaryContainer = Color(0xFF004885),
    onPrimaryContainer = Color(0xFFD8EEFF),
    secondary = Color(0xFF7CC2FF),
    onSecondary = Color(0xFF002D4F),
    secondaryContainer = Color(0xFF103F68),
    onSecondaryContainer = Color(0xFFD8EEFF),
    tertiary = Color(0xFF5EB3FF),
    onTertiary = Color(0xFF002E52),
    tertiaryContainer = Color(0xFF0D4475),
    onTertiaryContainer = Color(0xFFD6ECFF),
    background = DarkBackground,
    onBackground = Color(0xFFE8F3FF),
    surface = Color(0xFF0D2339),
    onSurface = Color(0xFFE8F3FF),
    surfaceVariant = Color(0xFF173552),
    onSurfaceVariant = Color(0xFFB5D3EC),
    outline = Color(0xFF3B5F80),
    outlineVariant = Color(0xFF204263)
)

val Rus07Typography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Immutable
data class RusSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val error: Color,
    val onError: Color
)

private val LightSemanticColors = RusSemanticColors(
    success = RusSuccessLight,
    onSuccess = Color.White,
    error = RusErrorLight,
    onError = Color.White
)

private val DarkSemanticColors = RusSemanticColors(
    success = RusSuccessDark,
    onSuccess = Color(0xFF042207),
    error = RusErrorDark,
    onError = Color(0xFF2C0606)
)

val LocalRusColors = staticCompositionLocalOf { LightSemanticColors }

object RusColors {
    val success: Color @Composable get() = LocalRusColors.current.success
    val onSuccess: Color @Composable get() = LocalRusColors.current.onSuccess
    val error: Color @Composable get() = LocalRusColors.current.error
    val onError: Color @Composable get() = LocalRusColors.current.onError
}

@Composable
fun shouldUseDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun Rus07Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalRusColors provides semanticColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = Rus07Typography,
            content = content
        )
    }
}
