package com.regain.clone.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.regain.clone.ui.theme.RegainColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class RadarTarget(val icon: ImageVector, val color: Color, val angle: Float, val distance: Float)

/** Generic distraction categories. Angles are clockwise degrees from 3 o'clock. */
private val radarTargets = listOf(
    RadarTarget(Icons.Rounded.ChatBubble, Color(0xFFE9B949), 232f, 0.52f),
    RadarTarget(Icons.Rounded.PlayArrow, Color(0xFFE5635F), 348f, 0.78f),
    RadarTarget(Icons.Rounded.PhotoCamera, Color(0xFFC769B8), 182f, 0.77f),
    RadarTarget(Icons.Rounded.SportsEsports, Color(0xFF6E8FE8), 122f, 0.78f),
    RadarTarget(Icons.Rounded.Movie, Color(0xFF9C86DE), 298f, 0.80f),
    RadarTarget(Icons.Rounded.ShoppingBag, Color(0xFFE88E57), 48f, 0.56f),
)

/**
 * A rotating beam that "blocks" each distraction as it passes: the chip greys out, gets
 * struck through and fades, then pops back before the beam comes round again.
 */
@Composable
fun BlockingRadar(
    modifier: Modifier = Modifier,
    size: Dp = 300.dp,
    center: @Composable () -> Unit,
) {
    val p = RegainColors.palette
    val transition = rememberInfiniteTransition(label = "radar")
    // Two revolutions per cycle so a blocked chip has time to disappear and return.
    val sweep = transition.animateFloat(
        initialValue = 0f,
        targetValue = 720f,
        animationSpec = infiniteRepeatable(tween(6800, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep",
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Spacer(
            Modifier.fillMaxSize().drawWithCache {
                val radius = this.size.minDimension / 2f
                val middle = Offset(this.size.width / 2f, this.size.height / 2f)
                val dish = Brush.radialGradient(0f to p.surfaceElevated, 0.62f to p.surface, 1f to lerp(p.surface, p.background, 0.55f), center = middle, radius = radius)
                // The sweep gradient ends at the beam, so the tail trails behind it.
                val tail = Brush.sweepGradient(0.62f to Color.Transparent, 0.86f to p.primary.copy(alpha = 0.09f), 1f to p.primary.copy(alpha = 0.42f), center = middle)
                val beam = Brush.horizontalGradient(listOf(p.primary.copy(alpha = 0.15f), p.primary), startX = middle.x, endX = middle.x + radius)
                val halo = Brush.radialGradient(listOf(p.primary.copy(alpha = 0.20f), Color.Transparent), center = middle, radius = radius * 0.42f)
                val hair = 1.dp.toPx()
                onDrawBehind {
                    val now = sweep.value
                    drawCircle(dish, radius, middle)
                    for (ring in 1..4) drawCircle(p.surfaceBorder, radius * ring / 4f - hair / 2f, middle, style = Stroke(hair))
                    // two rings widening from the middle, a revolution apart
                    for (k in 0..1) {
                        val t = ((now + k * 180f) % 360f) / 360f
                        drawCircle(p.primary, radius * (0.16f + 0.84f * t), middle, alpha = 0.22f * (1f - t) * (1f - t), style = Stroke(1.5f.dp.toPx()))
                    }
                    drawCircle(halo, radius * 0.42f, middle, alpha = 0.7f + 0.3f * sin(now * 4f * PI.toFloat() / 180f))
                    // ticks round the rim light up as the beam goes by
                    for (tick in 0 until 72) {
                        val behind = (now - tick * 5f + 720f) % 360f
                        val lit = (1f - behind / 70f).coerceAtLeast(0f)
                        val a = tick * 5f * PI.toFloat() / 180f
                        val long = if (tick % 6 == 0) 7.dp.toPx() else 4.dp.toPx()
                        val outer = radius - 3.dp.toPx()
                        drawLine(
                            if (lit > 0f) lerp(p.surfaceBorder, p.primary, lit) else p.surfaceBorder,
                            Offset(middle.x + outer * cos(a), middle.y + outer * sin(a)),
                            Offset(middle.x + (outer - long) * cos(a), middle.y + (outer - long) * sin(a)),
                            strokeWidth = hair * (1f + lit),
                        )
                    }
                    rotate(now % 360f, middle) {
                        drawCircle(tail, radius, middle)
                        val end = Offset(middle.x + radius, middle.y)
                        drawLine(beam, middle, end, 6.dp.toPx(), StrokeCap.Round, alpha = 0.22f)
                        drawLine(beam, middle, end, 1.5.dp.toPx(), StrokeCap.Round)
                    }
                }
            },
        )

        radarTargets.forEach { target ->
            val radians = target.angle * PI / 180.0
            val reach = size / 2 * target.distance
            RadarChip(
                target = target,
                // Degrees of travel since the beam last crossed this chip.
                since = { (sweep.value - target.angle + 720f) % 720f },
                modifier = Modifier.offset(
                    x = reach * cos(radians).toFloat(),
                    y = reach * sin(radians).toFloat(),
                ),
            )
        }

        center()
    }
}

@Composable
private fun RadarChip(target: RadarTarget, since: () -> Float, modifier: Modifier) {
    val p = RegainColors.palette
    Box(
        modifier = modifier
            .size(40.dp)
            // Read the angle in the draw phase so the chips don't recompose every frame.
            .graphicsLayer {
                val s = since()
                val scale = when {
                    s < 360f -> 1f
                    s < 480f -> 0f
                    s < 560f -> overshoot((s - 480f) / 80f)
                    else -> 1f
                }
                // a short recoil as the beam strikes
                val jolt = if (s < 34f) sin(s / 34f * PI.toFloat()) else 0f
                scaleX = scale * (1f + 0.16f * jolt)
                scaleY = scale * (1f + 0.16f * jolt)
                rotationZ = if (s < 60f) 9f * sin(s * 0.42f) * (1f - s / 60f) else 0f
                alpha = when {
                    s < 180f -> 1f
                    s < 360f -> 1f - (s - 180f) / 180f
                    s < 480f -> 0f
                    else -> 1f
                }
            }
            .drawWithContent {
                val s = since()
                val blocked = if (s < 360f) (s / 24f).coerceAtMost(1f) else 0f
                val r = this.size.minDimension / 2f
                drawCircle(lerp(target.color, p.surfaceElevated, blocked))
                drawContent()
                if (blocked > 0f) {
                    val d = r * 0.55f * blocked
                    drawLine(
                        color = p.textSecondary,
                        start = Offset(r - d, r - d),
                        end = Offset(r + d, r + d),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                if (s < 90f) {
                    val t = s / 90f
                    drawCircle(
                        color = p.primary.copy(alpha = 0.6f * (1f - t)),
                        radius = r * (1f + t),
                        style = Stroke(1.dp.toPx()),
                    )
                }
                if (s < 46f) {
                    // sparks fly off where it is struck
                    val t = s / 46f
                    for (k in 0 until 8) {
                        val a = (k + 0.4f) * PI.toFloat() / 4f
                        val from = r * (1.08f + 0.75f * t)
                        val to = from + r * 0.34f * (1f - t)
                        drawLine(
                            p.primary, Offset(r + from * cos(a), r + from * sin(a)), Offset(r + to * cos(a), r + to * sin(a)),
                            strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round, alpha = 1f - t,
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(target.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/** Ease-out with a small overshoot for the pop-in. */
private fun overshoot(t: Float): Float {
    val x = t - 1f
    return 1f + x * x * (2.7f * x + 1.7f)
}
