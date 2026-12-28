package com.regain.clone.ui.screens.focus

import com.regain.clone.ui.components.twinkle
import com.regain.clone.ui.components.RollingText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.regain.clone.data.engine.BurnoutStatus
import com.regain.clone.data.engine.RoutinePresets
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.RegaMood
import com.regain.clone.data.model.TimerMode
import com.regain.clone.data.model.TimerPhase
import com.regain.clone.ui.components.GlassCard
import com.regain.clone.ui.components.GoalProgressRing
import com.regain.clone.ui.components.GroupDivider
import com.regain.clone.ui.components.GroupedSection
import com.regain.clone.ui.components.ProBadge
import com.regain.clone.ui.components.RegaMascot
import com.regain.clone.ui.components.RegainPrimaryButton
import com.regain.clone.ui.components.RegainSegmentedControl
import com.regain.clone.ui.components.RingTimerCanvas
import com.regain.clone.ui.components.StatusPill
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.viewmodel.RegainViewModel
import com.regain.clone.util.TimeFormatters
import java.time.LocalDate

@Composable
fun FocusScreen(
    vm: RegainViewModel,
    contentPadding: PaddingValues,
) {
    val p = RegainColors.palette
    val settings by vm.settings.collectAsState()
    val timer by vm.timerState.collectAsState()
    val metrics by vm.metrics.collectAsState()
    val subjects by vm.subjects.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val completedSummary by vm.completedSummary.collectAsState()
    val burnout by vm.burnoutAssessment.collectAsState()
    val world by vm.focusWorld.collectAsState()

    var showSoundsSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showSubjectSheet by remember { mutableStateOf(false) }
    var showDurationSheet by remember { mutableStateOf(false) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var showZenFullscreen by remember { mutableStateOf(false) }
    var showEmergencyExit by remember { mutableStateOf(false) }
    var showExamDialog by remember { mutableStateOf(false) }
    var showSetupSheet by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }

    val displaySeconds = if (timer.mode == TimerMode.STOPWATCH) timer.elapsedSeconds else timer.remainingSeconds
    val ringProgress = when {
        timer.mode == TimerMode.STOPWATCH -> ((timer.elapsedSeconds % 3600) / 3600f)
        timer.totalSeconds > 0 -> 1f - (timer.remainingSeconds.toFloat() / timer.totalSeconds.toFloat())
        else -> 0f
    }
    val goalPct = (metrics.todayFocusMinutes.toFloat() / settings.dailyFocusGoalMinutes.coerceAtLeast(15)).coerceIn(0f, 1f)
    val isStrictActive = timer.protectionMode == FocusProtectionMode.STRICT && settings.isProUnlocked && timer.isRunning
    val isBreak = timer.phase == TimerPhase.SHORT_BREAK || timer.phase == TimerPhase.LONG_BREAK
    val scoreColor = when {
        metrics.focusScore >= 75 -> p.primary
        metrics.focusScore >= 45 -> p.warning
        else -> p.danger
    }

    val regaMood = when {
        isStrictActive -> RegaMood.SHIELD
        isBreak -> RegaMood.SLEEPING
        timer.isRunning -> RegaMood.FOCUSING
        metrics.todayFocusMinutes >= settings.dailyFocusGoalMinutes -> RegaMood.HAPPY
        else -> RegaMood.IDLE
    }

    // A countdown in focus is worth a second thought; stopwatches and breaks stop at once.
    val requestStop = {
        if (timer.mode != TimerMode.STOPWATCH && !isBreak && !isStrictActive) confirmStop = true else vm.stopTimer()
    }

    if (showZenFullscreen) {
        // Close the session view once the session it was showing has ended.
        var sawSession by remember { mutableStateOf(false) }
        LaunchedEffect(timer.phase, timer.isRunning, completedSummary) {
            if (timer.isRunning) sawSession = true
            else if (completedSummary != null || (sawSession && timer.phase == TimerPhase.IDLE)) showZenFullscreen = false
        }
        FocusSessionScreen(
            timer = timer,
            progress = ringProgress,
            mood = regaMood,
            isStrictLocked = isStrictActive,
            onDismiss = { showZenFullscreen = false },
            onTogglePlay = { if (timer.isRunning) vm.pauseTimer() else vm.startTimer() },
            onStop = requestStop,
            onOpenSounds = { showSoundsSheet = true },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 20.dp,
            end = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = p.warning, modifier = Modifier.size(16.dp).twinkle(p.warning))
                    Text("${metrics.currentStreak}d", style = MaterialTheme.typography.labelLarge, color = p.textPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Score", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    Text("${metrics.focusScore}", style = MaterialTheme.typography.labelLarge, color = scoreColor)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProBadge(
                        unlocked = settings.isProUnlocked,
                        label = if (settings.isProUnlocked) "PRO" else "UPGRADE",
                        onClick = { vm.openPaywall() },
                    )
                    IconButton(
                        onClick = { showThemeSheet = true },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Themes", tint = p.textSecondary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Streak-at-Risk Safeguard Banner
        if (metrics.streakAtRisk) {
            item {
                val nowDate = LocalDate.now()
                val monthKey = nowDate.year * 100 + nowDate.monthValue
                val availableFreezes = if (settings.streakFreezeResetMonthKey != monthKey) 2 else settings.streakFreezesRemaining
                GlassCard(
                    contentPadding = 14.dp,
                    backgroundColor = p.warning.copy(alpha = 0.08f),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Streak at risk (${metrics.currentStreak}d)", style = MaterialTheme.typography.titleMedium, color = p.warning, fontWeight = FontWeight.Medium)
                            Text("Focus 5m tonight or spend a freeze ($availableFreezes left).", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        }
                        TextButton(onClick = { vm.useStreakFreezeForToday() }) {
                            Text("Freeze", color = p.secondary, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        // Mode Segmented Control (Timer | Pomodoro | Stopwatch)
        item {
            RegainSegmentedControl(
                options = TimerMode.entries,
                selected = timer.mode,
                labelOf = { it.label },
                onSelect = { vm.selectTimerMode(it) },
                enabled = !timer.isRunning,
            )
        }

        // Hero Chronometer Section
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Subject & Config pill row
                val activeSubject = subjects.firstOrNull { it.id == timer.subjectId }
                val subjColor = Color(activeSubject?.colorHex ?: 0xFF22E58B)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, p.surfaceBorder, RoundedCornerShape(50))
                            .clickable { showSubjectSheet = true }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(subjColor))
                        Spacer(Modifier.width(7.dp))
                        Text(timer.subjectName, style = MaterialTheme.typography.labelLarge, color = p.textPrimary)
                        if (timer.tag.isNotBlank()) {
                            Text(" · ${timer.tag}", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                        }
                    }
                    if (timer.mode != TimerMode.STOPWATCH && !timer.isRunning) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .border(1.dp, p.surfaceBorder, RoundedCornerShape(50))
                                .clickable { showDurationSheet = true }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Tune, null, tint = p.textSecondary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Setup", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                RingTimerCanvas(
                    progress = ringProgress,
                    isStrict = timer.protectionMode == FocusProtectionMode.STRICT,
                    isBreak = isBreak,
                    size = 264.dp,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        StatusPill(
                            text = when {
                                isStrictActive -> "Strict lock"
                                timer.phase == TimerPhase.PAUSED -> "Paused"
                                isBreak -> timer.phase.label
                                timer.isRunning -> "Deep focus"
                                else -> timer.mode.label
                            },
                            color = when {
                                isStrictActive -> p.proGold
                                isBreak -> p.secondary
                                timer.isRunning -> p.primary
                                else -> p.textMuted
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        RollingText(
                            text = TimeFormatters.formatClock(displaySeconds),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 64.sp,
                                lineHeight = 70.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = p.textPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when {
                                timer.mode == TimerMode.POMODORO -> "Round ${timer.completedPomodoros + 1} · ${settings.pomodoroShortBreakMinutes}m break"
                                timer.mode == TimerMode.STOPWATCH && timer.lapSeconds.isNotEmpty() -> "Lap ${TimeFormatters.formatClock(timer.lapSeconds.first())}"
                                else -> "${metrics.todayBlocksCount} distractions blocked"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textMuted,
                        )
                    }
                }

                if (!timer.isRunning && timer.mode != TimerMode.STOPWATCH) {
                    Spacer(Modifier.height(20.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(listOf(15, 25, 45, 50, 60, 90, 120)) { mins ->
                            val selected = timer.totalSeconds == mins * 60
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) p.primaryDim else Color.Transparent)
                                    .clickable { vm.setTimerDurationMinutes(mins) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    "${mins}m",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = if (selected) p.primary else p.textMuted,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary CTA Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!timer.isRunning) {
                    RegainPrimaryButton(
                        text = when {
                            timer.phase == TimerPhase.PAUSED -> "Resume Session"
                            isBreak -> "Start Break"
                            timer.protectionMode == FocusProtectionMode.STRICT -> "Lock & Start Focus"
                            else -> "Start Focus"
                        },
                        leadingIcon = if (timer.protectionMode == FocusProtectionMode.STRICT) Icons.Rounded.Lock else Icons.Rounded.PlayArrow,
                        accentStart = if (timer.protectionMode == FocusProtectionMode.STRICT) p.proGold else p.primary,
                        onClick = {
                            if (timer.phase == TimerPhase.PAUSED || isBreak) vm.startTimer() else showSetupSheet = true
                        },
                        modifier = Modifier.weight(1f),
                        height = 56.dp,
                        glow = true,
                    )
                    if (timer.phase == TimerPhase.PAUSED) {
                        IconButton(
                            onClick = { requestStop() },
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.surface),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "End", tint = p.danger)
                        }
                    }
                } else if (isStrictActive) {
                    OutlinedButton(
                        onClick = { showEmergencyExit = true },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, null, tint = p.proGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Strict Mode Locked", color = p.proGold, fontWeight = FontWeight.Medium)
                    }
                } else {
                    RegainPrimaryButton(
                        text = "Pause",
                        leadingIcon = Icons.Rounded.Pause,
                        accentStart = p.surfaceElevated,
                        contentColor = p.textPrimary,
                        onClick = { vm.pauseTimer() },
                        modifier = Modifier.weight(1f),
                        height = 56.dp,
                    )
                    if (timer.mode == TimerMode.STOPWATCH) {
                        IconButton(
                            onClick = { vm.recordStopwatchLap() },
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.surface),
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = "Lap", tint = p.secondary)
                        }
                    }
                    IconButton(
                        onClick = { requestStop() },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(p.surface),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "End", tint = p.danger)
                    }
                }
            }
        }

        // Protection Mode Segmented Control (Normal | Focus | Strict)
        item {
            RegainSegmentedControl(
                options = FocusProtectionMode.entries,
                selected = timer.protectionMode,
                labelOf = { it.label },
                onSelect = { vm.selectProtectionMode(it) },
                enabled = !timer.isRunning,
                accentColor = if (timer.protectionMode == FocusProtectionMode.STRICT) p.proGold else p.primary,
                leadingIcon = { mode, sel ->
                    if (mode == FocusProtectionMode.STRICT) {
                        Icon(
                            Icons.Rounded.Lock,
                            null,
                            tint = if (sel) p.proGold else p.textMuted,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                },
            )
        }

        // Quick tools (incl. Minimalist Focus Home)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                DockToolItem(Icons.Rounded.MusicNote, if (settings.soundVolumes.isEmpty()) "Sounds" else "${settings.soundVolumes.size} On", settings.soundVolumes.isNotEmpty(), Modifier.weight(1f)) { showSoundsSheet = true }
                DockToolItem(Icons.Rounded.PictureInPictureAlt, "Bubble", settings.floatingBubbleEnabled, Modifier.weight(1f)) { vm.toggleFloatingBubble(!settings.floatingBubbleEnabled) }
                DockToolItem(Icons.Rounded.Contrast, "Gray", settings.grayscaleOverlayEnabled, Modifier.weight(1f)) { vm.toggleGrayscaleOverlay(!settings.grayscaleOverlayEnabled) }
                DockToolItem(Icons.Rounded.ScreenRotation, "Flip", settings.flipToFocusEnabled, Modifier.weight(1f)) { vm.updateSettings { it.copy(flipToFocusEnabled = !it.flipToFocusEnabled) } }
                DockToolItem(Icons.Rounded.Home, "Calm", false, Modifier.weight(1f)) { vm.setFocusHomeOpen(true) }
                DockToolItem(Icons.Rounded.Fullscreen, "Zen", false, Modifier.weight(1f)) { showZenFullscreen = true }
            }
        }

        // One-tap Smart Routine Presets
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RoutinePresets.all, key = { it.id }) { preset ->
                    val active = settings.activeRoutineId == preset.id
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) p.primaryDim else Color.Transparent)
                            .border(1.dp, if (active) p.primaryDim else p.surfaceBorder, RoundedCornerShape(50))
                            .clickable { vm.applyPreset(preset) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(preset.name, style = MaterialTheme.typography.labelMedium, color = if (active) p.primary else p.textSecondary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Compact Daily Goal + Rega Status Ribbon
        item {
            GlassCard(contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GoalProgressRing(
                        progress = goalPct,
                        size = 52.dp,
                        strokeWidth = 5.dp,
                        color = p.primary,
                        centerText = "${(goalPct * 100).toInt()}%",
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                isStrictActive -> "Strict Mode Engaged"
                                timer.isRunning -> "Focusing · ${timer.subjectName}"
                                isBreak -> "Take a calm breath"
                                metrics.todayFocusMinutes >= settings.dailyFocusGoalMinutes -> "Daily goal complete!"
                                settings.userName == "Focus Explorer" -> "Ready to lock in?"
                                else -> "Ready to lock in, ${settings.userName.substringBefore(' ')}?"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = p.textPrimary,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${TimeFormatters.formatDurationShort(metrics.todayFocusMinutes)} of ${TimeFormatters.formatDurationShort(settings.dailyFocusGoalMinutes)} · ${metrics.leagueTier.label} League · Lv ${metrics.level}",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textMuted,
                        )
                    }
                    RegaMascot(mood = regaMood, size = 46.dp)
                }
            }
        }

        // Burnout Guard compassionate banner
        if (settings.burnoutGuardEnabled && burnout.status != BurnoutStatus.HEALTHY) {
            item {
                GlassCard(
                    contentPadding = 12.dp,
                    backgroundColor = p.secondary.copy(alpha = 0.08f),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(burnout.headline, style = MaterialTheme.typography.titleMedium, color = p.secondary, fontWeight = FontWeight.Medium)
                            Text(burnout.recommendation, style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                        }
                        if (burnout.status == BurnoutStatus.LOWER_GOAL || burnout.status == BurnoutStatus.STRETCH_GOAL) {
                            TextButton(onClick = { vm.applySuggestedGoal(burnout.suggestedGoalMinutes) }) {
                                Text("Apply", color = p.primary, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        // Target Exam Countdown Ribbon
        if (settings.targetExamName.isNotBlank() && settings.targetExamEpochDay > 0L) {
            val daysLeft = (settings.targetExamEpochDay - LocalDate.now().toEpochDay()).coerceAtLeast(0)
            item {
                GlassCard(
                    contentPadding = 12.dp,
                    onClick = { showExamDialog = true },
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Target countdown", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                            Text(settings.targetExamName, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        }
                        Text(
                            if (daysLeft == 0L) "TODAY" else "${daysLeft}d",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            color = p.secondary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // Mini Focus World Companion Sanctuary ribbon
        item {
            GlassCard(contentPadding = 12.dp, onClick = { vm.selectTab(com.regain.clone.data.model.MainTab.INSIGHTS) }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Focus World · ${world.stageName} (Lv ${world.stageLevel})", style = MaterialTheme.typography.labelLarge, color = p.textPrimary)
                        Text("${world.floraEmojis.take(8).joinToString(" ")}  ·  ${world.totalSeeds} seeds", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    }
                    Text("${world.treesGrown} 🌳", style = MaterialTheme.typography.titleMedium, color = p.textPrimary, fontWeight = FontWeight.Medium)
                }
            }
        }

        // Focus Planner grouped list
        item {
            GroupedSection(
                title = "Focus Planner · ${tasks.count { it.isDone }}/${tasks.size} done",
                trailing = {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showTaskDialog = true }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = p.primary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Add", style = MaterialTheme.typography.labelMedium, color = p.primary, fontWeight = FontWeight.Medium)
                    }
                },
            ) {
                if (tasks.isEmpty()) {
                    Text(
                        "Add a task to track pomodoros against your daily goals.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textMuted,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    tasks.forEachIndexed { idx, task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.linkTaskToTimer(task) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { vm.toggleTaskDone(task) }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = if (task.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Toggle",
                                    tint = if (task.isDone) p.primary else p.textMuted,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.bodyLarge, color = if (task.isDone) p.textMuted else p.textPrimary)
                                Text("${task.completedPomodoros}/${task.targetPomodoros} pomodoros", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            }
                            if (timer.linkedTaskId == task.id) StatusPill("Active", p.primary)
                            IconButton(onClick = { vm.deleteTask(task) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = p.textMuted.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                            }
                        }
                        if (idx < tasks.lastIndex) GroupDivider(startInset = 50.dp)
                    }
                }
            }
        }
    }

    if (showSetupSheet) {
        FocusSetupSheet(
            vm = vm,
            onStart = {
                showSetupSheet = false
                vm.startTimer()
                showZenFullscreen = true
            },
            onDismiss = { showSetupSheet = false },
        )
    }
    if (confirmStop) {
        GiveUpSheet(
            remaining = TimeFormatters.formatClock(timer.remainingSeconds),
            onStay = { confirmStop = false },
            onStop = { confirmStop = false; vm.stopTimer() },
        )
    }
    if (showSoundsSheet) {
        SoundMixerDialog(settings, { t, v -> vm.setSoundVolume(t, v) }, { vm.clearAllSounds() }) { showSoundsSheet = false }
    }
    if (showThemeSheet) {
        ThemePickerDialog(settings, { vm.selectTheme(it) }) { showThemeSheet = false }
    }
    if (showSubjectSheet) {
        SubjectPickerDialog(
            subjects = subjects,
            activeSubjectId = timer.subjectId,
            activeTag = timer.tag,
            isPro = settings.isProUnlocked,
            onSelect = { vm.selectSubject(it) },
            onUpdateTag = { vm.updateSessionTag(it) },
            onAddSubject = { name, emoji, color -> vm.addOrUpdateSubject(name, emoji, color, 300) },
            onDeleteSubject = { vm.deleteSubject(it) },
            onDismiss = { showSubjectSheet = false },
        )
    }
    if (showDurationSheet) {
        PomodoroConfigDialog(
            settings = settings,
            onSave = { timerMin, focusMin, shortMin, longMin, cycles ->
                vm.updateSettings {
                    it.copy(
                        defaultTimerMinutes = timerMin,
                        pomodoroFocusMinutes = focusMin,
                        pomodoroShortBreakMinutes = shortMin,
                        pomodoroLongBreakMinutes = longMin,
                        pomodoroCyclesBeforeLong = cycles,
                    )
                }
                vm.setTimerDurationMinutes(if (timer.mode == TimerMode.POMODORO) focusMin else timerMin)
                showDurationSheet = false
            },
            onDismiss = { showDurationSheet = false },
        )
    }
    if (showTaskDialog) {
        AddTaskDialog(subjects, { title, subjId, pomos -> vm.addTask(title, subjId, pomos, 1); showTaskDialog = false }) { showTaskDialog = false }
    }
    if (showEmergencyExit) {
        EmergencyStrictExitDialog(settings.requireEmergencyVowPhrase, { showEmergencyExit = false; vm.emergencyStopStrictTimer() }) { showEmergencyExit = false }
    }
    if (showExamDialog) {
        TargetExamDialog(
            initialName = settings.targetExamName,
            initialDays = if (settings.targetExamEpochDay > 0L) (settings.targetExamEpochDay - LocalDate.now().toEpochDay()).toInt().coerceIn(1, 365) else 30,
            onSave = { name, days -> vm.setTargetExam(name, days); showExamDialog = false },
            onDismiss = { showExamDialog = false },
        )
    }
    completedSummary?.let { summary ->
        SessionCompleteDialog(summary) { rating, note -> vm.dismissCompletedSummary(rating, note) }
    }
}

@Composable
private fun DockToolItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val p = RegainColors.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) p.primaryDim else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = if (active) p.primary else p.textSecondary, modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) p.primary else p.textMuted, maxLines = 1)
    }
}
