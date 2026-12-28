package com.regain.clone.ui.screens.focus

import com.regain.clone.ui.components.RollingText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import android.os.Build
import com.regain.clone.ui.theme.RegainTheme
import com.regain.clone.data.model.RegainThemeId
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.core.view.WindowCompat
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.regain.clone.data.model.RegaMood
import com.regain.clone.data.model.TimerMode
import com.regain.clone.data.model.TimerPhase
import com.regain.clone.data.model.TimerRuntimeState
import com.regain.clone.ui.components.RegaMascot
import com.regain.clone.ui.components.RegainPrimaryButton
import com.regain.clone.ui.components.RingTimerCanvas
import com.regain.clone.ui.components.riseIn
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.util.TimeFormatters
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Full-screen view of the running session against a slowly moving night sky. */
@Composable
fun FocusSessionScreen(
    timer: TimerRuntimeState,
    progress: Float,
    mood: RegaMood,
    isStrictLocked: Boolean,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onStop: () -> Unit,
    onOpenSounds: () -> Unit,
) {
    val chosen = RegainColors.palette
    val seconds = if (timer.mode == TimerMode.STOPWATCH) timer.elapsedSeconds else timer.remainingSeconds
    val paused = timer.phase == TimerPhase.PAUSED

    val ink = Color.White
    val inkMuted = Color.White.copy(alpha = 0.7f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
      // The sky is always dark, so a light theme borrows the dark palette while it is up.
      RegainTheme(themeId = if (chosen.isLight) RegainThemeId.AURORA else chosen.id) {
        val p = RegainColors.palette
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // Reach under the camera cutout too, so the sky starts at the very top.
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            // The dialog theme paints the bars black, which would sit on top of the sky.
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            @Suppress("DEPRECATION")
            run {
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
        Box(Modifier.fillMaxSize()) {
            AuroraSky(tint = p.primary, crown = p.secondary, calm = paused)
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = onOpenSounds) { Icon(Icons.Rounded.MusicNote, "Sounds", tint = inkMuted) }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Minimise", tint = inkMuted) }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RegaMascot(mood = mood, size = 84.dp, modifier = Modifier.riseIn(0))
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier.riseIn(1).clip(CircleShape).background(Color.Black.copy(alpha = 0.34f)),
                    ) {
                        RingTimerCanvas(
                            progress = progress,
                            isStrict = isStrictLocked,
                            isBreak = timer.phase == TimerPhase.SHORT_BREAK || timer.phase == TimerPhase.LONG_BREAK,
                            size = 280.dp,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    if (paused) "Paused" else timer.mode.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = inkMuted,
                                )
                                RollingText(
                                    TimeFormatters.formatClock(seconds),
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = 64.sp,
                                        lineHeight = 72.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = ink,
                                )
                                Text(timer.subjectName, style = MaterialTheme.typography.labelLarge, color = inkMuted)
                            }
                        }
                    }
                }

                if (isStrictLocked) {
                    Text("Strict Mode Locked 🔒", style = MaterialTheme.typography.titleMedium, color = p.proGold)
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        // Pause splits into Stop and Resume.
                        AnimatedVisibility(
                            visible = paused,
                            enter = expandHorizontally() + fadeIn(),
                            exit = shrinkHorizontally() + fadeOut(),
                            modifier = if (paused) Modifier.weight(1f) else Modifier,
                        ) {
                            RegainPrimaryButton(
                                text = "Stop Focus",
                                onClick = onStop,
                                accentStart = Color.Black.copy(alpha = 0.45f),
                                contentColor = ink,
                                modifier = Modifier.padding(end = 10.dp),
                            )
                        }
                        RegainPrimaryButton(
                            text = when {
                                timer.isRunning -> "Pause"
                                paused -> "Resume"
                                else -> "Start"
                            },
                            onClick = onTogglePlay,
                            accentStart = if (timer.isRunning) Color.Black.copy(alpha = 0.45f) else Color.White,
                            contentColor = if (timer.isRunning) ink else Color.Black,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
      }
    }
}

