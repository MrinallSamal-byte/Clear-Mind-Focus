package com.regain.clone.ui.screens.focus

import com.regain.clone.ui.components.RollingText
import androidx.compose.foundation.background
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.regain.clone.data.engine.BurnoutStatus
import com.regain.clone.data.model.FocusProtectionMode
import com.regain.clone.data.model.RegaMood
import com.regain.clone.data.model.TimerMode
import com.regain.clone.data.model.TimerPhase
import com.regain.clone.ui.components.GroupDivider
import com.regain.clone.ui.components.GroupedSection
import com.regain.clone.ui.components.RegaMascot
import com.regain.clone.ui.components.ChoiceChip
import com.regain.clone.ui.components.NavRow
import com.regain.clone.ui.components.NoticeBar
import com.regain.clone.data.model.MainTab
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

    var showSoundsSheet by remember { mutableStateOf(false) }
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

    val isPaused = timer.phase == TimerPhase.PAUSED
    val isStrictMode = timer.protectionMode == FocusProtectionMode.STRICT

    // Strict cannot be stopped once it runs, so it still gets a last look before starting.
    val start = {
        when {
            isPaused || isBreak -> vm.startTimer()
            isStrictMode -> showSetupSheet = true
            else -> {
                vm.startTimer()
                showZenFullscreen = true
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 20.dp,
            end = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Who you are, how far today has got, and the streak. Details live in Insights.
        item(key = "header") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { vm.selectTab(MainTab.INSIGHTS) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RegaMascot(mood = regaMood, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                isStrictActive -> "Strict mode is on"
                                timer.isRunning && isBreak -> "Take a breath"
                                timer.isRunning -> "Focusing"
                                metrics.todayFocusMinutes >= settings.dailyFocusGoalMinutes -> "Daily goal done"
                                settings.userName == "Focus Explorer" -> "Ready to focus?"
                                else -> "Ready, ${settings.userName.substringBefore(' ')}?"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = p.textPrimary,
                        )
                        Text(
                            "${TimeFormatters.formatDurationShort(metrics.todayFocusMinutes)} of ${TimeFormatters.formatDurationShort(settings.dailyFocusGoalMinutes)} today",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textMuted,
                        )
                    }
                    if (metrics.currentStreak > 0) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "Streak", tint = p.warning, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (metrics.currentStreak == 1) "1 day" else "${metrics.currentStreak} days",
                            style = MaterialTheme.typography.labelLarge,
                            color = p.textPrimary,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { goalPct },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                    color = p.primary,
                    trackColor = p.surfaceBorder,
                    drawStopIndicator = {},
                    gapSize = 0.dp,
                )
            }
        }

        // Heads-ups only appear when there is something to say.
        if (!timer.isRunning) {
            if (metrics.streakAtRisk) {
                item(key = "streak") {
                    val nowDate = LocalDate.now()
                    val monthKey = nowDate.year * 100 + nowDate.monthValue
                    val availableFreezes = if (settings.streakFreezeResetMonthKey != monthKey) 2 else settings.streakFreezesRemaining
                    NoticeBar(
                        title = "Your streak ends tonight",
                        message = "Focus for 5 minutes, or use a freeze ($availableFreezes left).",
                        accent = p.warning,
                        actionLabel = "Freeze",
                        onClick = { vm.useStreakFreezeForToday() },
                    )
                }
            }
            if (settings.burnoutGuardEnabled && burnout.status != BurnoutStatus.HEALTHY) {
                item(key = "burnout") {
                    val canApply = burnout.status == BurnoutStatus.LOWER_GOAL || burnout.status == BurnoutStatus.STRETCH_GOAL
                    NoticeBar(
                        title = burnout.headline,
                        message = burnout.recommendation,
                        accent = p.secondary,
                        actionLabel = if (canApply) "Apply" else null,
                        onClick = if (canApply) ({ vm.applySuggestedGoal(burnout.suggestedGoalMinutes) }) else null,
                    )
                }
            }
            if (settings.targetExamName.isNotBlank() && settings.targetExamEpochDay > 0L) {
                item(key = "exam") {
                    val daysLeft = (settings.targetExamEpochDay - LocalDate.now().toEpochDay()).coerceAtLeast(0)
                    NoticeBar(
                        title = settings.targetExamName,
                        message = "",
                        accent = p.secondary,
                        actionLabel = if (daysLeft == 0L) "Today" else "$daysLeft days left",
                        onClick = { showExamDialog = true },
                    )
                }
            }
            item(key = "mode") {
                RegainSegmentedControl(
                    options = TimerMode.entries,
                    selected = timer.mode,
                    labelOf = { it.label },
                    onSelect = { vm.selectTimerMode(it) },
                )
            }
        }

        // The timer: what you're working on, the clock, and how long.
        item(key = "timer") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val activeSubject = subjects.firstOrNull { it.id == timer.subjectId }
                val subjColor = Color(activeSubject?.colorHex ?: 0xFF22E58B)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button) { showSubjectSheet = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(subjColor))
                    Spacer(Modifier.width(8.dp))
                    Text(timer.subjectName, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    if (timer.tag.isNotBlank()) {
                        Text(" · ${timer.tag}", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    }
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.Rounded.ExpandMore, contentDescription = "Change subject", tint = p.textMuted, modifier = Modifier.size(18.dp))
                }

                Spacer(Modifier.height(12.dp))

                RingTimerCanvas(
                    progress = ringProgress,
                    isStrict = isStrictMode,
                    isBreak = isBreak,
                    size = 264.dp,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RollingText(
                            text = TimeFormatters.formatClock(displaySeconds),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 64.sp,
                                lineHeight = 70.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = p.textPrimary,
                        )
                        val status = when {
                            isStrictActive -> "Strict lock"
                            isPaused -> "Paused"
                            isBreak -> timer.phase.label
                            timer.mode == TimerMode.POMODORO -> "Round ${timer.completedPomodoros + 1} · ${settings.pomodoroShortBreakMinutes}m break"
                            timer.mode == TimerMode.STOPWATCH && timer.lapSeconds.isNotEmpty() -> "Lap ${TimeFormatters.formatClock(timer.lapSeconds.first())}"
                            else -> ""
                        }
                        if (status.isNotEmpty()) {
                            Text(
                                status,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isStrictActive) p.proGold else p.textMuted,
                            )
                        }
                    }
                }

                if (!timer.isRunning && timer.mode != TimerMode.STOPWATCH) {
                    Spacer(Modifier.height(16.dp))
                    val quickMinutes = listOf(15, 25, 45, 60, 90)
                    val isCustom = quickMinutes.none { timer.totalSeconds == it * 60 }
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        quickMinutes.forEach { mins ->
                            ChoiceChip("${mins}m", timer.totalSeconds == mins * 60) { vm.setTimerDurationMinutes(mins) }
                        }
                        ChoiceChip(if (isCustom) "${timer.totalSeconds / 60}m" else "Other", isCustom) { showDurationSheet = true }
                    }
                }
            }
        }

        // Primary CTA Row
        item(key = "actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!timer.isRunning) {
                    RegainPrimaryButton(
                        text = when {
                            timer.phase == TimerPhase.PAUSED -> "Resume"
                            isBreak -> "Start break"
                            timer.protectionMode == FocusProtectionMode.STRICT -> "Lock & start"
                            else -> "Start focus"
                        },
                        leadingIcon = if (timer.protectionMode == FocusProtectionMode.STRICT) Icons.Rounded.Lock else Icons.Rounded.PlayArrow,
                        accentStart = if (timer.protectionMode == FocusProtectionMode.STRICT) p.proGold else p.primary,
                        onClick = { start() },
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
                        Text("Strict lock is on", color = p.proGold, fontWeight = FontWeight.Medium)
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

        if (timer.isRunning) {
            item(key = "fullscreen") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = { showZenFullscreen = true }) {
                        Text("Full screen", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
                    }
                }
            }
        }

        // Everything else about a session sits behind one row.
        item(key = "options") {
            val blocking = when (timer.protectionMode) {
                FocusProtectionMode.NORMAL -> "No app blocking"
                FocusProtectionMode.FOCUS -> "Blocks apps"
                FocusProtectionMode.STRICT -> "Strict lock"
            }
            val sounds = when (val n = settings.soundVolumes.size) {
                0 -> "sounds off"
                1 -> "1 sound on"
                else -> "$n sounds on"
            }
            GroupedSection {
                NavRow(Icons.Rounded.Tune, "Session options", "$blocking · $sounds") { showSetupSheet = true }
                if (tasks.isEmpty()) {
                    GroupDivider()
                    NavRow(Icons.Rounded.Add, "Add a task", "Optional to-do for your sessions") { showTaskDialog = true }
                }
            }
        }

        if (tasks.isNotEmpty()) {
            item(key = "tasks") {
                GroupedSection(
                    title = "Tasks · ${tasks.count { it.isDone }} of ${tasks.size} done",
                    trailing = {
                        TextButton(onClick = { showTaskDialog = true }) {
                            Text("Add", style = MaterialTheme.typography.labelLarge, color = p.primary)
                        }
                    },
                ) {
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
                                Text("${task.completedPomodoros} of ${task.targetPomodoros} sessions", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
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
            onOpenSounds = { showSoundsSheet = true },
            onFullScreen = {
                showSetupSheet = false
                showZenFullscreen = true
            },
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
