package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private enum class ConfettiShape { RECT, CIRCLE, DIAMOND }

private data class ConfettiParticle(
    val vx: Float,
    val vy: Float,
    val sizePx: Float,
    val color: Color,
    val rotationSpeed: Float,
    val startRotation: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val shape: ConfettiShape,
    val gravityScale: Float
)

val DEFAULT_CELEBRATION_COLORS = listOf(
    Color(0xFF10B981), // Emerald
    Color(0xFFF59E0B), // Gold
    Color(0xFFFDE68A), // Soft gold
    Color(0xFF34D399), // Mint
    Color(0xFF6366F1), // Indigo
    Color(0xFFF43F5E)  // Rose accent
)

/**
 * Physical confetti burst rendered on Compose Canvas.
 * Fires whenever [triggerKey] changes to a non-null value.
 */
@Composable
fun ConfettiBurstOverlay(
    triggerKey: Any?,
    modifier: Modifier = Modifier,
    colors: List<Color> = DEFAULT_CELEBRATION_COLORS,
    particleCount: Int = 68,
    originYFraction: Float = 0.34f,
    durationMs: Int = 2500
) {
    if (triggerKey == null) return

    val progress = remember(triggerKey) { Animatable(0f) }
    val particles = remember(triggerKey, colors, particleCount) {
        val rng = Random(triggerKey.hashCode())
        List(particleCount) {
            val angle = rng.nextDouble(-PI * 0.88, -PI * 0.12)
            val speed = rng.nextFloat() * 0.58f + 0.24f
            ConfettiParticle(
                vx = (cos(angle) * speed * 1.15f).toFloat(),
                vy = (sin(angle) * speed * 1.25f).toFloat(),
                sizePx = rng.nextFloat() * 11f + 7f,
                color = colors[rng.nextInt(colors.size)],
                rotationSpeed = (rng.nextFloat() - 0.5f) * 760f,
                startRotation = rng.nextFloat() * 360f,
                swayAmp = rng.nextFloat() * 0.04f + 0.01f,
                swayFreq = rng.nextFloat() * 5f + 2f,
                shape = ConfettiShape.entries[rng.nextInt(ConfettiShape.entries.size)],
                gravityScale = rng.nextFloat() * 0.45f + 0.8f
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
    }

    val t = progress.value
    if (t <= 0f || t >= 1f) return

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val originX = w * 0.5f
        val originY = h * originYFraction
        val alpha = when {
            t < 0.7f -> 1f
            else -> ((1f - t) / 0.3f).coerceIn(0f, 1f)
        }
        val elapsed = t * 2.2f // normalized seconds

        particles.forEach { p ->
            val drag = 1f - (t * 0.45f)
            val x = originX + (p.vx * w * elapsed * drag) + sin(elapsed * p.swayFreq) * p.swayAmp * w
            val y = originY + (p.vy * h * elapsed * drag) + (0.52f * p.gravityScale * h * elapsed * elapsed)
            if (y > h + 40f || x < -40f || x > w + 40f) return@forEach

            val angle = p.startRotation + p.rotationSpeed * elapsed
            val drawColor = p.color.copy(alpha = alpha)
            rotate(degrees = angle, pivot = Offset(x, y)) {
                when (p.shape) {
                    ConfettiShape.RECT -> {
                        drawRoundRect(
                            color = drawColor,
                            topLeft = Offset(x - p.sizePx, y - p.sizePx * 0.42f),
                            size = Size(p.sizePx * 2f, p.sizePx * 0.84f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                    ConfettiShape.CIRCLE -> {
                        drawCircle(
                            color = drawColor,
                            radius = p.sizePx * 0.55f,
                            center = Offset(x, y)
                        )
                    }
                    ConfettiShape.DIAMOND -> {
                        val half = p.sizePx * 0.85f
                        val path = Path().apply {
                            moveTo(x, y - half)
                            lineTo(x + half * 0.65f, y)
                            lineTo(x, y + half)
                            lineTo(x - half * 0.65f, y)
                            close()
                        }
                        drawPath(path = path, color = drawColor)
                    }
                }
            }
        }
    }
}

/**
 * Slowly rotating golden/rarity sunburst rays and radial halo behind rewards or victory avatars.
 */
@Composable
fun RadiantBurstAura(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    rayCount: Int = 12
) {
    if (!active) return
    val infinite = rememberInfiniteTransition(label = "radiant_aura")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_angle"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension / 2f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = 0.38f),
                    color.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = center,
                radius = maxR * pulse
            ),
            radius = maxR * pulse,
            center = center
        )

        rotate(degrees = angle, pivot = center) {
            val step = 360f / rayCount
            val rayLen = maxR * 0.96f
            val rayHalfWidth = maxR * 0.085f
            for (i in 0 until rayCount) {
                rotate(degrees = i * step, pivot = center) {
                    val path = Path().apply {
                        moveTo(center.x, center.y)
                        lineTo(center.x - rayHalfWidth, center.y - rayLen)
                        lineTo(center.x + rayHalfWidth, center.y - rayLen)
                        close()
                    }
                    drawPath(
                        path = path,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = 0.24f), Color.Transparent),
                            startY = center.y,
                            endY = center.y - rayLen
                        )
                    )
                }
            }
        }
    }
}

