package com.example.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay

/**
 * Material 3 Expressive Motion physics & timing tokens.
 * Uses bouncy Spatial springs for movement/scale/shape morphs and critically-damped
 * Effects springs for color/alpha/glow transitions.
 */
object ExpressiveMotion {
    val SpatialFast: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.62f,
        stiffness = 780f
    )

    val SpatialDefault: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.70f,
        stiffness = 410f
    )

    val SpatialSlow: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.76f,
        stiffness = 220f
    )

    val SizeSpatialSpec: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.72f,
        stiffness = 380f
    )

    val OffsetSpatialSpec: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.72f,
        stiffness = 400f
    )

    val EffectsFast: FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1100f
    )

    val EffectsDefault: FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 560f
    )

    val EmphasizedEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    fun <T> emphasizedTween(durationMillis: Int = 340): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedEasing)
}

/**
 * Tactile spring press scale deferred to the Draw phase (graphicsLayer)
 * so pressing buttons/cards gives lively M3 Expressive bounce at 120fps without recomposition.
 */
fun Modifier.expressivePressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = ExpressiveMotion.SpatialFast,
        label = "expressivePressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Staggered M3 Expressive reveal for cards and sections, deferred strictly to graphicsLayer.
 */
fun Modifier.expressiveEntrance(
    index: Int = 0,
    initialScale: Float = 0.94f,
    offsetYFraction: Float = 0.07f
): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(index) {
        val delayMs = (index.coerceAtMost(8) * 42L)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = ExpressiveMotion.SpatialDefault
        )
    }
    graphicsLayer {
        val p = progress.value
        val clamped = p.coerceIn(0f, 1f)
        alpha = clamped
        val scale = initialScale + (1f - initialScale) * p
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(0.5f, 0.35f)
        translationY = (1f - p) * (size.height * offsetYFraction).coerceIn(0f, 52f)
    }
}

/**
 * Gentle GPU-deferred breathing scale pulse for active badges and hero indicators.
 */
fun Modifier.expressiveBreath(
    active: Boolean,
    minScale: Float = 0.97f,
    maxScale: Float = 1.05f,
    durationMillis: Int = 1100
): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "expressiveBreath")
    val pulse by transition.animateFloat(
        initialValue = minScale,
        targetValue = maxScale,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathScale"
    )
    val scale by animateFloatAsState(
        targetValue = if (active) pulse else 1f,
        animationSpec = ExpressiveMotion.SpatialFast,
        label = "breathActiveScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Gentle vertical float animation deferred to graphicsLayer for playful hero icons.
 */
fun Modifier.expressiveFloatBob(
    active: Boolean = true,
    amplitudeDp: Float = 3.5f,
    durationMillis: Int = 1800
): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "floatBob")
    val offsetNorm by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bobOffset"
    )
    graphicsLayer {
        translationY = if (active) offsetNorm * amplitudeDp * density else 0f
    }
}

/**
 * Smooth rolling numeric/status readout for Volume %, Booster dB, Bass %, Treble, and Limiter values.
 */
@Composable
fun ExpressiveRollingText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    maxLines: Int = 1
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            val enter = slideInVertically(
                animationSpec = tween(240, easing = ExpressiveMotion.EmphasizedEasing),
                initialOffsetY = { it / 3 }
            ) + fadeIn(tween(180)) + scaleIn(
                initialScale = 0.90f,
                animationSpec = ExpressiveMotion.SpatialFast
            )
            val exit = slideOutVertically(
                animationSpec = tween(160),
                targetOffsetY = { -it / 4 }
            ) + fadeOut(tween(130)) + scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(130)
            )
            ContentTransform(enter, exit, sizeTransform = null)
        },
        modifier = modifier,
        label = "expressiveRollingText"
    ) { targetText ->
        Text(
            text = targetText,
            color = color,
            style = style,
            fontWeight = fontWeight,
            maxLines = maxLines
        )
    }
}
