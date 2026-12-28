package com.regain.clone.ui.screens.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.MainTab
import com.regain.clone.data.model.RegaMood
import com.regain.clone.data.model.TimerMode
import com.regain.clone.ui.components.GroupDivider
import com.regain.clone.ui.components.GroupedSection
import com.regain.clone.ui.components.IconTile
import com.regain.clone.ui.components.RegaMascot
import com.regain.clone.ui.components.RegainPrimaryButton
import com.regain.clone.ui.components.RegainSegmentedControl
import com.regain.clone.ui.components.RegainSwitch
import com.regain.clone.ui.components.riseIn
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.viewmodel.RegainViewModel

/** Last look at the session before it starts. Every control edits the same settings as the main screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusSetupSheet(vm: RegainViewModel, onStart: () -> Unit, onDismiss: () -> Unit) {
    val p = RegainColors.palette
    val settings by vm.settings.collectAsState()
    val timer by vm.timerState.collectAsState()
    val rules by vm.appRules.collectAsState()
    val blocked = rules.count { it.blockDuringFocus }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.background,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Set up your focus", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)

            RegainSegmentedControl(
                options = TimerMode.entries,
                selected = timer.mode,
                labelOf = { it.label },
                onSelect = { vm.selectTimerMode(it) },
                modifier = Modifier.riseIn(0),
            )

            if (timer.mode != TimerMode.STOPWATCH) {
                Row(
                    Modifier.riseIn(1).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(15, 25, 45, 50, 60, 90, 120).forEach { mins ->
                        val selected = timer.totalSeconds == mins * 60
                        Text(
                            "${mins}m",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) p.primary else p.textMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) p.primaryDim else Color.Transparent)
                                .clickable { vm.setTimerDurationMinutes(mins) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            RegainSegmentedControl(
                options = FocusProtectionMode.entries,
                selected = timer.protectionMode,
                labelOf = { it.label },
                onSelect = { vm.selectProtectionMode(it) },
                accentColor = if (timer.protectionMode == FocusProtectionMode.STRICT) p.proGold else p.primary,
                modifier = Modifier.riseIn(2),
            )

            GroupedSection(modifier = Modifier.riseIn(3)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            vm.selectTab(MainTab.BLOCKS)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(Icons.Rounded.Shield, p.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Blocked apps", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text(
                            if (blocked == 1) "1 app set to block during focus" else "$blocked apps set to block during focus",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textMuted,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted)
                }
                GroupDivider()
                SetupToggle(Icons.Rounded.PictureInPictureAlt, "Floating timer bubble", settings.floatingBubbleEnabled) {
                    vm.toggleFloatingBubble(it)
                }
                GroupDivider()
                SetupToggle(Icons.Rounded.Contrast, "Grayscale screen", settings.grayscaleOverlayEnabled) {
                    vm.toggleGrayscaleOverlay(it)
                }
                GroupDivider()
                SetupToggle(Icons.Rounded.ScreenRotation, "Flip phone to focus", settings.flipToFocusEnabled) { on ->
                    vm.updateSettings { it.copy(flipToFocusEnabled = on) }
                }
            }

            RegainPrimaryButton(
                text = "Start Focus Now",
                onClick = onStart,
                accentStart = if (timer.protectionMode == FocusProtectionMode.STRICT) p.proGold else p.primary,
                glow = true,
                modifier = Modifier.riseIn(4).padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun SetupToggle(icon: ImageVector, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = RegainColors.palette
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, p.textSecondary)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, modifier = Modifier.weight(1f))
        RegainSwitch(checked = checked, onCheckedChange = onChange)
    }
}

/** Asks once before a countdown is abandoned. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GiveUpSheet(remaining: String, onStay: () -> Unit, onStop: () -> Unit) {
    val p = RegainColors.palette
    ModalBottomSheet(
        onDismissRequest = onStay,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = p.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RegaMascot(mood = RegaMood.WARNING, size = 96.dp, modifier = Modifier.riseIn(0))
            Spacer(Modifier.height(12.dp))
            Text(
                "Giving up early?",
                style = MaterialTheme.typography.headlineMedium,
                color = p.textPrimary,
                modifier = Modifier.riseIn(1),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Only $remaining to go.",
                style = MaterialTheme.typography.bodyMedium,
                color = p.textMuted,
                modifier = Modifier.riseIn(2),
            )
            Spacer(Modifier.height(20.dp))
            RegainPrimaryButton(text = "Stay focused", onClick = onStay, modifier = Modifier.riseIn(3))
            TextButton(onClick = onStop, modifier = Modifier.padding(top = 4.dp)) {
                Text("Stop focusing", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
            }
        }
    }
}
