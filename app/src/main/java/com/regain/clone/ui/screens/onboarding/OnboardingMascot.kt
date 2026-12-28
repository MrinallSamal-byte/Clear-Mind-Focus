package com.regain.clone.ui.screens.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.regain.clone.data.model.RegaMood
import com.regain.clone.ui.components.riseIn
import com.regain.clone.ui.components.RegaMascot
import com.regain.clone.ui.theme.RegainColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

private val AvatarSize = 64.dp
private const val RING_DOTS = 480
private const val TURN = 2f * PI.toFloat()

/**
 * The owl inside a shimmering ring of light. When [leaving] turns true the ring comes loose, and
 * both sweep up to where the avatar of [MascotQuestion] sits; then [onLeft] is called.
 */
@Composable
internal fun MascotIntro(title: String, leaving: Boolean, onLeft: () -> Unit) {
    val p = RegainColors.palette
    val finished by rememberUpdatedState(onLeft)
    val entry = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entry.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
    LaunchedEffect(leaving) {
        if (leaving) {
            exit.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
            finished()
        }
    }
    val clock = rememberInfiniteTransition(label = "ring").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(12_000, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer",
    )
    // Fixed per-dot randomness so the scatter looks organic but never jumps between frames.
    val noise = remember { Random(7).let { r -> FloatArray(RING_DOTS) { r.nextFloat() } } }
    val lights = remember { Quads(RING_DOTS * 2) }
    val painter = remember { DotPainter() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val ringSize = 280.dp
        val centreX = maxWidth / 2
        val centreY = maxHeight * 0.52f

        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = p.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = centreY - ringSize / 2 - 96.dp)
                .riseIn(0)
                .graphicsLayer { alpha = (1f - exit.value * 2f).coerceAtLeast(0f) },
        )

        Canvas(Modifier.fillMaxSize()) {
            val e = exit.value
            val grown = entry.value
            val loose = sin(e * PI.toFloat())
            val home = AvatarSize.toPx() / 2f
            val cx = centreX.toPx() + (home - centreX.toPx()) * e
            val cy = centreY.toPx() + (12.dp.toPx() + home - centreY.toPx()) * e
            val wide = ringSize.toPx() / 2f - 6.dp.toPx()
            val radius = wide + (home - wide) * e
            val lit = p.primary.toArgb() and 0xFFFFFF
            val sprite = if (p.isLight) Sprite.PLAIN else Sprite.GLOWING
            lights.clear()
            for (i in 0 until RING_DOTS) {
                val place = i / RING_DOTS.toFloat()
                // the ring is drawn round from the top as it appears
                val shown = ((grown * 1.25f - place) * 5f).coerceIn(0f, 1f)
                if (shown == 0f) continue
                val n = noise[i]
                val strand = (i % 3 - 1) * 2.2.dp.toPx() * sin(TURN * (place * 3f + clock.value * 2f))
                val wobble = sin(TURN * (clock.value * 4f + n)) * 0.9.dp.toPx()
                val scatter = loose * (n - 0.42f) * 74.dp.toPx() + (1f - shown) * 26.dp.toPx()
                // two glints chase each other round
                val chase = (place * 2f - clock.value * 6f).let { it - floor(it) }
                val glint = ((chase - 0.72f) / 0.28f).coerceAtLeast(0f)
                val angle = TURN * (place - 0.25f + e * 0.55f * (0.6f + 0.4f * n))
                val r = radius + (strand + wobble) * (1f - 0.7f * e) + scatter
                val x = cx + r * cos(angle)
                val y = cy + r * sin(angle)
                val alpha = shown * (0.42f + 0.28f * n + 0.30f * glint) * (1f - (e - 0.75f).coerceAtLeast(0f) * 4f)
                val ink = (alpha.coerceIn(0f, 1f) * 255f).toInt() shl 24 or lit
                if (loose > 0.05f) {
                    val back = angle - 0.30f * loose
                    lights.streak(x, y, cx + r * cos(back), cy + r * sin(back), 1.6.dp.toPx(), ink)
                }
                lights.dot(x, y, (1.05f + 0.75f * glint).dp.toPx() * (1f - e * 0.35f), sprite, ink)
            }
            painter.draw(drawContext.canvas.nativeCanvas, lights, additive = !p.isLight)
        }

        val owlSize = 132.dp
        Box(
            Modifier
                .size(owlSize)
                // Moved and scaled as a layer, so the flight never lays the owl out again.
                .graphicsLayer {
                    val e = exit.value
                    val s = (1f + (AvatarSize / owlSize - 1f) * e) * (0.86f + 0.14f * entry.value)
                    scaleX = s
                    scaleY = s
                    val home = AvatarSize.toPx() / 2f
                    translationX = centreX.toPx() + (home - centreX.toPx()) * e - size.width / 2f
                    translationY = centreY.toPx() + (12.dp.toPx() + home - centreY.toPx()) * e - size.height / 2f
                    alpha = (entry.value * 2.5f).coerceAtMost(1f)
                }
                .clip(CircleShape)
                .border(1.dp, p.surfaceBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            RegaMascot(mood = RegaMood.IDLE, size = owlSize * 0.82f)
        }
    }
}

/** The owl asks each question in a speech bubble that types itself out. */
@Composable
internal fun MascotQuestion(
    question: String,
    modifier: Modifier = Modifier,
    mood: RegaMood = RegaMood.IDLE,
) {
    val p = RegainColors.palette
    var typed by remember(question) { mutableIntStateOf(0) }
    LaunchedEffect(question) {
        delay(250L)
        while (typed < question.length) {
            typed++
            delay(28L)
        }
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(AvatarSize)
                .clip(CircleShape)
                .border(1.dp, p.surfaceBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            RegaMascot(mood = mood, size = AvatarSize * 0.82f)
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp))
                .background(p.surface)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                // Screen readers get the whole question at once, not letter by letter.
                .clearAndSetSemantics { contentDescription = question },
        ) {
            // The untyped tail is drawn invisible so the bubble never resizes while typing.
            Text(
                buildAnnotatedString {
                    append(question.take(typed))
                    withStyle(SpanStyle(color = Color.Transparent)) { append(question.drop(typed)) }
                },
                style = MaterialTheme.typography.titleLarge,
                color = p.textPrimary,
            )
        }
    }
}
