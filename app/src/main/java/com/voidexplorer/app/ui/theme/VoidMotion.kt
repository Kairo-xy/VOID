package com.voidexplorer.app.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloatAsState

/**
 * Disciplined motion tokens tuned for smooth 60/120fps on entry/mid-range hardware
 * with instant zero-duration fallbacks when Reduced Motion is enabled.
 */
object VoidMotion {
    fun <T> pillSpring(reducedMotion: Boolean): FiniteAnimationSpec<T> {
        return if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        }
    }

    fun <T> snapSpring(reducedMotion: Boolean): FiniteAnimationSpec<T> {
        return if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        }
    }

    fun tabFadeDuration(reducedMotion: Boolean): Int = if (reducedMotion) 0 else 200
    fun overlayDuration(reducedMotion: Boolean): Int = if (reducedMotion) 0 else 240
}

/**
 * Tactile press scale that executes inside the draw/graphicsLayer phase (lambda form)
 * so pressing a card/button skips composition and layout entirely.
 */
fun Modifier.voidPressScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val reduced = VoidThemeTokens.settings.reducedMotion
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduced) pressedScale else 1f,
        animationSpec = VoidMotion.snapSpring(reduced),
        label = "void_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = {
                    isPressed = true
                    try {
                        awaitRelease()
                    } finally {
                        isPressed = false
                    }
                }
            )
        }
}
