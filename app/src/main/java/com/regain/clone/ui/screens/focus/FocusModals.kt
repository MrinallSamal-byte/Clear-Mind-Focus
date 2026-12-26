package com.regain.clone.ui.screens.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.regain.clone.data.db.SubjectEntity
import com.regain.clone.data.model.AppSettings
import com.regain.clone.data.model.RegaMood
import com.regain.clone.data.model.RegainThemeId
import com.regain.clone.data.model.SessionCompleteSummary
import com.regain.clone.data.model.SoundTrackId
import com.regain.clone.data.model.TimerMode
import com.regain.clone.data.model.TimerRuntimeState
import com.regain.clone.ui.components.ConfettiBurst
import com.regain.clone.ui.components.ProBadge
import com.regain.clone.ui.components.RegaMascot
import com.regain.clone.ui.components.RegainPrimaryButton
import com.regain.clone.ui.components.RegainScreenBackdrop
import com.regain.clone.ui.components.RegainSlider
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.util.TimeFormatters

@Composable
fun SoundMixerDialog(
    settings: AppSettings,
    onSetVolume: (SoundTrackId, Float) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(max = 600.dp),
            shape = RoundedCornerShape(24.dp),
            color = p.surface,
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Focus Soundscapes", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                        Text("Mix multiple synthesized ambient layers offline", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    }
                    Row {
                        TextButton(onClick = onClearAll) { Text("Mute", color = p.warning) }
                        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = p.textSecondary) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f, fill = false)) {
                    items(SoundTrackId.entries) { track ->
                        val vol = settings.soundVolumes[track.name] ?: 0f
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (vol > 0.01f) p.primaryDim.copy(alpha = 0.45f) else p.surfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(track.label, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    Spacer(Modifier.width(6.dp))
                                    Text(track.category, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                }
                                if (track.isPro) ProBadge(unlocked = settings.isProUnlocked)
                            }
                            RegainSlider(
                                value = vol,
                                onValueChange = { onSetVolume(track, it) },
                                accentColor = p.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ThemePickerDialog(
    settings: AppSettings,
    onSelectTheme: (RegainThemeId) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(max = 580.dp),
            shape = RoundedCornerShape(24.dp),
            color = p.surface,
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Themes & Wallpapers", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = p.textSecondary) }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RegainThemeId.entries) { id ->
                        val selected = settings.activeTheme == id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(id.previewBgHex))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color(id.previewPrimaryHex) else p.surfaceBorder,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { onSelectTheme(id) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(id.previewPrimaryHex)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    id.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (id == RegainThemeId.PAPER_SEPIA) Color(0xFF1D1B16) else Color.White,
                                )
                                Text(
                                    id.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (id == RegainThemeId.PAPER_SEPIA) Color(0xFF5A5244) else Color(0xFFB5C3D4),
                                )
                            }
                            if (id.isPro) ProBadge(unlocked = settings.isProUnlocked)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectPickerDialog(
    subjects: List<SubjectEntity>,
    activeSubjectId: String,
    activeTag: String,
    isPro: Boolean,
    onSelect: (SubjectEntity) -> Unit,
    onUpdateTag: (String) -> Unit,
    onAddSubject: (String, String, Long) -> Unit,
    onDeleteSubject: (SubjectEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var newName by remember { mutableStateOf("") }
    var newEmoji by remember { mutableStateOf("📘") }
    var tagInput by remember { mutableStateOf(activeTag) }
    val paletteColors = listOf(0xFF22E58B, 0xFF60A5FA, 0xFFC084FC, 0xFFF59E0B, 0xFFFB7185, 0xFF2DD4BF)
    var chosenColor by remember { mutableLongStateOf(paletteColors.first()) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(max = 620.dp),
            shape = RoundedCornerShape(24.dp),
            color = p.surface,
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Subjects & Tags", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = p.textSecondary) }
                }

                OutlinedTextField(
                    value = tagInput,
                    onValueChange = {
                        tagInput = it
                        onUpdateTag(it)
                    },
                    label = { Text("Optional session tag (e.g. Chapter 4, Mock Test)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(subjects, key = { it.id }) { s ->
                        val selected = s.id == activeSubjectId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color(s.colorHex).copy(alpha = 0.18f) else p.surfaceElevated)
                                .border(1.dp, if (selected) Color(s.colorHex) else p.surfaceBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelect(s)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.emoji, fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(s.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, modifier = Modifier.weight(1f))
                            if (!s.isDefault) {
                                IconButton(onClick = { onDeleteSubject(s) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, null, tint = p.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New subject") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onAddSubject(newName, newEmoji, chosenColor)
                                newName = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                    ) {
                        Icon(Icons.Rounded.Add, null)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("📘", "⚛️", "📐", "💻", "🧪", "📖", "🎯").forEach { em ->
                        Text(
                            em,
                            fontSize = 18.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (newEmoji == em) p.primaryDim else Color.Transparent)
                                .clickable { newEmoji = em }
                                .padding(4.dp),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    paletteColors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (chosenColor == hex) 2.dp else 0.dp, Color.White, CircleShape)
                                .clickable { chosenColor = hex },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (!isPro) Text("Free: 3 max", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
            }
        }
    }
}

@Composable
fun PomodoroConfigDialog(
    settings: AppSettings,
    onSave: (Int, Int, Int, Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var timerMin by remember { mutableIntStateOf(settings.defaultTimerMinutes) }
    var focusMin by remember { mutableIntStateOf(settings.pomodoroFocusMinutes) }
    var shortMin by remember { mutableIntStateOf(settings.pomodoroShortBreakMinutes) }
    var longMin by remember { mutableIntStateOf(settings.pomodoroLongBreakMinutes) }
    var cycles by remember { mutableIntStateOf(settings.pomodoroCyclesBeforeLong) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Timer & Pomodoro Setup", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                SliderRow("Countdown Timer", "${timerMin}m", timerMin.toFloat(), 5f..180f) { timerMin = (it.toInt() / 5) * 5 }
                SliderRow("Pomodoro Focus", "${focusMin}m", focusMin.toFloat(), 10f..90f) { focusMin = (it.toInt() / 5) * 5 }
                SliderRow("Short Break", "${shortMin}m", shortMin.toFloat(), 2f..20f) { shortMin = it.toInt() }
                SliderRow("Long Break", "${longMin}m", longMin.toFloat(), 10f..45f) { longMin = it.toInt() }
                SliderRow("Cycles before Long Break", "$cycles", cycles.toFloat(), 2f..8f) { cycles = it.toInt() }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                    Button(
                        onClick = { onSave(timerMin.coerceAtLeast(5), focusMin.coerceAtLeast(10), shortMin, longMin, cycles) },
                        colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                    ) { Text("Save") }
                }
            }
        }
    }
}

@Composable
private fun SliderRow(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val p = RegainColors.palette
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = p.primary)
        }
        RegainSlider(value = value, onValueChange = onChange, valueRange = range, accentColor = p.primary)
    }
}

@Composable
fun AddTaskDialog(
    subjects: List<SubjectEntity>,
    onAdd: (String, String, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var title by remember { mutableStateOf("") }
    var pomos by remember { mutableIntStateOf(2) }
    var selectedSubj by remember { mutableStateOf(subjects.firstOrNull()?.id ?: "subj_general") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Add Focus Task", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What will you finish?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Subject", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjects, key = { it.id }) { s ->
                        val picked = s.id == selectedSubj
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (picked) p.primaryDim else p.surfaceElevated)
                                .border(1.dp, if (picked) p.primary else p.surfaceBorder, RoundedCornerShape(50))
                                .clickable { selectedSubj = s.id }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text("${s.emoji} ${s.name}", style = MaterialTheme.typography.labelMedium, color = if (picked) p.primary else p.textMuted)
                        }
                    }
                }
                SliderRow("Target Pomodoros", "$pomos", pomos.toFloat(), 1f..8f) { pomos = it.toInt() }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                    Button(
                        onClick = { if (title.isNotBlank()) onAdd(title, selectedSubj, pomos) },
                        colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                    ) { Text("Add") }
                }
            }
        }
    }
}

