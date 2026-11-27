package dev.orbit.launcher.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import dev.orbit.launcher.data.FontStyle
import dev.orbit.launcher.data.IconLoader
import dev.orbit.launcher.data.LauncherSettings
import dev.orbit.launcher.data.ThemeMode

val LocalLauncherSettings = staticCompositionLocalOf { LauncherSettings() }
val LocalIconLoader = staticCompositionLocalOf<IconLoader?> { null }
val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun isDark(settings: LauncherSettings): Boolean = when (settings.themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun OrbitTheme(settings: LauncherSettings, content: @Composable () -> Unit) {
    val dark = isDark(settings)
    val context = LocalContext.current
    val scheme = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        accentScheme(Color(settings.accentColor), dark)
    }
    val family = when (settings.fontStyle) {
        FontStyle.SYSTEM -> FontFamily.Default
        FontStyle.SANS -> FontFamily.SansSerif
        FontStyle.SERIF -> FontFamily.Serif
        FontStyle.MONOSPACE -> FontFamily.Monospace
        FontStyle.CURSIVE -> FontFamily.Cursive
    }
    CompositionLocalProvider(
        LocalLauncherSettings provides settings,
        LocalDarkTheme provides dark,
    ) {
        MaterialTheme(colorScheme = scheme, typography = Typography().withFamily(family), content = content)
    }
}

private fun accentScheme(accent: Color, dark: Boolean) = if (dark) {
    val primary = lerp(accent, Color.White, 0.35f)
    darkColorScheme(
        primary = primary,
        onPrimary = lerp(accent, Color.Black, 0.7f),
        primaryContainer = lerp(accent, Color.Black, 0.55f),
        onPrimaryContainer = lerp(accent, Color.White, 0.8f),
        secondary = lerp(primary, Color.Gray, 0.3f),
        secondaryContainer = lerp(accent, Color.Black, 0.65f),
        onSecondaryContainer = lerp(accent, Color.White, 0.85f),
        tertiary = primary,
        surface = lerp(Color(0xFF121318), accent, 0.04f),
        background = lerp(Color(0xFF121318), accent, 0.04f),
        surfaceContainer = lerp(Color(0xFF1D1E24), accent, 0.08f),
        surfaceContainerHigh = lerp(Color(0xFF26272E), accent, 0.10f),
        surfaceContainerHighest = lerp(Color(0xFF30313A), accent, 0.12f),
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = lerp(accent, Color.White, 0.8f),
        onPrimaryContainer = lerp(accent, Color.Black, 0.6f),
        secondary = lerp(accent, Color.Gray, 0.35f),
        secondaryContainer = lerp(accent, Color.White, 0.85f),
        onSecondaryContainer = lerp(accent, Color.Black, 0.65f),
        tertiary = accent,
        surface = lerp(Color(0xFFFBFCFF), accent, 0.02f),
        background = lerp(Color(0xFFFBFCFF), accent, 0.02f),
        surfaceContainer = lerp(Color(0xFFF0F1F6), accent, 0.05f),
        surfaceContainerHigh = lerp(Color(0xFFEAEBF1), accent, 0.07f),
        surfaceContainerHighest = lerp(Color(0xFFE4E5EC), accent, 0.09f),
    )
}

private fun Typography.withFamily(f: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = f),
    displayMedium = displayMedium.copy(fontFamily = f),
    displaySmall = displaySmall.copy(fontFamily = f),
    headlineLarge = headlineLarge.copy(fontFamily = f),
    headlineMedium = headlineMedium.copy(fontFamily = f),
    headlineSmall = headlineSmall.copy(fontFamily = f),
    titleLarge = titleLarge.copy(fontFamily = f),
    titleMedium = titleMedium.copy(fontFamily = f),
    titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f),
    bodyMedium = bodyMedium.copy(fontFamily = f),
    bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f),
    labelMedium = labelMedium.copy(fontFamily = f),
    labelSmall = labelSmall.copy(fontFamily = f),
)
