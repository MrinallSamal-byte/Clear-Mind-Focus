package com.regain.clone.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.regain.clone.ui.components.GlassCard
import com.regain.clone.ui.components.RegainPrimaryButton
import com.regain.clone.ui.components.riseIn
import com.regain.clone.ui.components.selectionBounce
import com.regain.clone.ui.theme.RegainColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.sin

/**
 * Onboarding interlude: one question, then a short story told by a single cloud of dots that
 * rearranges from picture to picture. Continue is never locked and Skip is always there.
 */
@Composable
internal fun DotStory(capMinutes: Int, onSkip: () -> Unit, onFinished: () -> Unit) {
    val p = RegainColors.palette
    val haptics = LocalHapticFeedback.current
    var choice by remember { mutableIntStateOf(-1) }
    var index by remember { mutableIntStateOf(-1) }
    var scenes by remember { mutableStateOf(emptyList<Scene>()) }

    // The pictures are worked out while the question is being read, so none of them costs a frame.
    LaunchedEffect(Unit) { withContext(Dispatchers.Default) { prepareHead() } }
    LaunchedEffect(choice, capMinutes) {
        scenes = emptyList()
        if (choice >= 0) scenes = withContext(Dispatchers.Default) { scenesFor(usageChoices[choice].second, capMinutes / 60f) }
    }
    val scene = scenes.getOrNull(index)
    val mood = when {
        scene == null -> p.background
        scene.hopeful -> lerp(p.background, p.primary, 0.20f)
        else -> lerp(p.background, p.danger, 0.22f)
    }
    val glow = animateColorAsState(mood, tween(900), label = "storyMood")

    Column(
        Modifier
            .fillMaxSize()
            // The colour is read while drawing, so a change of mood does not recompose the screen.
            .drawWithCache {
                val tint = glow.value
                val rise = Brush.verticalGradient(0f to p.background, 0.4f to p.background, 1f to tint)
                val edge = size.width * 0.16f
                val clear = tint.copy(alpha = 0f)
                val left = Brush.horizontalGradient(listOf(tint, clear), startX = 0f, endX = edge)
                val right = Brush.horizontalGradient(listOf(clear, tint), startX = size.width - edge, endX = size.width)
                onDrawBehind {
                    drawRect(rise)
                    drawRect(left, size = Size(edge, size.height), alpha = 0.7f)
                    drawRect(right, topLeft = Offset(size.width - edge, 0f), size = Size(edge, size.height), alpha = 0.7f)
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onSkip) {
                Text("Skip", style = MaterialTheme.typography.labelLarge, color = p.textMuted)
            }
        }

        if (scene == null) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MascotQuestion("How long are you on your phone each day?")
                Spacer(Modifier.height(10.dp))
                usageChoices.forEachIndexed { i, (label, _) ->
                    val selected = choice == i
                    GlassCard(
                        modifier = Modifier.riseIn(i + 3).selectionBounce(selected),
                        borderColor = if (selected) p.primary else null,
                        backgroundColor = if (selected) p.primaryDim else null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            choice = i
                        },
                    ) {
                        Text(label, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    }
                }
            }
            RegainPrimaryButton(
                text = "Continue",
                enabled = choice >= 0,
                onClick = { index = 0 },
                modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
            )
        } else {
            // The stage keeps the time; these follow it and only change at a beat.
            var playing by remember { mutableStateOf<Scene?>(null) }
            var beat by remember { mutableIntStateOf(0) }
            var settled by remember { mutableStateOf(false) }
            val ready = settled && playing === scene
            val accent = if (scene.hopeful) p.primary else p.danger
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(16.dp))
                TypedHeadline(scene.headline, accent)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val side = minOf(maxWidth, maxHeight * 0.94f)
                    Box(Modifier.size(side)) {
                        DotCloud(scene, accent) { stage ->
                            playing = scene
                            beat = stage.beat.coerceAtLeast(0)
                            settled = stage.settled
                        }
                        if (playing === scene) {
                            scene.beats[beat.coerceAtMost(scene.beats.lastIndex)].labels.forEach { label ->
                                key(index, label.text, label.x, label.y, label.struck) {
                                    SceneLabel(label, Modifier.offset(x = side * label.x, y = side * label.y))
                                }
                            }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                // Fades in once the picture has finished moving; its space is reserved so nothing jumps.
                androidx.compose.animation.AnimatedVisibility(
                    visible = ready,
                    enter = fadeIn() + slideInVertically(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { it / 3 },
                    exit = fadeOut(),
                ) {
                    RegainPrimaryButton(
                        text = "Continue",
                        onClick = { if (ready) if (index < scenes.lastIndex) index++ else onFinished() },
                    )
                }
            }
        }
    }
}

