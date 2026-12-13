package com.anchor.focus.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val ObsidianDarkColorScheme = darkColorScheme(
    primary = SageTeal,
    onPrimary = OnSageTeal,
    primaryContainer = SageContainer,
    onPrimaryContainer = OnSageContainer,
    secondary = WarmAmber,
    onSecondary = OnWarmAmber,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = CalmBlueGray,
    onTertiary = OnCalmBlueGray,
    background = ObsidianBackground,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = ElevatedSlate,
    surfaceContainerHighest = HighestSlate,
    outline = SubtleOutline,
    outlineVariant = SubtleOutline,
    error = MutedCoral,
    onError = OnMutedCoral,
    errorContainer = CoralContainer,
    onErrorContainer = OnCoralContainer
)

private val CalmLightColorScheme = lightColorScheme(
    primary = SageTealLight,
    onPrimary = OnSageTealLight,
    primaryContainer = SageContainerLight,
    onPrimaryContainer = OnSageContainerLight,
    secondary = WarmAmberLight,
    onSecondary = OnWarmAmberLight,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = CalmBlueGray,
    onTertiary = Color.White,
    background = PaperBackground,
    onBackground = TextPrimaryLight,
    surface = PaperSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = PaperSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperBackground,
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperSurfaceElevated,
    surfaceContainerHighest = Color(0xFFD8DEE4),
    outline = PaperOutline,
    outlineVariant = PaperOutline,
    error = MutedCoralLight,
    onError = OnMutedCoralLight,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

@Composable
fun AnchorTheme(
    darkTheme: Boolean = true, // Dark-first by design for low-dopamine focus
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ObsidianDarkColorScheme else CalmLightColorScheme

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