/** Slow curtains of light over stars and dark hills, drawn here rather than shipped as artwork. */
@Composable
private fun AuroraSky(tint: Color, crown: Color, calm: Boolean) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(36_000, easing = LinearEasing)),
        label = "phase",
    )
    // The sky fades back while the session is paused.
    val strength = animateFloatAsState(if (calm) 0.45f else 1f, tween(1200), label = "auroraStrength")
    val stars = remember { Random(11).let { r -> FloatArray(STARS * 3) { r.nextFloat() } } }
    val curtains = remember { AuroraCurtains() }
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val night = Brush.verticalGradient(listOf(Color(0xFF02060C), Color(0xFF06161C), Color(0xFF020506)))
            val far = hills(0.80f, 0.030f, 1.3f)
            val near = hills(0.865f, 0.045f, 4.1f)
            val ground = Brush.verticalGradient(listOf(Color(0xFF03090B), Color(0xFF010203)), startY = size.height * 0.84f, endY = size.height)
            onDrawBehind {
                val t = phase.value
                drawRect(night)
                for (i in 0 until STARS) {
                    val n = stars[i * 3 + 2]
                    val twinkle = 0.5f + 0.5f * sin(t * (6 + i % 5) + n * 20f)
                    drawCircle(
                        color = Color.White,
                        alpha = 0.12f + 0.55f * twinkle * n,
                        radius = (0.4f + 0.9f * n * n).dp.toPx(),
                        center = Offset(stars[i * 3] * size.width, stars[i * 3 + 1] * size.height * 0.78f),
                    )
                }
                shootingStar(t)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    curtains.draw(drawContext.canvas.nativeCanvas, size.width, size.height, t, tint, crown, strength.value)
                } else {
                    // Meshes are not hardware accelerated here, so older phones get plain ribbons.
                    ribbon(tint, t, baseline = 0.62f, swing = 0.07f, height = 0.34f, alpha = 0.55f * strength.value)
                    ribbon(tint, t + 2.1f, baseline = 0.70f, swing = 0.05f, height = 0.26f, alpha = 0.40f * strength.value)
                }
                drawPath(far, Color(0xFF041014))
                drawPath(near, ground)
            }
        },
    )
}

private const val STARS = 150

/** A ridge line across the bottom of the sky. */
private fun CacheDrawScope.hills(top: Float, rise: Float, seed: Float): Path = Path().apply {
    moveTo(0f, size.height)
    for (i in 0..48) {
        val x = i / 48f
        val y = top + rise * (sin(x * 5.1f + seed) * 0.6f + sin(x * 11.7f + seed * 2f) * 0.3f + sin(x * 27f + seed * 3f) * 0.1f)
        lineTo(x * size.width, y * size.height)
    }
    lineTo(size.width, size.height)
    close()
}

/** Three times a loop, a meteor crosses the upper sky. */
private fun DrawScope.shootingStar(phase: Float) {
    val turn = phase / (2f * PI.toFloat()) * 3f
    val lap = turn.toInt()
    val t = (turn - lap) / 0.075f
    if (t >= 1f) return
    val fade = sin(t * PI.toFloat())
    val x = size.width * (0.18f + 0.27f * lap + 0.34f * t)
    val y = size.height * (0.08f + 0.05f * lap + 0.11f * t)
    val dx = size.width * 0.034f
    val dy = size.height * 0.011f
    for (k in 0 until 5) {
        drawLine(
            Color.White, Offset(x - dx * k * fade, y - dy * k * fade), Offset(x - dx * (k + 1) * fade, y - dy * (k + 1) * fade),
            strokeWidth = (1.8f - k * 0.3f).dp.toPx(), alpha = fade * (1f - k / 5f) * 0.8f,
        )
    }
}

/**
 * Four overlapping curtains as one coloured mesh: smooth in both directions, one draw call, and
 * no allocation once built.
 */
