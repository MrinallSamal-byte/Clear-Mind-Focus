package com.regain.clone.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.regain.clone.ui.theme.RegainColors

/**
 * Flat card: separation comes from surface tone and spacing, not borders or shadows.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = RegainColors.palette
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = backgroundColor ?: p.surface,
        // Borders only carry state (callers pass borderColor) or separate cards on light paper.
        border = when {
            borderColor != null -> BorderStroke(1.dp, borderColor.copy(alpha = borderColor.alpha * 0.6f))
            p.isLight -> BorderStroke(1.dp, p.surfaceBorder)
            else -> null
        },
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Plain, quiet screen background.
 */
@Composable
fun RegainScreenBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val p = RegainColors.palette
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.background),
    ) {
        content()
    }
}

@Composable
fun ProBadge(
    unlocked: Boolean = true,
    label: String = "PRO",
    onClick: (() -> Unit)? = null,
    showWhenUnlocked: Boolean = false,
) {
    // A "PRO" tag on something you already have is only noise; the lock is the useful case.
    if (unlocked && !showWhenUnlocked) return
    val p = RegainColors.palette
    val fg = if (unlocked) p.proGold else p.textMuted
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, p.surfaceBorder, RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (unlocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Lock,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(12.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = RegainColors.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PermissionRow(
    title: String,
    description: String,
    granted: Boolean,
    onAction: () -> Unit,
) {
    val p = RegainColors.palette
    val accent = if (granted) p.primary else p.warning
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAction)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(
            icon = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
            tint = accent,
            size = 38.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
            Text(description, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
        }
        Spacer(Modifier.width(8.dp))
        if (granted) {
            Text("Active", style = MaterialTheme.typography.labelLarge, color = p.primary, fontWeight = FontWeight.Medium)
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(p.warning.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Enable", style = MaterialTheme.typography.labelMedium, color = p.warning, fontWeight = FontWeight.Medium)
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.warning, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
fun AppIconBadge(
    appName: String,
    drawable: Drawable?,
    size: Dp = 40.dp,
) {
    val p = RegainColors.palette
    val bitmap = remember(drawable) {
        drawable?.let { d ->
            runCatching {
                val bmp = createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bmp)
                d.setBounds(0, 0, canvas.width, canvas.height)
                d.draw(canvas)
                bmp.asImageBitmap()
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = appName,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(p.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                appName.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = p.textSecondary,
            )
        }
    }
}

@Composable
fun BreathingCircle(
    secondsLeft: Int,
    modifier: Modifier = Modifier,
) {
    val p = RegainColors.palette
    val inf = rememberInfiniteTransition(label = "breathe")
    val scale by inf.animateFloat(
        initialValue = 0.62f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )
    Box(modifier = modifier.size(210.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.48f
            drawCircle(color = p.primary.copy(alpha = 0.07f), radius = r * scale)
            drawCircle(color = p.primary.copy(alpha = 0.10f), radius = r * scale * 0.72f)
            drawCircle(
                color = p.primary.copy(alpha = 0.45f),
                radius = r * scale,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (scale > 0.81f) "Breathe in…" else "Breathe out…",
                style = MaterialTheme.typography.labelLarge,
                color = p.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text("${secondsLeft}s", style = MaterialTheme.typography.headlineLarge, color = p.primary, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ConfettiBurst(modifier: Modifier = Modifier) {
    val colors = listOf(Color(0xFF22E58B), Color(0xFF56CCF2), Color(0xFFFFC845), Color(0xFFC084FC), Color(0xFFFF6B8A))
    val inf = rememberInfiniteTransition(label = "confetti")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Restart),
        label = "fall",
    )
    Canvas(modifier = modifier.fillMaxWidth().height(90.dp)) {
        for (i in 0 until 24) {
            val x = ((i * 47 + 19) % 100) / 100f * size.width
            val y = ((i * 23) % 100) / 100f * size.height * 0.4f + t * size.height * 0.65f
            drawCircle(
                color = colors[i % colors.size].copy(alpha = (1f - t * 0.8f).coerceIn(0f, 1f)),
                radius = 4.dp.toPx() + (i % 3) * 1.5.dp.toPx(),
                center = Offset(x, y.coerceAtMost(size.height)),
            )
        }
    }
}