@Composable
fun EmergencyStrictExitDialog(
    requirePhrase: Boolean,
    onConfirmExit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    val requiredPhrase = "I choose to end my strict focus session early"
    var typed by remember { mutableStateOf("") }
    val unlocked = !requirePhrase || typed.trim().equals(requiredPhrase, ignoreCase = true)

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Strict Mode Protection", style = MaterialTheme.typography.titleLarge, color = p.proGold)
                Text(
                    if (requirePhrase) "To break Strict Mode early, type this vow exactly:\n\n\"$requiredPhrase\""
                    else "Are you sure you want to break your Strict Mode commitment?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textSecondary,
                )
                if (requirePhrase) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = { Text("Type vow to unlock exit") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Stay Locked In", color = p.primary) }
                    OutlinedButton(onClick = onConfirmExit, enabled = unlocked) {
                        Text("Exit", color = if (unlocked) p.danger else p.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
fun SessionCompleteDialog(
    summary: SessionCompleteSummary,
    onSave: (Int, String) -> Unit,
) {
    val p = RegainColors.palette
    var rating by remember { mutableIntStateOf(5) }
    var note by remember { mutableStateOf("") }

    Dialog(onDismissRequest = { onSave(0, "") }) {
        Surface(shape = RoundedCornerShape(26.dp), color = p.surface) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ConfettiBurst()
                RegaMascot(mood = RegaMood.HAPPY, size = 96.dp)
                Spacer(Modifier.height(8.dp))
                Text("Session Complete! 🎉", style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${summary.durationMinutes} min · ${summary.subjectName} · +${summary.xpEarned} XP",
                    style = MaterialTheme.typography.titleMedium,
                    color = p.primary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "🔥 ${summary.streakDays}-day streak alive!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textSecondary,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                if (star <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "$star stars",
                                tint = p.proGold,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Quick reflection (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { onSave(rating, note) },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                ) {
                    Text("Claim XP & Continue", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun TargetExamDialog(
    initialName: String,
    initialDays: Int,
    onSave: (String, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var examName by remember { mutableStateOf(initialName) }
    var days by remember { mutableIntStateOf(initialDays.coerceIn(1, 365)) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Target Exam / Goal Countdown", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                OutlinedTextField(
                    value = examName,
                    onValueChange = { examName = it },
                    label = { Text("Exam or milestone (e.g. JEE, UPSC, Finals)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SliderRow("Days Remaining", "${days}d", days.toFloat(), 1f..365f) { days = it.toInt() }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onSave("", 0) }) { Text("Clear", color = p.danger) }
                    Row {
                        TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                        Button(
                            onClick = { onSave(examName, days) },
                            colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                        ) { Text("Save") }
                    }
                }
            }
        }
    }
}

@Composable
fun ZenFullscreenOverlay(
    timer: TimerRuntimeState,
    mood: RegaMood,
    isStrictLocked: Boolean,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onOpenSounds: () -> Unit,
) {
    val p = RegainColors.palette
    val secs = if (timer.mode == TimerMode.STOPWATCH) timer.elapsedSeconds else timer.remainingSeconds
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        RegainScreenBackdrop {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = onOpenSounds) { Icon(Icons.Rounded.MusicNote, null, tint = p.textSecondary) }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = p.textSecondary) }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RegaMascot(mood = mood, size = 112.dp)
                    Spacer(Modifier.height(24.dp))
                    Text(
                        TimeFormatters.formatClock(secs),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 78.sp, lineHeight = 84.sp, fontFeatureSettings = "tnum"),
                        color = p.textPrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(timer.subjectName, style = MaterialTheme.typography.headlineMedium, color = p.primary)
                }
                if (isStrictLocked) {
                    Text("Strict Mode Locked 🔒", style = MaterialTheme.typography.titleMedium, color = p.proGold)
                } else {
                    Button(
                        onClick = onTogglePlay,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = p.primaryDim, contentColor = p.primary),
                    ) {
                        Icon(if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (timer.isRunning) "Pause" else "Start")
                    }
                }
            }
        }
    }
}
