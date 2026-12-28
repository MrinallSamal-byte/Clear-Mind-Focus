package com.regain.clone.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Clock text whose changed digits roll into place; pass a tabular-figure style. */
@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        // Keyed from the right so a digit keeps its place when the text grows.
        text.forEachIndexed { i, char ->
            key(text.length - i) {
                AnimatedContent(
                    targetState = char,
                    transitionSpec = {
                        (slideInVertically(tween(280)) { -it / 2 } + fadeIn(tween(280))) togetherWith
                            (slideOutVertically(tween(280)) { it / 2 } + fadeOut(tween(200)))
                    },
                    label = "digit",
                ) { shown -> Text(shown.toString(), style = style, color = color) }
            }
        }
    }
}

/** Two small sparkles that blink around an icon in turn. */
fun Modifier.twinkle(color: Color): Modifier = composed {
    val phase by rememberInfiniteTransition(label = "twinkle").animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
        label = "twinklePhase",
    )
    drawWithContent {
        drawContent()
        listOf(Offset(size.width * 1.02f, 0f) to 0f, Offset(-size.width * 0.04f, size.height * 0.72f) to PI.toFloat())
            .forEach { (at, shift) ->
                val glow = sin(phase + shift).coerceAtLeast(0f)
                if (glow > 0.02f) {
                    val arm = 4.dp.toPx() * glow
                    val ink = color.copy(alpha = glow)
                    drawLine(ink, at.copy(x = at.x - arm), at.copy(x = at.x + arm), 1.5.dp.toPx(), StrokeCap.Round)
                    drawLine(ink, at.copy(y = at.y - arm), at.copy(y = at.y + arm), 1.5.dp.toPx(), StrokeCap.Round)
                }
            }
    }
}
