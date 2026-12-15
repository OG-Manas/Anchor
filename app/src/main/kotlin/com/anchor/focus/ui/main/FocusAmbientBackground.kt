package com.anchor.focus.ui.main

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
internal fun FocusAmbientBackground(
    progress: Float,
    isPaused: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.background
    val targetTint = when {
        isPaused -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        progress >= 0.75f -> primary.copy(alpha = 0.14f)
        progress >= 0.35f -> primary.copy(alpha = 0.09f)
        else -> primary.copy(alpha = 0.05f)
    }
    val animatedTint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 700),
        label = "focusAmbientTint"
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(animatedTint, surface, surface)
                )
            ),
        content = content
    )
}