/** Pops a word in, centred on the point it was offset to. */
@Composable
private fun SceneLabel(label: Label, modifier: Modifier) {
    val p = RegainColors.palette
    var shown by remember { mutableStateOf(label.appearMs == 0L) }
    var turned by remember { mutableStateOf(false) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        delay(label.appearMs)
        shown = true
        label.turnsGreenMs?.let {
            delay((it - label.appearMs).coerceAtLeast(0L))
            turned = true
            pop.snapTo(1.22f)
            pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
        }
    }
    val target = when {
        turned -> p.primary
        label.tone == Tone.RED -> p.danger
        label.tone == Tone.GREEN -> p.primary
        label.struck -> p.textMuted
        else -> p.textPrimary
    }
    val color by animateColorAsState(target, tween(400), label = "labelColor")

    // A zero-size anchor lets the content centre itself on the point.
    Box(modifier.size(0.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn() + scaleIn(spring(Spring.DampingRatioMediumBouncy), initialScale = 0.4f),
            modifier = Modifier.wrapContentSize(unbounded = true),
        ) {
            Text(
                label.text,
                style = if (label.pill) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleLarge,
                color = color,
                maxLines = 1,
                softWrap = false,
                textDecoration = if (label.struck) TextDecoration.LineThrough else null,
                modifier = if (label.pill) {
                    Modifier
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }
                        // Solid behind the word, so passing dots never run through it.
                        .background(p.background.copy(alpha = 0.78f), CircleShape)
                        .background(color.copy(alpha = 0.12f), CircleShape)
                        .border(1.dp, color.copy(alpha = 0.6f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                } else {
                    Modifier
                },
            )
        }
    }
}

/** The headline, uncovered along its lines by a soft edge with a point of light at the front. */
@Composable
private fun TypedHeadline(marked: String, accent: Color) {
    val p = RegainColors.palette
    val plain = remember(marked) { marked.replace("*", "") }
    val written = remember(marked) { Animatable(0f) }
    var layout by remember(marked) { mutableStateOf<TextLayoutResult?>(null) }
    LaunchedEffect(marked) { written.animateTo(1f, tween(plain.length * 24, easing = LinearEasing)) }
    val text = remember(marked, accent, p) {
        buildAnnotatedString {
            marked.split('*').forEachIndexed { i, part ->
                withStyle(SpanStyle(color = if (i % 2 == 1) accent else p.textPrimary)) { append(part) }
            }
        }
    }
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
        onTextLayout = { layout = it },
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = plain }
            .graphicsLayer {
                // Its own layer only while it is being uncovered.
                compositingStrategy = if (written.value < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
            .drawWithContent {
                val lines = layout
                if (written.value >= 1f) {
                    drawContent()
                } else if (lines != null) {
                    drawContent()
                    val soft = 28.dp.toPx()
                    var total = 0f
                    for (i in 0 until lines.lineCount) total += lines.getLineRight(i) - lines.getLineLeft(i) + soft
                    var reach = written.value * total
                    for (i in 0 until lines.lineCount) {
                        val left = lines.getLineLeft(i)
                        val width = lines.getLineRight(i) - left + soft
                        val top = lines.getLineTop(i)
                        val height = lines.getLineBottom(i) - top
                        if (reach < width) {
                            val front = left + maxOf(reach, 0f)
                            drawRect(
                                Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = front - soft, endX = front),
                                topLeft = Offset(front - soft, top),
                                size = Size(size.width - front + soft, height),
                                blendMode = BlendMode.DstOut,
                            )
                            if (reach > 0f) {
                                val at = Offset(front - soft * 0.6f, top + height * 0.56f)
                                drawCircle(accent.copy(alpha = 0.16f), 9.dp.toPx(), at)
                                drawCircle(accent.copy(alpha = 0.32f), 4.5f.dp.toPx(), at)
                                drawCircle(accent, 1.6f.dp.toPx(), at)
                            }
                        }
                        reach -= width
                    }
                }
            },
    )
}

/** The stage for the dots. [onFrame] is called before each frame is drawn. */
@Composable
private fun DotCloud(scene: Scene, accent: Color, onFrame: (DotStage) -> Unit) {
    val p = RegainColors.palette
    val stage = remember { DotStage() }
    val painter = remember { DotPainter() }
    val tint = animateColorAsState(accent, tween(900), label = "dotTint")
    val current by rememberUpdatedState(scene)
    val report by rememberUpdatedState(onFrame)
    // Read only while drawing: a tick repaints the dots and recomposes nothing.
    var clock by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var first = 0L
        while (true) {
            withFrameNanos { now ->
                if (first == 0L) first = now
                stage.play(current)
                stage.advance(now)
                report(stage)
                clock = (now - first) / 1_000_000_000f
            }
        }
    }

    Spacer(
        Modifier
            .fillMaxSize()
            .semantics { contentDescription = scene.picture }
            .pointerInput(Unit) {
                awaitEachGesture {
                    var change = awaitFirstDown()
                    while (change.pressed) {
                        stage.touch(change.position.x, change.position.y)
                        change = awaitPointerEvent().changes.firstOrNull { it.id == change.id } ?: break
                    }
                    stage.release()
                }
            }
            .drawWithCache {
                val side = size.minDimension
                val mood = tint.value
                stage.setTone(Tone.INK, p.textPrimary.copy(alpha = 0.86f).toArgb())
                stage.setTone(Tone.ACCENT, mood.toArgb())
                stage.setTone(Tone.RED, p.danger.toArgb())
                stage.setTone(Tone.GREEN, p.primary.toArgb())
                stage.setTone(Tone.SHINE, lerp(p.primary, p.textPrimary, 0.5f).toArgb())
                stage.setTone(Tone.EMBER, lerp(p.danger, p.warning, 0.65f).toArgb())
                stage.setTone(Tone.GHOST, p.textPrimary.copy(alpha = if (p.isLight) 0.46f else 0.26f).toArgb())
                val middle = Offset(size.width / 2f, side * 0.45f)
                val reach = side * 0.56f
                val halo = Brush.radialGradient(listOf(mood.copy(alpha = 0.22f), mood.copy(alpha = 0f)), middle, reach)
                onDrawBehind {
                    // a slowly breathing light behind the picture
                    val breath = 1f + 0.05f * sin(clock * 1.6f)
                    scale(breath, breath, middle) { drawCircle(halo, reach, middle) }
                    stage.compose(side, p.isLight)
                    val canvas = drawContext.canvas.nativeCanvas
                    painter.draw(canvas, stage.glow, additive = !p.isLight)
                    painter.draw(canvas, stage.dots, additive = false)
                    painter.draw(canvas, stage.sparkle, additive = !p.isLight)
                }
            },
    )
}
