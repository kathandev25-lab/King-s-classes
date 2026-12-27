package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.DailyActivity
import com.example.data.DateUtils
import com.example.data.GameCatalog

/**
 * Dynamic multi-layer RPG learner avatar drawn with crisp Compose Canvas vectors.
 */
@Composable
fun QuestAvatar(
    skinId: String = "skin_warm",
    hairId: String = "hair_scout",
    outfitId: String = "outfit_emerald",
    accessoryId: String = "acc_none",
    backgroundId: String = "bg_twilight",
    gender: String = "BOY",
    size: Dp = 64.dp,
    borderColor: Color = MaterialTheme.colorScheme.primary,
    borderWidth: Dp = 2.dp,
    modifier: Modifier = Modifier
) {
    val skin = GameCatalog.cosmeticById(skinId)
    val hair = GameCatalog.cosmeticById(hairId)
    val outfit = GameCatalog.cosmeticById(outfitId)
    val bg = GameCatalog.cosmeticById(backgroundId)
    val isGirl = gender.equals("GIRL", ignoreCase = true)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(borderWidth, borderColor, CircleShape)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f

            // 1. Background gradient + sparkle dots
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(bg.primaryHex), Color(bg.accentHex)),
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
            )
            drawCircle(Color.White.copy(alpha = 0.25f), radius = w * 0.028f, center = Offset(w * 0.22f, h * 0.22f))
            drawCircle(Color.White.copy(alpha = 0.18f), radius = w * 0.018f, center = Offset(w * 0.79f, h * 0.19f))
            drawCircle(Color.White.copy(alpha = 0.15f), radius = w * 0.022f, center = Offset(w * 0.82f, h * 0.56f))

            // 2. Back hair layer (all GIRL styles get flowing hair; long BOY styles keep existing back layer)
            if (isGirl) {
                val longBack = Path().apply {
                    moveTo(cx - w * 0.23f, h * 0.34f)
                    quadraticTo(cx - w * 0.30f, h * 0.62f, cx - w * 0.26f, h * 0.80f)
                    quadraticTo(cx, h * 0.86f, cx + w * 0.26f, h * 0.80f)
                    quadraticTo(cx + w * 0.30f, h * 0.62f, cx + w * 0.23f, h * 0.34f)
                    close()
                }
                drawPath(longBack, Color(hair.primaryHex))
            } else if (hairId in setOf("hair_scholar", "hair_sage", "hair_astral", "hair_royal_gold", "hair_obsidian", "hair_phoenix", "hair_void_star")) {
                drawRoundRect(
                    color = Color(hair.primaryHex),
                    topLeft = Offset(cx - w * 0.24f, h * 0.26f),
                    size = Size(w * 0.48f, h * 0.36f),
                    cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
                )
            }

            // 3. Outfit / Cloak shoulders
            val shoulderInset = if (isGirl) 0.13f else 0.10f
            val cloakPath = Path().apply {
                moveTo(w * shoulderInset, h)
                quadraticTo(cx, h * 0.56f, w * (1f - shoulderInset), h)
                close()
            }
            drawPath(cloakPath, Color(outfit.primaryHex))
            // Outfit collar / gold clasp trim
            drawLine(
                color = Color(outfit.accentHex),
                start = Offset(cx - w * 0.15f, h * 0.73f),
                end = Offset(cx, h * 0.85f),
                strokeWidth = w * 0.045f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(outfit.accentHex),
                start = Offset(cx + w * 0.15f, h * 0.73f),
                end = Offset(cx, h * 0.85f),
                strokeWidth = w * 0.045f,
                cap = StrokeCap.Round
            )
            drawCircle(Color(outfit.accentHex), radius = w * 0.045f, center = Offset(cx, h * 0.85f))

            // 4. Optional scarf accessory over collar
            if (accessoryId == "acc_scarf") {
                drawRoundRect(
                    color = Color(0xFFF97316),
                    topLeft = Offset(cx - w * 0.20f, h * 0.67f),
                    size = Size(w * 0.40f, h * 0.095f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                )
                drawRoundRect(
                    color = Color(0xFFEA580C),
                    topLeft = Offset(cx + w * 0.05f, h * 0.72f),
                    size = Size(w * 0.09f, h * 0.20f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                )
            }

            // 5. Neck & Face
            drawRect(
                color = Color(skin.accentHex),
                topLeft = Offset(cx - w * 0.075f, h * 0.59f),
                size = Size(w * 0.15f, h * 0.12f)
            )
            // Ears
            drawCircle(Color(skin.primaryHex), radius = w * 0.052f, center = Offset(cx - w * 0.195f, h * 0.47f))
            drawCircle(Color(skin.primaryHex), radius = w * 0.052f, center = Offset(cx + w * 0.195f, h * 0.47f))
            if (isGirl) {
                // Delicate pearl/gold stud earrings
                drawCircle(Color(0xFFFDE68A), radius = w * 0.017f, center = Offset(cx - w * 0.205f, h * 0.505f))
                drawCircle(Color(0xFFFDE68A), radius = w * 0.017f, center = Offset(cx + w * 0.205f, h * 0.505f))
            }
            // Head
            drawCircle(Color(skin.primaryHex), radius = w * 0.20f, center = Offset(cx, h * 0.46f))
            // Cheeks
            val blushAlpha = if (isGirl) 0.36f else 0.24f
            drawCircle(Color(0xFFFF6B8A).copy(alpha = blushAlpha), radius = w * 0.042f, center = Offset(cx - w * 0.11f, h * 0.52f))
            drawCircle(Color(0xFFFF6B8A).copy(alpha = blushAlpha), radius = w * 0.042f, center = Offset(cx + w * 0.11f, h * 0.52f))

            // 6. Eyes, Eyelashes (girl) & Smile
            val eyeColor = Color(0xFF1A1D2B)
            if (isGirl) {
                val lashW = w * 0.014f
                drawLine(eyeColor, Offset(cx - w * 0.095f, h * 0.440f), Offset(cx - w * 0.118f, h * 0.426f), strokeWidth = lashW, cap = StrokeCap.Round)
                drawLine(eyeColor, Offset(cx - w * 0.082f, h * 0.432f), Offset(cx - w * 0.098f, h * 0.417f), strokeWidth = lashW, cap = StrokeCap.Round)
                drawLine(eyeColor, Offset(cx + w * 0.095f, h * 0.440f), Offset(cx + w * 0.118f, h * 0.426f), strokeWidth = lashW, cap = StrokeCap.Round)
                drawLine(eyeColor, Offset(cx + w * 0.082f, h * 0.432f), Offset(cx + w * 0.098f, h * 0.417f), strokeWidth = lashW, cap = StrokeCap.Round)
            }
            drawCircle(eyeColor, radius = w * 0.025f, center = Offset(cx - w * 0.075f, h * 0.455f))
            drawCircle(eyeColor, radius = w * 0.025f, center = Offset(cx + w * 0.075f, h * 0.455f))
            drawCircle(Color.White, radius = w * 0.009f, center = Offset(cx - w * 0.068f, h * 0.448f))
            drawCircle(Color.White, radius = w * 0.009f, center = Offset(cx + w * 0.082f, h * 0.448f))
            val smile = Path().apply {
                moveTo(cx - w * 0.06f, h * 0.54f)
                quadraticTo(cx, h * 0.59f, cx + w * 0.06f, h * 0.54f)
            }
            drawPath(smile, if (isGirl) Color(0xFFB44C62) else Color(0xFF6B3A2E), style = Stroke(width = w * 0.022f, cap = StrokeCap.Round))

            // 7. Hair crown, side locks (girl) & bangs
            val hairTop = if (isGirl) {
                Path().apply {
                    moveTo(cx - w * 0.22f, h * 0.48f)
                    quadraticTo(cx - w * 0.24f, h * 0.21f, cx, h * 0.21f)
                    quadraticTo(cx + w * 0.24f, h * 0.21f, cx + w * 0.22f, h * 0.48f)
                    quadraticTo(cx + w * 0.14f, h * 0.34f, cx + w * 0.02f, h * 0.35f)
                    quadraticTo(cx - w * 0.10f, h * 0.32f, cx - w * 0.22f, h * 0.48f)
                    close()
                }
            } else {
                Path().apply {
                    moveTo(cx - w * 0.21f, h * 0.44f)
                    quadraticTo(cx - w * 0.23f, h * 0.22f, cx, h * 0.22f)
                    quadraticTo(cx + w * 0.23f, h * 0.22f, cx + w * 0.21f, h * 0.44f)
                    quadraticTo(cx + w * 0.10f, h * 0.34f, cx, h * 0.36f)
                    quadraticTo(cx - w * 0.11f, h * 0.34f, cx - w * 0.21f, h * 0.44f)
                    close()
                }
            }
            drawPath(hairTop, Color(hair.primaryHex))
            // Soft side framing strands for girl avatar
            if (isGirl) {
                drawRoundRect(
                    color = Color(hair.primaryHex),
                    topLeft = Offset(cx - w * 0.235f, h * 0.42f),
                    size = Size(w * 0.068f, h * 0.26f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                )
                drawRoundRect(
                    color = Color(hair.primaryHex),
                    topLeft = Offset(cx + w * 0.167f, h * 0.42f),
                    size = Size(w * 0.068f, h * 0.26f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                )
                // Small bow accent when no bulky hat/crown covers the side
                if (accessoryId in setOf("acc_none", "acc_glasses", "acc_scarf")) {
                    val bowColor = Color(outfit.accentHex)
                    val bowCenter = Offset(cx - w * 0.15f, h * 0.29f)
                    val leftLoop = Path().apply {
                        moveTo(bowCenter.x, bowCenter.y)
                        lineTo(bowCenter.x - w * 0.065f, bowCenter.y - w * 0.035f)
                        lineTo(bowCenter.x - w * 0.060f, bowCenter.y + w * 0.032f)
                        close()
                    }
                    val rightLoop = Path().apply {
                        moveTo(bowCenter.x, bowCenter.y)
                        lineTo(bowCenter.x + w * 0.060f, bowCenter.y - w * 0.032f)
                        lineTo(bowCenter.x + w * 0.055f, bowCenter.y + w * 0.035f)
                        close()
                    }
                    drawPath(leftLoop, bowColor)
                    drawPath(rightLoop, bowColor)
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = w * 0.015f, center = bowCenter)
                }
            }
            // Highlight arc
            drawArc(
                color = Color(hair.accentHex).copy(alpha = 0.55f),
                startAngle = 210f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.15f, h * 0.26f),
                size = Size(w * 0.30f, h * 0.14f),
                style = Stroke(width = w * 0.022f, cap = StrokeCap.Round)
            )

            // 8. Front Accessories
            when (accessoryId) {
                "acc_glasses" -> {
                    val frame = Color(0xFFF59E0B)
                    val sw = w * 0.022f
                    drawCircle(frame, radius = w * 0.056f, center = Offset(cx - w * 0.075f, h * 0.455f), style = Stroke(sw))
                    drawCircle(frame, radius = w * 0.056f, center = Offset(cx + w * 0.075f, h * 0.455f), style = Stroke(sw))
                    drawLine(frame, Offset(cx - w * 0.02f, h * 0.455f), Offset(cx + w * 0.02f, h * 0.455f), strokeWidth = sw)
                }
                "acc_hat" -> {
                    drawRoundRect(
                        color = Color(0xFF312E81),
                        topLeft = Offset(cx - w * 0.30f, h * 0.27f),
                        size = Size(w * 0.60f, h * 0.065f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )
                    val cone = Path().apply {
                        moveTo(cx - w * 0.18f, h * 0.28f)
                        lineTo(cx + w * 0.04f, h * 0.04f)
                        lineTo(cx + w * 0.18f, h * 0.28f)
                        close()
                    }
                    drawPath(cone, Color(0xFF312E81))
                    drawRect(Color(0xFFFBBF24), topLeft = Offset(cx - w * 0.16f, h * 0.24f), size = Size(w * 0.32f, h * 0.035f))
                }
                "acc_laurel" -> {
                    drawArc(
                        color = Color(0xFFFBBF24),
                        startAngle = 195f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(cx - w * 0.22f, h * 0.24f),
                        size = Size(w * 0.44f, h * 0.20f),
                        style = Stroke(width = w * 0.038f, cap = StrokeCap.Round)
                    )
                }
                "acc_crown" -> {
                    val crown = Path().apply {
                        moveTo(cx - w * 0.16f, h * 0.27f)
                        lineTo(cx - w * 0.19f, h * 0.12f)
                        lineTo(cx - w * 0.07f, h * 0.20f)
                        lineTo(cx, h * 0.08f)
                        lineTo(cx + w * 0.07f, h * 0.20f)
                        lineTo(cx + w * 0.19f, h * 0.12f)
                        lineTo(cx + w * 0.16f, h * 0.27f)
                        close()
                    }
                    drawPath(crown, Color(0xFFFBBF24))
                    drawCircle(Color(0xFF10B981), radius = w * 0.025f, center = Offset(cx, h * 0.22f))
                }
                "acc_halo" -> {
                    drawOval(
                        color = Color(0xFFFDE047),
                        topLeft = Offset(cx - w * 0.22f, h * 0.07f),
                        size = Size(w * 0.44f, h * 0.09f),
                        style = Stroke(width = w * 0.032f)
                    )
                    drawOval(
                        color = Color.White.copy(alpha = 0.7f),
                        topLeft = Offset(cx - w * 0.20f, h * 0.08f),
                        size = Size(w * 0.40f, h * 0.07f),
                        style = Stroke(width = w * 0.012f)
                    )
                }
                "acc_diamond_crown" -> {
                    val crown = Path().apply {
                        moveTo(cx - w * 0.18f, h * 0.27f)
                        lineTo(cx - w * 0.21f, h * 0.10f)
                        lineTo(cx - w * 0.08f, h * 0.19f)
                        lineTo(cx, h * 0.05f)
                        lineTo(cx + w * 0.08f, h * 0.19f)
                        lineTo(cx + w * 0.21f, h * 0.10f)
                        lineTo(cx + w * 0.18f, h * 0.27f)
                        close()
                    }
                    drawPath(crown, Color(0xFFE0F2FE))
                    drawPath(crown, Color(0xFF38BDF8), style = Stroke(width = w * 0.02f))
                    drawCircle(Color(0xFF38BDF8), radius = w * 0.028f, center = Offset(cx, h * 0.20f))
                    drawCircle(Color(0xFF0EA5E9), radius = w * 0.016f, center = Offset(cx - w * 0.11f, h * 0.23f))
                    drawCircle(Color(0xFF0EA5E9), radius = w * 0.016f, center = Offset(cx + w * 0.11f, h * 0.23f))
                }
                "acc_kings_diadem" -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x88FBBF24), Color.Transparent),
                            center = Offset(cx, h * 0.16f),
                            radius = w * 0.28f
                        ),
                        radius = w * 0.28f,
                        center = Offset(cx, h * 0.16f)
                    )
                    val diadem = Path().apply {
                        moveTo(cx - w * 0.20f, h * 0.28f)
                        lineTo(cx - w * 0.23f, h * 0.11f)
                        lineTo(cx - w * 0.11f, h * 0.19f)
                        lineTo(cx, h * 0.04f)
                        lineTo(cx + w * 0.11f, h * 0.19f)
                        lineTo(cx + w * 0.23f, h * 0.11f)
                        lineTo(cx + w * 0.20f, h * 0.28f)
                        close()
                    }
                    drawPath(diadem, Color(0xFFF59E0B))
                    drawPath(diadem, Color(0xFFFEF08A), style = Stroke(width = w * 0.016f))
                    drawCircle(Color(0xFFEF4444), radius = w * 0.032f, center = Offset(cx, h * 0.20f))
                    drawCircle(Color(0xFFFEF08A), radius = w * 0.018f, center = Offset(cx, h * 0.05f))
                    drawCircle(Color(0xFF38BDF8), radius = w * 0.018f, center = Offset(cx - w * 0.12f, h * 0.23f))
                    drawCircle(Color(0xFF38BDF8), radius = w * 0.018f, center = Offset(cx + w * 0.12f, h * 0.23f))
                }
                "acc_wings_aureole" -> {
                    val leftWing = Path().apply {
                        moveTo(cx - w * 0.20f, h * 0.15f)
                        quadraticTo(cx - w * 0.36f, h * 0.05f, cx - w * 0.39f, h * 0.20f)
                        quadraticTo(cx - w * 0.29f, h * 0.22f, cx - w * 0.20f, h * 0.19f)
                        close()
                    }
                    val rightWing = Path().apply {
                        moveTo(cx + w * 0.20f, h * 0.15f)
                        quadraticTo(cx + w * 0.36f, h * 0.05f, cx + w * 0.39f, h * 0.20f)
                        quadraticTo(cx + w * 0.29f, h * 0.22f, cx + w * 0.20f, h * 0.19f)
                        close()
                    }
                    drawPath(leftWing, Color(0xFFFDE047))
                    drawPath(rightWing, Color(0xFFFDE047))
                    drawPath(leftWing, Color(0xFFF59E0B), style = Stroke(width = w * 0.014f))
                    drawPath(rightWing, Color(0xFFF59E0B), style = Stroke(width = w * 0.014f))
                    drawOval(
                        color = Color(0xFFF59E0B),
                        topLeft = Offset(cx - w * 0.22f, h * 0.06f),
                        size = Size(w * 0.44f, h * 0.09f),
                        style = Stroke(width = w * 0.030f)
                    )
                    drawOval(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset(cx - w * 0.20f, h * 0.07f),
                        size = Size(w * 0.40f, h * 0.07f),
                        style = Stroke(width = w * 0.012f)
                    )
                }
                "acc_celestial_visor" -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x9938BDF8), Color.Transparent),
                            center = Offset(cx, h * 0.14f),
                            radius = w * 0.30f
                        ),
                        radius = w * 0.30f,
                        center = Offset(cx, h * 0.14f)
                    )
                    val starCrown = Path().apply {
                        moveTo(cx - w * 0.21f, h * 0.28f)
                        lineTo(cx - w * 0.26f, h * 0.12f)
                        lineTo(cx - w * 0.12f, h * 0.20f)
                        lineTo(cx - w * 0.07f, h * 0.06f)
                        lineTo(cx, h * 0.16f)
                        lineTo(cx + w * 0.07f, h * 0.06f)
                        lineTo(cx + w * 0.12f, h * 0.20f)
                        lineTo(cx + w * 0.26f, h * 0.12f)
                        lineTo(cx + w * 0.21f, h * 0.28f)
                        close()
                    }
                    drawPath(starCrown, Color(0xFFE0F2FE))
                    drawPath(starCrown, Color(0xFF38BDF8), style = Stroke(width = w * 0.018f))
                    drawCircle(Color(0xFF0EA5E9), radius = w * 0.026f, center = Offset(cx, h * 0.22f))
                    drawCircle(Color.White, radius = w * 0.014f, center = Offset(cx - w * 0.07f, h * 0.06f))
                    drawCircle(Color.White, radius = w * 0.014f, center = Offset(cx + w * 0.07f, h * 0.06f))
                }
            }
        }
    }
}

