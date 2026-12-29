package com.regain.clone.ui.screens.focus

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.MainTab
import com.regain.clone.data.model.RegaMood
import com.regain.clone.data.model.TimerPhase
import com.regain.clone.data.engine.RoutinePresets
import com.regain.clone.ui.components.ChoiceChip
import com.regain.clone.ui.components.NavRow
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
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

/** Everything about a session that isn't the clock: blocking, sounds, routines and extras. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusSetupSheet(
    vm: RegainViewModel,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSounds: () -> Unit,
    onFullScreen: () -> Unit,
) {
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
            Text("Session options", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)

            // The blocking level is fixed once a session runs.
            if (!timer.isRunning) {
                RegainSegmentedControl(
                    options = FocusProtectionMode.entries,
                    selected = timer.protectionMode,
                    labelOf = { it.label },
                    onSelect = { vm.selectProtectionMode(it) },
                    accentColor = if (timer.protectionMode == FocusProtectionMode.STRICT) p.proGold else p.primary,
                    modifier = Modifier.riseIn(0),
                )
                Text(
                    when (timer.protectionMode) {
                        FocusProtectionMode.NORMAL -> "Just a timer. No extra apps are blocked."
                        FocusProtectionMode.FOCUS -> "Your chosen apps are blocked while the timer runs."
                        FocusProtectionMode.STRICT -> "Apps are blocked, you can't pause, and stopping needs an emergency exit."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = p.textMuted,
                )
            }

            GroupedSection(modifier = Modifier.riseIn(1)) {
                NavRow(
                    Icons.Rounded.Shield,
                    "Blocked apps",
                    if (blocked == 1) "1 app blocked during focus" else "$blocked apps blocked during focus",
                    iconTint = p.primary,
                ) {
                    onDismiss()
                    vm.selectTab(MainTab.BLOCKS)
                }
                GroupDivider()
                NavRow(
                    Icons.Rounded.MusicNote,
                    "Background sounds",
                    if (settings.soundVolumes.isEmpty()) "Off" else "${settings.soundVolumes.size} playing",
                    onClick = onOpenSounds,
                )
            }

            Text("Routines — one tap sets everything up", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
            Row(
                Modifier.riseIn(2).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RoutinePresets.all.forEach { preset ->
                    ChoiceChip(preset.name, settings.activeRoutineId == preset.id) { vm.applyPreset(preset) }
                }
            }

            GroupedSection(modifier = Modifier.riseIn(3)) {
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
                GroupDivider()
                NavRow(Icons.Rounded.Fullscreen, "Full screen timer", onClick = onFullScreen)
                GroupDivider()
                NavRow(Icons.Rounded.Home, "Calm home screen", "Only the essentials") {
                    onDismiss()
                    vm.setFocusHomeOpen(true)
                }
            }

            RegainPrimaryButton(
                text = when {
                    timer.isRunning -> "Done"
                    timer.phase == TimerPhase.PAUSED -> "Resume"
                    else -> "Start focus"
                },
                onClick = if (timer.isRunning) onDismiss else onStart,
                accentStart = if (timer.protectionMode == FocusProtectionMode.STRICT) p.proGold else p.primary,
                glow = !timer.isRunning,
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