/**
 * Animates a crate or treasure chest across three states:
 * idle floating -> anticipatory shake while opening -> bouncy spring pop on reveal.
 */
@Composable
fun CrateAnimationContainer(
    isOpening: Boolean,
    isOpened: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "crate_motion")
    val idleFloat by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crate_float"
    )
    val shakeAngle by infinite.animateFloat(
        initialValue = -6.5f,
        targetValue = 6.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 90, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crate_shake"
    )
    val popScale = remember { Animatable(1f) }
    val popRotation = remember { Animatable(0f) }

    LaunchedEffect(isOpened) {
        if (isOpened) {
            popScale.snapTo(0.76f)
            popRotation.snapTo(-4f)
            popScale.animateTo(
                targetValue = 1.06f,
                animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium)
            )
            popRotation.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)
            )
        } else {
            popScale.snapTo(1f)
            popRotation.snapTo(0f)
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            when {
                isOpening -> {
                    rotationZ = shakeAngle
                    scaleX = 1.05f
                    scaleY = 1.05f
                    translationX = shakeAngle * 1.4f
                }
                isOpened -> {
                    scaleX = popScale.value
                    scaleY = popScale.value
                    rotationZ = popRotation.value
                }
                else -> {
                    translationY = idleFloat
                }
            }
        }
    ) {
        content()
    }
}

/**
 * Smoothly counts up from 0 to [target] for XP, coins, or score reveals.
 */
@Composable
fun CountUpText(
    target: Long,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = "",
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    durationMs: Int = 900
) {
    val anim = remember(target) { Animatable(0f) }
    LaunchedEffect(target) {
        anim.snapTo(0f)
        anim.animateTo(
            targetValue = target.toFloat(),
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
        )
    }
    Text(
        text = "$prefix${anim.value.toLong()}$suffix",
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight
    )
}

/**
 * Subtle staggered fade-and-rise reveal for cards and section headers.
 */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    delayStepMs: Int = 45,
    offsetYPx: Float = 26f,
    content: @Composable () -> Unit
) {
    val alpha = remember { Animatable(0f) }
    val translateY = remember { Animatable(offsetYPx) }

    LaunchedEffect(Unit) {
        val waitMs = (index * delayStepMs).coerceAtMost(360)
        if (waitMs > 0) delay(waitMs.toLong())
        alpha.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        val waitMs = (index * delayStepMs).coerceAtMost(360)
        if (waitMs > 0) delay(waitMs.toLong())
        translateY.animateTo(
            0f,
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = translateY.value
        }
    ) {
        content()
    }
}

/**
 * Bouncy spring pop-in for victory badges, trophies, and unlocked rarity chips.
 */
@Composable
fun VictoryPopIn(
    triggerKey: Any?,
    modifier: Modifier = Modifier,
    delayMs: Int = 0,
    content: @Composable () -> Unit
) {
    val scale = remember(triggerKey) { Animatable(0.55f) }
    val alpha = remember(triggerKey) { Animatable(0f) }

    LaunchedEffect(triggerKey) {
        if (delayMs > 0) delay(delayMs.toLong())
        alpha.animateTo(1f, tween(durationMillis = 200))
    }
    LaunchedEffect(triggerKey) {
        if (delayMs > 0) delay(delayMs.toLong())
        scale.animateTo(
            1f,
            spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium)
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            this.alpha = alpha.value
        }
    ) {
        content()
    }
}

/**
 * Subtle breathing accent border for ready rewards (Mystery Chest Ready, Winner Crate Ready).
 */
@Composable
fun Modifier.pulsingAccentBorder(
    active: Boolean,
    color: Color,
    cornerRadius: Dp = 22.dp,
    borderWidth: Dp = 2.dp
): Modifier {
    if (!active) return this
    val infinite = rememberInfiniteTransition(label = "pulse_border")
    val borderAlpha by infinite.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    return this.border(
        width = borderWidth,
        color = color.copy(alpha = borderAlpha),
        shape = RoundedCornerShape(cornerRadius)
    )
}
