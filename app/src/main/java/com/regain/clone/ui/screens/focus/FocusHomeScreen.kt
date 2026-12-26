package com.regain.clone.ui.screens.focus

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.regain.clone.data.model.InstalledAppInfo
import com.regain.clone.data.model.TimerMode
import com.regain.clone.ui.components.AppIconBadge
import com.regain.clone.ui.components.GlassCard
import com.regain.clone.ui.components.StatusPill
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.viewmodel.RegainViewModel
import com.regain.clone.util.TimeFormatters
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Minimalist Phone / Light Phone style calm launcher screen inside Regain.
 * Exposes only essential user-picked tools + live timer & daily Focus Score.
 */
@Composable
fun FocusHomeOverlay(
    vm: RegainViewModel,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val timer by vm.timerState.collectAsState()
    val metrics by vm.metrics.collectAsState()
    val apps by vm.installedApps.collectAsState()

    var clockText by remember { mutableStateOf(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))) }
    var showPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            delay(15_000L)
        }
    }

    val essentials: List<InstalledAppInfo> = remember(apps, settings.focusHomeEssentialPackages) {
        if (settings.focusHomeEssentialPackages.isNotEmpty()) {
            apps.filter { it.packageName in settings.focusHomeEssentialPackages }
        } else {
            val defaults = setOf("dialer", "phone", "messaging", "messages", "camera", "maps", "calendar", "notes", "clock")
            apps.filter { app ->
                val l = app.appName.lowercase()
                defaults.any { l.contains(it) }
            }.take(6)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(p.background)
                .padding(horizontal = 28.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = p.textSecondary)
                }
                StatusPill("FOCUS HOME · SCORE ${metrics.focusScore}", p.primary)
                IconButton(onClick = { showPicker = true }) {
                    Icon(Icons.Rounded.Edit, "Choose Apps", tint = p.textSecondary)
                }
            }

            // Minimalist Clock & Live Timer
            Column(Modifier.fillMaxWidth()) {
                Text(
                    clockText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 72.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = p.textPrimary,
                )
                Spacer(Modifier.height(6.dp))
                val secs = if (timer.mode == TimerMode.STOPWATCH) timer.elapsedSeconds else timer.remainingSeconds
                Text(
                    if (timer.isRunning) "${timer.subjectName} · ${TimeFormatters.formatClock(secs)}"
                    else "${metrics.currentStreak}d streak · ${TimeFormatters.formatDurationShort(metrics.todayFocusMinutes)} today",
                    style = MaterialTheme.typography.titleMedium,
                    color = p.primary,
                )
            }

            // Calm Essential App List
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text("ESSENTIALS ONLY", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                if (essentials.isEmpty()) {
                    Text(
                        "Tap the pencil icon above to pin up to 8 calm essential apps (Phone, Notes, Maps…).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textMuted,
                    )
                } else {
                    essentials.forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(p.surface)
                                .border(1.dp, p.surfaceBorder.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                .clickable {
                                    val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                    if (launch != null) {
                                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        runCatching { context.startActivity(launch) }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIconBadge(app.appName, vm.getAppIcon(app.packageName), size = 34.dp)
                            Spacer(Modifier.width(14.dp))
                            Text(app.appName, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        }
                    }
                }
            }

            // Bottom quick action
            if (!timer.isRunning) {
                Button(
                    onClick = { vm.startTimer() },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Begin Deep Focus", fontWeight = FontWeight.Bold)
                }
            } else {
                GlassCard(contentPadding = 14.dp, onClick = onDismiss) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        Text("Return to Live Timer", color = p.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showPicker) {
        var picked by remember { mutableStateOf(settings.focusHomeEssentialPackages) }
        Dialog(onDismissRequest = { showPicker = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
                Column(Modifier.padding(18.dp).height(500.dp)) {
                    Text("Essential Focus Apps", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    Text("Choose up to 8 calm apps for Focus Home.", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(apps, key = { it.packageName }) { app ->
                            val isOn = app.packageName in picked
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isOn) p.primaryDim else p.surfaceElevated)
                                    .clickable {
                                        picked = if (isOn) picked - app.packageName
                                        else if (picked.size < 8) picked + app.packageName
                                        else picked
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(app.appName, color = p.textPrimary, modifier = Modifier.weight(1f))
                                Icon(
                                    if (isOn) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    null,
                                    tint = if (isOn) p.primary else p.textMuted,
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showPicker = false }) { Text("Cancel", color = p.textMuted) }
                        Button(onClick = {
                            vm.updateSettings { it.copy(focusHomeEssentialPackages = picked) }
                            showPicker = false
                        }) { Text("Save") }
                    }
                }
            }
        }
    }
}
