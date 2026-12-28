package com.regain.clone.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.composed
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.regain.clone.ui.theme.RegainColors

/**
 * Studio-grade custom slider replacing the chunky default Material 3 slider.
 * Renders a sleek 6dp rounded track, luminous active fill, subtle end ticks,
 * and a floating circular thumb with soft radial halo + haptic step feedback.
 */
@Composable
fun RegainSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    trackHeight: Dp = 3.dp,
) {
    val p = RegainColors.palette
    val accent = accentColor ?: p.primary
    val haptics = LocalHapticFeedback.current
    val currentOnChange by rememberUpdatedState(onValueChange)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    var widthPx by remember { mutableFloatStateOf(1f) }
    var lastHapticBucket by remember { mutableFloatStateOf(-1f) }

    fun updateFromX(x: Float) {
        val frac = (x / widthPx).coerceIn(0f, 1f)
        val mapped = valueRange.start + frac * span
        val bucket = (frac * 20f).toInt().toFloat()
        if (bucket != lastHapticBucket) {
            lastHapticBucket = bucket
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        currentOnChange(mapped)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(valueRange) {
                detectTapGestures { offset -> updateFromX(offset.x) }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    updateFromX(change.position.x)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(34.dp)) {
            val h = trackHeight.toPx()
            val cy = size.height / 2f
            val pad = 11.dp.toPx()
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val thumbX = pad + fraction * usableW

            drawRoundRect(
                color = p.surfaceBorder,
                topLeft = Offset(pad, cy - h / 2f),
                size = Size(usableW, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f),
            )
            if (thumbX > pad) {
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(pad, cy - h / 2f),
                    size = Size((thumbX - pad).coerceAtLeast(h), h),
                    cornerRadius = CornerRadius(h / 2f, h / 2f),
                )
            }
            drawCircle(color = accent, radius = 9.dp.toPx(), center = Offset(thumbX, cy))
            drawCircle(color = p.background, radius = 3.dp.toPx(), center = Offset(thumbX, cy))
        }
    }
}

/**
 * Sleek compact iOS/Opal-inspired toggle switch replacing bulky M3 switch.
 */
@Composable
fun RegainSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color? = null,
) {
    val p = RegainColors.palette
    val haptics = LocalHapticFeedback.current
    val onCol = activeColor ?: p.primary
    val trackColor by animateColorAsState(
        targetValue = if (checked) onCol else p.surfaceElevated,
        animationSpec = tween(220),
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "switchThumb",
    )

    Box(
        modifier = modifier
            .size(width = 50.dp, height = 36.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(1.dp, if (checked) onCol else p.surfaceBorder, CircleShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            checked -> p.background
                            p.isLight -> Color.White
                            else -> p.textMuted
                        },
                    ),
            )
        }
    }
}

/**
 * Animated sliding-capsule segmented control (Apple / Linear / Opal feel).
 */
@Composable
fun <T> RegainSegmentedControl(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color? = null,
    leadingIcon: (@Composable (T, Boolean) -> Unit)? = null,
) {
    val p = RegainColors.palette
    val accent = accentColor ?: p.primary
    val haptics = LocalHapticFeedback.current
    val idx = options.indexOf(selected).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (p.isLight) p.surfaceElevated else p.surface)
            .padding(3.dp),
    ) {
        val segmentW = maxWidth / options.size.coerceAtLeast(1)
        val indicatorOffset by animateDpAsState(
            targetValue = segmentW * idx,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.85f),
            label = "segIndicator",
        )

        // Sliding highlight
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentW)
                .fillMaxHeight()
                .clip(RoundedCornerShape(9.dp))
                .background(if (p.isLight) p.surface else p.surfaceElevated),
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEach { opt ->
                val isSelected = opt == selected
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(opt)
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    leadingIcon?.invoke(opt, isSelected)
                    Text(
                        text = labelOf(opt),
                        style = MaterialTheme.typography.labelLarge,
                        color = when {
                            !isSelected -> p.textMuted
                            accentColor != null && accentColor != p.primary -> accent
                            else -> p.textPrimary
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Flat primary action button with a gentle press animation.
 */
@Composable
fun RegainPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    accentStart: Color? = null,
    contentColor: Color? = null,
    height: Dp = 54.dp,
    glow: Boolean = false,
) {
    val p = RegainColors.palette
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.6f),
        label = "btnScale",
    )

    val fill = accentStart ?: p.primary
    val fg = contentColor ?: p.onPrimary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .scale(scale)
            .then(if (glow && enabled) Modifier.buttonGlow(fill) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) fill else p.surfaceElevated)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = if (enabled) fg else p.textMuted, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) fg else p.textMuted,
            )
            if (trailingIcon != null) {
                Spacer(Modifier.width(8.dp))
                Icon(trailingIcon, contentDescription = null, tint = if (enabled) fg else p.textMuted, modifier = Modifier.size(19.dp))
            }
        }
    }
}

/**
 * Neutral icon tile; only the glyph carries colour.
 */
@Composable
fun IconTile(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
) {
    val p = RegainColors.palette
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(p.surfaceElevated),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/**
 * Clean grouped settings/list surface with hairline dividers (replaces stacked individual cards).
 */
@Composable
fun GroupedSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = RegainColors.palette
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = p.textSecondary,
                )
                trailing?.invoke()
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = p.surface,
            border = if (p.isLight) BorderStroke(1.dp, p.surfaceBorder) else null,
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
fun GroupDivider(startInset: Dp = 64.dp) {
    val p = RegainColors.palette
    HorizontalDivider(
        modifier = Modifier.padding(start = startInset, end = 16.dp),
        thickness = 0.6.dp,
        color = p.surfaceBorder,
    )
}

/** A breathing halo around the button and a light stripe that crosses it now and then. */
private fun Modifier.buttonGlow(color: Color): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "glow")
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "breath",
    )
    val sweep by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 2.6f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing)),
        label = "sweep",
    )
    drawWithContent {
        for (layer in 1..3) {
            val spread = layer * 3.dp.toPx() * (0.6f + breath * 0.4f)
            val corner = 14.dp.toPx() + spread
            drawRoundRect(
                color = color.copy(alpha = 0.10f / layer),
                topLeft = Offset(-spread, -spread),
                size = Size(size.width + spread * 2, size.height + spread * 2),
                cornerRadius = CornerRadius(corner, corner),
            )
        }
        drawContent()
        clipRect {
            val x = sweep * size.width
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(x + size.height * 0.5f, 0f),
                end = Offset(x - size.height * 0.5f, size.height),
                strokeWidth = 22.dp.toPx(),
            )
        }
    }
}