@Composable
fun StatPill(
    icon: ImageVector,
    value: String,
    tint: Color,
    containerColor: Color = tint.copy(alpha = 0.14f),
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun AnimatedXpBar(
    current: Long,
    target: Long,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    fillColors: List<Color> = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
) {
    val raw = if (target <= 0L) 0f else (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = raw,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "xp_bar"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor)
    ) {
        if (animated > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .height(height)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(fillColors))
            )
        }
    }
}

@Composable
fun WeeklyActivityChart(
    activityList: List<DailyActivity>,
    modifier: Modifier = Modifier
) {
    val last7 = (6 downTo 0).map { daysAgo ->
        val key = DateUtils.dateKeyDaysAgo(daysAgo)
        val found = activityList.firstOrNull { it.dateKey == key }
        Triple(DateUtils.shortDayLabel(key), found?.xpEarned ?: 0L, daysAgo == 0)
    }
    val maxXp = maxOf(50L, last7.maxOfOrNull { it.second } ?: 50L)
    val primaryColor = MaterialTheme.colorScheme.primary
    val todayColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(112.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            last7.forEach { (dayLabel, xp, isToday) ->
                val ratio = (xp.toFloat() / maxXp.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (xp > 0L) {
                        Text(
                            text = "$xp",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) todayColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height(72.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(trackColor),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (ratio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((72f * maxOf(0.10f, ratio)).dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isToday) todayColor else primaryColor)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = dayLabel.take(1),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun AccuracyRing(
    accuracyPercent: Int,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val sweep by animateFloatAsState(
        targetValue = (accuracyPercent.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = tween(700),
        label = "accuracy_ring"
    )
    val track = MaterialTheme.colorScheme.surfaceVariant
    val active = MaterialTheme.colorScheme.primary
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 9.dp.toPx()
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = active,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "$accuracyPercent%",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
