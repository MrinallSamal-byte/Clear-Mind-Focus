package com.regain.clone.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.regain.clone.ui.theme.RegainColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Cycles through short reassurances, each sliding up over the last. */
@Composable
internal fun RotatingLine(lines: List<String>, modifier: Modifier = Modifier) {
    val p = RegainColors.palette
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2600L)
            index = (index + 1) % lines.size
        }
    }
    AnimatedContent(
        targetState = index,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
        },
        label = "rotatingLine",
    ) { i ->
        Text(
            lines[i],
            style = MaterialTheme.typography.labelMedium,
            color = p.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val DOT_COLUMNS = 30
private const val DOT_ROWS = 13

/** One dot per day of a year; [filledDays] light up one after another. */
@Composable
internal fun YearDots(filledDays: Int, modifier: Modifier = Modifier) {
    val p = RegainColors.palette
    val filled = remember { Animatable(0f) }
    LaunchedEffect(filledDays) {
        filled.animateTo(filledDays.toFloat(), tween(800, easing = FastOutSlowInEasing))
    }
    Canvas(modifier = modifier.fillMaxWidth().aspectRatio(DOT_COLUMNS.toFloat() / DOT_ROWS)) {
        val cell = size.width / DOT_COLUMNS
        val lit = filled.value.roundToInt()
        for (day in 0 until 365) {
            // days swell for a moment as the count sweeps over them
            val behind = filled.value - day
            val swell = if (filled.isRunning && behind in 0f..24f) 1f - behind / 24f else 0f
            drawCircle(
                color = if (day < lit) p.warning else p.surfaceElevated,
                radius = cell * (0.30f + 0.16f * swell),
                center = Offset(
                    x = (day % DOT_COLUMNS + 0.5f) * cell,
                    y = (day / DOT_COLUMNS + 0.5f) * cell,
                ),
            )
        }
    }
}