private class AuroraCurtains {
    private val columns = 72
    private val rows = 6
    private val sheets = 4
    private val points = sheets * (columns + 1) * rows
    private val xy = FloatArray(points * 2)
    private val argb = IntArray(points)
    private val corners = ShortArray(sheets * columns * (rows - 1) * 6)
    private val paint = android.graphics.Paint().apply {
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.ADD)
    }

    // from the top of a curtain to its bright lower hem
    private val depth = floatArrayOf(0f, 0.30f, 0.58f, 0.80f, 0.92f, 1f)
    private val glow = floatArrayOf(0f, 0.10f, 0.34f, 0.80f, 1f, 0f)

    init {
        var n = 0
        for (s in 0 until sheets) for (c in 0 until columns) for (r in 0 until rows - 1) {
            val a = (s * (columns + 1) + c) * rows + r
            val b = a + rows
            for (corner in intArrayOf(a, b, a + 1, a + 1, b, b + 1)) corners[n++] = corner.toShort()
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    fun draw(canvas: android.graphics.Canvas, width: Float, height: Float, phase: Float, hem: Color, crown: Color, strength: Float) {
        var v = 0
        for (s in 0 until sheets) {
            val way = if (s % 2 == 0) 1f else -1f
            val shift = s * 1.9f
            val base = 0.70f - s * 0.055f
            val tall = 0.54f - s * 0.05f
            val alpha = (0.62f - s * 0.10f) * strength
            for (c in 0..columns) {
                val t = c / columns.toFloat()
                val fold = sin(t * 5.2f + shift + phase * 2f * way) + 0.45f * sin(t * 12.5f - shift - phase * 3f * way) + 0.16f * sin(t * 29f + phase * 5f)
                val bottom = base + 0.052f * fold
                // rays: fine streaks that slide along the curtain
                val rays = 0.62f + 0.24f * sin(t * 47f + shift * 3f + phase * 7f * way) + 0.14f * sin(t * 83f - phase * 9f)
                val reach = tall * (0.62f + 0.38f * rays)
                val sway = 0.03f * sin(t * 7f + phase * 3f + shift)
                val power = alpha * rays * (0.55f + 0.45f * sin(t * 6.5f - phase * 2f * way + shift * 2f))
                for (r in 0 until rows) {
                    val up = 1f - depth[r]
                    xy[v * 2] = (t * 1.1f - 0.05f + sway * up) * width
                    xy[v * 2 + 1] = (bottom - reach * up) * height
                    val mix = (up * 1.25f).coerceAtMost(1f)
                    argb[v] = ((power * glow[r]).coerceIn(0f, 1f) * 255f).toInt() shl 24 or
                        (channel(hem.red, crown.red, mix) shl 16) or (channel(hem.green, crown.green, mix) shl 8) or channel(hem.blue, crown.blue, mix)
                    v++
                }
            }
        }
        canvas.drawVertices(
            android.graphics.Canvas.VertexMode.TRIANGLES, points * 2, xy, 0, null, 0, argb, 0, corners, 0, corners.size, paint,
        )
    }

    private fun channel(a: Float, b: Float, t: Float) = ((a + (b - a) * t) * 255f).toInt()
}

/** A curtain of light: a wavy lower edge that fades upwards. */
private fun DrawScope.ribbon(tint: Color, phase: Float, baseline: Float, swing: Float, height: Float, alpha: Float) {
    val slices = 48
    val slice = size.width / slices
    for (i in 0 until slices) {
        val t = i / slices.toFloat()
        val bottom = size.height * (baseline + swing * sin(t * 6f + phase) + swing * 0.5f * sin(t * 13f - phase * 2f))
        val top = bottom - size.height * height * (0.7f + 0.3f * sin(t * 21f + phase * 3f))
        val path = Path().apply {
            moveTo(i * slice, top)
            lineTo((i + 1) * slice + 1f, top)
            lineTo((i + 1) * slice + 1f, bottom)
            lineTo(i * slice, bottom)
            close()
        }
        drawPath(
            path,
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.86f to tint.copy(alpha = alpha * (0.6f + 0.4f * sin(t * 9f + phase))),
                1f to Color.Transparent,
                startY = top,
                endY = bottom,
            ),
        )
    }
}
