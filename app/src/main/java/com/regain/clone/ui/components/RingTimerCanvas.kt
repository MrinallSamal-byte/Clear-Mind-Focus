package com.regain.clone.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.regain.clone.ui.theme.RegainColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Flagship Regain radial chronometer: multi-layer atmospheric halo, precision concentric
 * tick ring, gradient sweep arc, luminous comet head, and deep inner glass dial.
 */
@Composable
fun RingTimerCanvas(
    progress: Float,
    isRunning: Boolean,
    isStrict: Boolean,
    isBreak: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 286.dp,
    centerContent: @Composable () -> Unit,
) {
    val p = RegainColors.palette
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "ringProgress",
    )

    val inf = rememberInfiniteTransition(label = "timerPulse")
    val pulse by inf.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    val accent = when {
        isBreak -> p.secondary
        isStrict -> p.proGold
        else -> p.primary
    }
    val secondaryAccent = when {
        isBreak -> p.primary
        isStrict -> Color(0xFFFF8C42)
        else -> p.secondary
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val outerRadius = minOf(w, h) * 0.445f
            val innerDotRadius = minOf(w, h) * 0.378f
            val dialRadius = minOf(w, h) * 0.342f

            // Multi-layer breathing halo
            val haloAlpha = if (isRunning) 0.24f * pulse else 0.11f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = haloAlpha), secondaryAccent.copy(alpha = haloAlpha * 0.35f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = minOf(w, h) * 0.50f * (if (isRunning) pulse else 1f),
                ),
                radius = minOf(w, h) * 0.50f,
                center = Offset(cx, cy),
            )

            // Inner frosted glass dial with subtle rim
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (p.isLight) Color.White else p.surfaceElevated.copy(alpha = 0.92f),
                        if (p.isLight) p.surface else p.surface.copy(alpha = 0.95f),
                    ),
                    center = Offset(cx, cy - dialRadius * 0.25f),
                    radius = dialRadius * 1.25f,
                ),
                radius = dialRadius,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = if (p.isLight) p.surfaceBorder else Color.White.copy(alpha = 0.08f),
                radius = dialRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx()),
            )

            // Subtle outer recessed track
            drawArc(
                color = if (p.isLight) Color(0x18000000) else Color.White.copy(alpha = 0.08f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(cx - outerRadius, cy - outerRadius),
                size = Size(outerRadius * 2f, outerRadius * 2f),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
            )

            // Luminous outer glow under progress arc
            val sweep = animatedProgress * 360f
            if (sweep > 0.5f) {
                drawArc(
                    color = accent.copy(alpha = 0.22f),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(cx - outerRadius, cy - outerRadius),
                    size = Size(outerRadius * 2f, outerRadius * 2f),
                    style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(accent.copy(alpha = 0.55f), accent, secondaryAccent, accent),
                        center = Offset(cx, cy),
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(cx - outerRadius, cy - outerRadius),
                    size = Size(outerRadius * 2f, outerRadius * 2f),
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // 60 chronometer radial dots
            val dotCount = 60
            val litDots = (animatedProgress * dotCount).toInt()
            for (i in 0 until dotCount) {
                val angleRad = ((-90.0 + i * (360.0 / dotCount)) * PI / 180.0)
                val x = cx + cos(angleRad).toFloat() * innerDotRadius
                val y = cy + sin(angleRad).toFloat() * innerDotRadius
                val isLit = i <= litDots && animatedProgress > 0f
                val isMajor = i % 5 == 0
                drawCircle(
                    color = if (isLit) accent.copy(alpha = if (isMajor) 1f else 0.7f)
                    else (if (p.isLight) Color(0x28000000) else Color.White.copy(alpha = if (isMajor) 0.24f else 0.10f)),
                    radius = if (isMajor) 2.8.dp.toPx() else 1.5.dp.toPx(),
                    center = Offset(x, y),
                )
            }

            // Comet head dot
            val headRad = ((-90.0 + sweep) * PI / 180.0)
            val hx = cx + cos(headRad).toFloat() * outerRadius
            val hy = cy + sin(headRad).toFloat() * outerRadius
            drawCircle(color = accent.copy(alpha = 0.36f), radius = 12.dp.toPx(), center = Offset(hx, hy))
            drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = Offset(hx, hy))
            drawCircle(color = accent, radius = 3.2.dp.toPx(), center = Offset(hx, hy))
        }

        centerContent()
    }
}
