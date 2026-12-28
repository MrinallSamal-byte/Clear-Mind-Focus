package com.regain.clone.ui.components

import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Fades and lifts an element into place; [order] staggers siblings. */
fun Modifier.riseIn(order: Int): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(order * 70L)
        progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 24.dp.toPx()
    }
}

/** A short springy dip each time an item becomes selected. */
fun Modifier.selectionBounce(selected: Boolean): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val sweep = remember { Animatable(1f) }
    var wasSelected by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        val justSelected = selected && !wasSelected
        wasSelected = selected
        if (justSelected) {
            scale.snapTo(0.96f)
            launch {
                sweep.snapTo(0f)
                sweep.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
            }
        }
        scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }.drawWithContent {
        drawContent()
        val t = sweep.value
        if (t < 1f) {
            clipRect {
                val x = -size.height + (size.width + size.height * 2f) * t
                // three overlapping bands make a soft-edged glint
                for (band in 1..3) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.075f * (1f - t)),
                        start = Offset(x + size.height * 0.4f, 0f),
                        end = Offset(x - size.height * 0.4f, size.height),
                        strokeWidth = (band * 20).dp.toPx(),
                    )
                }
            }
        }
    }
}
