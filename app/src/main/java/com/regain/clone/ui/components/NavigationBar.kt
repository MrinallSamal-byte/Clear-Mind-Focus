package com.regain.clone.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.regain.clone.data.model.MainTab
import com.regain.clone.ui.theme.RegainColors
import kotlin.math.abs
import kotlin.math.roundToInt

private data class NavItem(val tab: MainTab, val label: String, val glyph: NavGlyph)

private val navItems = listOf(
    NavItem(MainTab.FOCUS, "Focus", NavGlyph.FOCUS),
    NavItem(MainTab.BLOCKS, "Blocks", NavGlyph.BLOCKS),
    NavItem(MainTab.INSIGHTS, "Insights", NavGlyph.INSIGHTS),
    NavItem(MainTab.ROOMS, "Rooms", NavGlyph.ROOMS),
    NavItem(MainTab.PROFILE, "Profile", NavGlyph.OWL),
)

private val Headroom = 22.dp
private val DockHeight = 66.dp
private val SideInset = 26.dp
private val OrbRadius = 24.dp
private val NotchHalfWidth = 43.dp
private val NotchDepth = 36.dp

/**
 * The app's dock. The active tab is lifted into an orb that sits in a notch cut out of the bar;
 * on a tab change the orb ducks into the bar, glides across and surfaces over the new tab.
 */
