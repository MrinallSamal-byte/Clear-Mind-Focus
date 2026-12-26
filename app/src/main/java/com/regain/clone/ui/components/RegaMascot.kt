package com.regain.clone.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.regain.clone.data.model.RegaMood
import com.regain.clone.ui.theme.RegainColors

/**
 * Custom animated vector mascot ("Rega") representing Regain's digital-wellbeing companion.
 * Supports 6 expressive moods: IDLE, FOCUSING, HAPPY, WARNING, SLEEPING, SHIELD.
 */
@Composable
fun RegaMascot(
    mood: RegaMood,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
) {
    val p = RegainColors.palette
    val transition = rememberInfiniteTransition(label = "rega")
    val bob by transition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "regaBob",
    )
    val glowAlpha by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "regaGlow",
    )

    val accent = when (mood) {
        RegaMood.WARNING -> p.danger
        RegaMood.SHIELD -> p.proGold
        RegaMood.SLEEPING -> p.secondary
        else -> p.primary
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f + bob * (h / 100f)

        // Ambient halo glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = glowAlpha), Color.Transparent),
                center = Offset(cx, cy),
                radius = w * 0.56f,
            ),
            radius = w * 0.56f,
            center = Offset(cx, cy),
        )

        // Strict Mode shield ring
        if (mood == RegaMood.SHIELD || mood == RegaMood.FOCUSING) {
            drawCircle(
                color = accent.copy(alpha = 0.55f),
                radius = w * 0.44f,
                center = Offset(cx, cy),
                style = Stroke(width = w * 0.032f, cap = StrokeCap.Round),
            )
        }

        // Owl/fox geometric ears
        val leftEar = Path().apply {
            moveTo(w * 0.24f, cy - h * 0.14f)
            lineTo(w * 0.30f, cy - h * 0.34f)
            lineTo(w * 0.42f, cy - h * 0.20f)
            close()
        }
        val rightEar = Path().apply {
            moveTo(w * 0.76f, cy - h * 0.14f)
            lineTo(w * 0.70f, cy - h * 0.34f)
            lineTo(w * 0.58f, cy - h * 0.20f)
            close()
        }
        drawPath(leftEar, color = accent)
        drawPath(rightEar, color = accent)

        // Body / head silhouette
        val bodyW = w * 0.60f
        val bodyH = h * 0.52f
        val bodyTopLeft = Offset(cx - bodyW / 2f, cy - bodyH / 2f + h * 0.04f)
        drawRoundRect(
            color = if (p.isLight) Color(0xFF20302A) else Color(0xFF15212E),
            topLeft = bodyTopLeft,
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(w * 0.26f, w * 0.26f),
        )
        drawRoundRect(
            color = accent,
            topLeft = bodyTopLeft,
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(w * 0.26f, w * 0.26f),
            style = Stroke(width = w * 0.03f),
        )

        // Inner belly sheen
        drawRoundRect(
            color = accent.copy(alpha = 0.14f),
            topLeft = Offset(cx - bodyW * 0.30f, cy + h * 0.06f),
            size = Size(bodyW * 0.60f, bodyH * 0.34f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
        )

        // Headphones when focusing
        if (mood == RegaMood.FOCUSING) {
            drawArc(
                color = p.secondary,
                startAngle = 190f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.34f, cy - h * 0.32f),
                size = Size(w * 0.68f, h * 0.52f),
                style = Stroke(width = w * 0.045f, cap = StrokeCap.Round),
            )
            drawRoundRect(
                color = p.secondary,
                topLeft = Offset(cx - w * 0.38f, cy - h * 0.06f),
                size = Size(w * 0.10f, h * 0.18f),
                cornerRadius = CornerRadius(8f, 8f),
            )
            drawRoundRect(
                color = p.secondary,
                topLeft = Offset(cx + w * 0.28f, cy - h * 0.06f),
                size = Size(w * 0.10f, h * 0.18f),
                cornerRadius = CornerRadius(8f, 8f),
            )
        }

        val eyeY = cy - h * 0.02f
        val leftEyeX = cx - w * 0.12f
        val rightEyeX = cx + w * 0.12f

        when (mood) {
            RegaMood.SLEEPING -> {
                drawLine(accent, Offset(leftEyeX - w * 0.06f, eyeY), Offset(leftEyeX + w * 0.06f, eyeY), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
                drawLine(accent, Offset(rightEyeX - w * 0.06f, eyeY), Offset(rightEyeX + w * 0.06f, eyeY), strokeWidth = w * 0.035f, cap = StrokeCap.Round)
            }
            RegaMood.HAPPY -> {
                drawArc(accent, 195f, 150f, false, Offset(leftEyeX - w * 0.06f, eyeY - h * 0.04f), Size(w * 0.12f, h * 0.10f), style = Stroke(w * 0.04f, cap = StrokeCap.Round))
                drawArc(accent, 195f, 150f, false, Offset(rightEyeX - w * 0.06f, eyeY - h * 0.04f), Size(w * 0.12f, h * 0.10f), style = Stroke(w * 0.04f, cap = StrokeCap.Round))
            }
            RegaMood.WARNING -> {
                drawCircle(accent, radius = w * 0.055f, center = Offset(leftEyeX, eyeY))
                drawCircle(accent, radius = w * 0.055f, center = Offset(rightEyeX, eyeY))
                drawLine(accent, Offset(leftEyeX - w * 0.07f, eyeY - h * 0.09f), Offset(leftEyeX + w * 0.06f, eyeY - h * 0.04f), strokeWidth = w * 0.04f, cap = StrokeCap.Round)
                drawLine(accent, Offset(rightEyeX + w * 0.07f, eyeY - h * 0.09f), Offset(rightEyeX - w * 0.06f, eyeY - h * 0.04f), strokeWidth = w * 0.04f, cap = StrokeCap.Round)
            }
            else -> {
                drawCircle(accent, radius = w * 0.058f, center = Offset(leftEyeX, eyeY))
                drawCircle(accent, radius = w * 0.058f, center = Offset(rightEyeX, eyeY))
                drawCircle(Color.White, radius = w * 0.020f, center = Offset(leftEyeX - w * 0.015f, eyeY - h * 0.018f))
                drawCircle(Color.White, radius = w * 0.020f, center = Offset(rightEyeX - w * 0.015f, eyeY - h * 0.018f))
            }
        }

        // Beak / smile triangle
        val beak = Path().apply {
            moveTo(cx - w * 0.055f, cy + h * 0.06f)
            lineTo(cx, cy + h * 0.14f)
            lineTo(cx + w * 0.055f, cy + h * 0.06f)
            close()
        }
        drawPath(beak, color = Color(0xFFFFB547))

        // Celebration sparkles
        if (mood == RegaMood.HAPPY) {
            drawCircle(p.proGold, radius = w * 0.03f, center = Offset(w * 0.16f, cy - h * 0.25f))
            drawCircle(p.secondary, radius = w * 0.024f, center = Offset(w * 0.85f, cy - h * 0.22f))
            drawCircle(p.primary, radius = w * 0.022f, center = Offset(w * 0.86f, cy + h * 0.14f))
        }
    }
}
