package com.anchor.focus.ui.main

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

@Composable
internal fun rememberAnimatedXp(totalXp: Int): Int {
    val reducedMotion = rememberReducedMotion()
    val animatedXp by animateIntAsState(
        targetValue = totalXp,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 650,
            easing = FastOutSlowInEasing
        ),
        label = "meXpCountUp"
    )
    return animatedXp
}

@Composable
internal fun rememberLevelPulseScale(currentLevel: Int): Float {
    val reducedMotion = rememberReducedMotion()
    var lastSeenLevel by remember { mutableIntStateOf(currentLevel) }
    var pulsing by remember { mutableStateOf(false) }

    LaunchedEffect(currentLevel) {
        if (currentLevel > lastSeenLevel && !reducedMotion) {
            pulsing = true
            delay(900L)
            pulsing = false
        }
        lastSeenLevel = currentLevel
    }

    val scale by animateFloatAsState(
        targetValue = if (pulsing) 1.04f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 450, easing = FastOutSlowInEasing),
        label = "levelPulseScale"
    )
    return scale
}
