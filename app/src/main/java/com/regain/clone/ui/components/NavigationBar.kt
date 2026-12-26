package com.regain.clone.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.regain.clone.data.model.MainTab
import com.regain.clone.ui.theme.RegainColors

private data class NavItem(val tab: MainTab, val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem(MainTab.FOCUS, "Focus", Icons.Rounded.Timer),
    NavItem(MainTab.BLOCKS, "Blocks", Icons.Rounded.Shield),
    NavItem(MainTab.INSIGHTS, "Insights", Icons.Rounded.BarChart),
    NavItem(MainTab.ROOMS, "Rooms", Icons.Rounded.Groups),
    NavItem(MainTab.PROFILE, "Profile", Icons.Rounded.Person),
)

/**
 * Floating frosted bottom navigation dock with sliding spring-animated active capsule.
 */
@Composable
fun RegainBottomNavBar(
    activeTab: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = RegainColors.palette
    val haptics = LocalHapticFeedback.current
    val activeIdx = navItems.indexOfFirst { it.tab == activeTab }.coerceAtLeast(0)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = RoundedCornerShape(26.dp),
        color = p.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (p.isLight) p.surfaceBorder else Color.White.copy(alpha = 0.10f),
        ),
        shadowElevation = 18.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (p.isLight) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.05f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(6.dp),
        ) {
            val itemW = maxWidth / navItems.size
            val offsetX by animateDpAsState(
                targetValue = itemW * activeIdx,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.8f),
                label = "navCapsule",
            )

            // Sliding glowing capsule indicator
            Box(
                modifier = Modifier
                    .offset(x = offsetX)
                    .width(itemW)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(p.primary.copy(alpha = 0.22f), p.primary.copy(alpha = 0.10f)),
                        ),
                    )
                    .border(1.dp, p.primary.copy(alpha = 0.30f), RoundedCornerShape(18.dp)),
            )

            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                navItems.forEach { item ->
                    val selected = item.tab == activeTab
                    val tint by animateColorAsState(
                        targetValue = if (selected) p.primary else p.textMuted,
                        animationSpec = tween(200),
                        label = "navTint",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.tab)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(if (selected) 22.dp else 20.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