@Composable
fun RegainBottomNavBar(
    activeTab: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = RegainColors.palette
    val haptics = LocalHapticFeedback.current
    val index = navItems.indexOfFirst { it.tab == activeTab }.coerceAtLeast(0)

    // Where the orb is, counted in tabs; fractional while it travels.
    val position by animateFloatAsState(
        targetValue = index.toFloat(),
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 260f),
        label = "orbPosition",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            // Content scrolls under the dock; fade it out there so the two don't compete.
            .background(Brush.verticalGradient(0f to p.background.copy(alpha = 0f), 0.22f to p.background))
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
            .height(Headroom + DockHeight),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = SideInset.toPx()
            val tabWidth = (size.width - 2 * inset) / navItems.size
            val along = inset + (position + 0.5f) * tabWidth
            val cx = if (layoutDirection == LayoutDirection.Ltr) along else size.width - along
            // 0 when the orb is at rest, 1 when it is a whole tab or more away from its target.
            val travel = abs(position - index).coerceIn(0f, 1f)
            val top = Headroom.toPx()

            val dock = dockPath(
                width = size.width,
                top = top,
                bottom = size.height,
                cx = cx,
                halfWidth = NotchHalfWidth.toPx(),
                depth = NotchDepth.toPx() * (1f - 0.35f * travel),
                corner = 26.dp.toPx(),
            )
            drawDockShadow(dock, if (p.isLight) 0.13f else 0.45f, 18.dp.toPx(), 6.dp.toPx())
            drawPath(dock, p.surface)
            drawPath(dock, p.surfaceBorder, style = Stroke(1.dp.toPx()))

            val radius = OrbRadius.toPx()
            val centre = Offset(cx, top + 2.dp.toPx() + travel * 18.dp.toPx())
            // A ring ripples outwards as the orb surfaces.
            if (travel > 0.001f && travel < 0.5f) {
                val spread = 1f - travel * 2f
                drawCircle(
                    p.primary.copy(alpha = 0.35f * (1f - spread)),
                    radius = radius * (1f + 0.45f * spread),
                    center = centre,
                    style = Stroke(2.dp.toPx()),
                )
            }
            val squash = 1f + 0.22f * travel
            val orb = Rect(centre.x - radius * squash, centre.y - radius / squash, centre.x + radius * squash, centre.y + radius / squash)
            drawOrbShadow(orb, p.primary.copy(alpha = 0.45f), 14.dp.toPx(), 6.dp.toPx())
            drawOval(
                brush = Brush.verticalGradient(
                    listOf(lerp(p.primary, Color.White, 0.14f), lerp(p.primary, Color.Black, 0.14f)),
                    startY = orb.top,
                    endY = orb.bottom,
                ),
                topLeft = orb.topLeft,
                size = orb.size,
            )
            drawOval(Color.White.copy(alpha = 0.22f), orb.topLeft, orb.size, style = Stroke(1.dp.toPx()))

            val nearest = position.roundToInt().coerceIn(0, navItems.lastIndex)
            val arrival = (1f - abs(position - nearest) * 2f).coerceIn(0f, 1f)
            val side = 26.dp.toPx()
            navGlyph(
                glyph = navItems[nearest].glyph,
                topLeft = Offset(centre.x - side / 2f, centre.y - side / 2f),
                side = side,
                ink = p.onPrimary.copy(alpha = arrival),
                wash = p.onPrimary.copy(alpha = 0.24f * arrival),
                cut = lerp(p.primary, Color.Black, 0.05f),
                play = if (nearest == index) 1f - travel else 0f,
            )
        }

        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = SideInset).selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            navItems.forEachIndexed { i, item ->
                val selected = i == index
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val press by animateFloatAsState(
                    targetValue = if (pressed) 0.9f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "navPress",
                )
                val tint by animateColorAsState(
                    targetValue = if (selected) p.primary else p.textMuted,
                    animationSpec = tween(220),
                    label = "navTint",
                )
                // 1 when the orb is over this tab, so its own icon gets out of the way.
                val covered = (1f - abs(position - i)).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = selected,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(item.tab)
                        }
                        .graphicsLayer {
                            scaleX = press
                            scaleY = press
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(Headroom + 12.dp))
                    Canvas(
                        Modifier
                            .size(24.dp)
                            .graphicsLayer {
                                alpha = 1f - covered
                                translationY = covered * 10.dp.toPx()
                                scaleX = 1f - 0.3f * covered
                                scaleY = 1f - 0.3f * covered
                            },
                    ) {
                        navGlyph(
                            glyph = item.glyph,
                            topLeft = Offset.Zero,
                            side = size.width,
                            ink = tint,
                            wash = tint.copy(alpha = 0.14f),
                            cut = p.surface,
                            play = 1f, // at rest: only the icon in the orb performs
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** A rounded bar with a smooth dip in its top edge centred on [cx]. */
private fun dockPath(
    width: Float,
    top: Float,
    bottom: Float,
    cx: Float,
    halfWidth: Float,
    depth: Float,
    corner: Float,
): Path = Path().apply {
    // A top corner narrows as the notch closes in on it, so the two curves never cross. It keeps its
    // height, which leaves a rounded shoulder rather than a point.
    val left = (cx - halfWidth).coerceIn(corner * 0.35f, corner)
    val right = (width - cx - halfWidth).coerceIn(corner * 0.35f, corner)
    val from = (cx - halfWidth).coerceAtLeast(left)
    val to = (cx + halfWidth).coerceAtMost(width - right)

    moveTo(0f, top + corner)
    cubicTo(0f, top + corner * 0.45f, left * 0.45f, top, left, top)
    lineTo(from, top)
    cubicTo(cx - halfWidth * 0.52f, top, cx - halfWidth * 0.60f, top + depth, cx, top + depth)
    cubicTo(cx + halfWidth * 0.60f, top + depth, cx + halfWidth * 0.52f, top, to, top)
    lineTo(width - right, top)
    cubicTo(width - right * 0.45f, top, width, top + corner * 0.45f, width, top + corner)
    lineTo(width, bottom - corner)
    quadraticTo(width, bottom, width - corner, bottom)
    lineTo(corner, bottom)
    quadraticTo(0f, bottom, 0f, bottom - corner)
    close()
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.shadowPaint(alpha: Color, blur: Float, drop: Float): Paint =
    Paint().also {
        it.asFrameworkPaint().apply {
            color = Color.Transparent.toArgb()
            setShadowLayer(blur, 0f, drop, alpha.toArgb())
        }
    }

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDockShadow(path: Path, strength: Float, blur: Float, drop: Float) {
    drawIntoCanvas { it.drawPath(path, shadowPaint(Color.Black.copy(alpha = strength), blur, drop)) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOrbShadow(orb: Rect, color: Color, blur: Float, drop: Float) {
    drawIntoCanvas { it.drawOval(orb, shadowPaint(color, blur, drop)) }
}
