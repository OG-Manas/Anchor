package com.anchor.focus.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

private val DeepCharcoalColorScheme = darkColorScheme(
    primary = MutedSageDark,
    onPrimary = OnMutedSageDark,
    primaryContainer = SageContainerDark,
    onPrimaryContainer = OnSageContainerDark,
    secondary = SoftStoneDark,
    onSecondary = OnSoftStoneDark,
    secondaryContainer = StoneContainerDark,
    onSecondaryContainer = OnStoneContainerDark,
    tertiary = SoftSlateGray,
    onTertiary = OnSoftSlateGray,
    background = CharcoalBackground,
    onBackground = TextPrimaryDark,
    surface = CharcoalSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = CharcoalBackground,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = CharcoalElevated,
    surfaceContainerHighest = CharcoalHighest,
    outline = CharcoalOutline,
    outlineVariant = CharcoalOutline,
    error = MutedCoral,
    onError = OnMutedCoral,
    errorContainer = CoralContainer,
    onErrorContainer = OnCoralContainer
)

private val WarmIvoryColorScheme = lightColorScheme(
    primary = MutedSageLight,
    onPrimary = OnMutedSageLight,
    primaryContainer = SageContainerLight,
    onPrimaryContainer = OnSageContainerLight,
    secondary = SoftStoneLight,
    onSecondary = OnSoftStoneLight,
    secondaryContainer = StoneContainerLight,
    onSecondaryContainer = OnStoneContainerLight,
    tertiary = SoftSlateGray,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = TextPrimaryLight,
    surface = IvorySurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = IvorySurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = IvorySurface,
    surfaceContainerLow = IvoryBackground,
    surfaceContainer = IvorySurface,
    surfaceContainerHigh = IvorySurfaceElevated,
    surfaceContainerHighest = IvoryHighest,
    outline = IvoryOutline,
    outlineVariant = IvoryOutline,
    error = MutedCoralLight,
    onError = OnMutedCoralLight,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

@Composable
fun AnchorTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DeepCharcoalColorScheme else WarmIvoryColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AnchorTypography,
        shapes = AnchorShapes,
        content = content
    )
}
