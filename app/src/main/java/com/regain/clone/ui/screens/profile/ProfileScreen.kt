package com.regain.clone.ui.screens.profile

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.regain.clone.data.model.AppSettings
import com.regain.clone.data.model.RegaMood
import com.regain.clone.service.PermissionHelper
import com.regain.clone.ui.components.GlassCard
import com.regain.clone.ui.components.GroupDivider
import com.regain.clone.ui.components.GroupedSection
import com.regain.clone.ui.components.PermissionRow
import com.regain.clone.ui.components.ProBadge
import com.regain.clone.ui.components.RegaMascot
import com.regain.clone.ui.components.RegainPrimaryButton
import com.regain.clone.ui.components.RegainSlider
import com.regain.clone.ui.components.RegainSwitch
import com.regain.clone.ui.components.SectionHeader
import com.regain.clone.ui.screens.blocks.QrPreviewDialog
import com.regain.clone.ui.screens.blocks.ToggleLine
import com.regain.clone.ui.screens.focus.ThemePickerDialog
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.viewmodel.RegainViewModel
import com.regain.clone.util.QrCodeUtil
import com.regain.clone.util.TimeFormatters

@Composable
fun ProfileScreen(
    vm: RegainViewModel,
    contentPadding: PaddingValues,
) {
    val p = RegainColors.palette
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val perms by vm.permissions.collectAsState()
    val metrics by vm.metrics.collectAsState()
    val timerState by vm.timerState.collectAsState()
    val serviceHealth by vm.serviceHealth.collectAsState()

    var showEditProfile by remember { mutableStateOf(false) }
    var showThemes by remember { mutableStateOf(false) }
    var showImportJson by remember { mutableStateOf(false) }
    var showExamDialog by remember { mutableStateOf(false) }
    var showImportPack by remember { mutableStateOf(false) }
    var qrPackBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var showQrPackDialog by remember { mutableStateOf(false) }

    val stepPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshSystemState() }
    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshSystemState() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 100.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Profile Header
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(settings.userAvatarEmoji, fontSize = 42.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(settings.userName, style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                            ProBadge(unlocked = settings.isProUnlocked, label = if (settings.isProUnlocked) "PRO" else "FREE")
                        }
                        Text("${settings.goalPreset.emoji} ${settings.goalPreset.label} · ID ${settings.userFriendCode}", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Level ${metrics.level} · ${metrics.leagueTier.label}", style = MaterialTheme.typography.labelMedium, color = p.primary)
                            Text("${metrics.totalXp} XP", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { metrics.levelProgress },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                            color = p.primary,
                            trackColor = p.surfaceBorder,
                        )
                    }
                    IconButton(onClick = { showEditProfile = true }) {
                        Icon(Icons.Rounded.Edit, null, tint = p.textSecondary)
                    }
                }
            }
        }

        // Regain Pro Card + Instant Free/Pro Switcher
        item {
            GlassCard(
                borderColor = p.proGold.copy(alpha = 0.7f),
                backgroundColor = p.proGold.copy(alpha = 0.08f),
                onClick = { vm.openPaywall() },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WorkspacePremium, null, tint = p.proGold, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (settings.isProUnlocked) "Regain Pro Active" else "Upgrade to Regain Pro",
                            style = MaterialTheme.typography.titleLarge,
                            color = p.proGold,
                        )
                        Text(settings.activePlanLabel, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    }
                    Text("View Plans", style = MaterialTheme.typography.labelLarge, color = p.proGold)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pro Features Test Toggle (Free ↔ Pro)", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                    RegainSwitch(
                        checked = settings.isProUnlocked,
                        onCheckedChange = { vm.toggleProStatus(it) },
                        activeColor = p.proGold,
                    )
                }
            }
        }

        // Permissions & Protection Center (clean Apple-style grouped rows)
        item {
            GroupedSection(
                title = "Permissions Center · ${perms.coreGrantedCount}/4 Active",
                trailing = {
                    IconButton(onClick = { vm.refreshSystemState() }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = p.primary, modifier = Modifier.size(18.dp))
                    }
                },
            ) {
                PermissionRow("Usage Access", "Real screen time & zero-Accessibility app blocking", perms.usageStatsGranted) {
                    PermissionHelper.openUsageAccessSettings(context)
                }
                GroupDivider()
                PermissionRow("Display Over Other Apps", "Block shield overlay, floating bubble & dim tint", perms.overlayGranted) {
                    PermissionHelper.openOverlaySettings(context)
                }
                GroupDivider()
                PermissionRow("Notification Listener", "Notification Shield & Digest Vault", perms.notificationListenerGranted) {
                    PermissionHelper.openNotificationListenerSettings(context)
                }
                GroupDivider()
                PermissionRow("App Notifications", "Live countdown & milestone alerts", perms.postNotificationsGranted) {
                    PermissionHelper.openAppNotificationSettings(context)
                }
                GroupDivider()
                PermissionRow("Uninstall Protection", "Device Admin guard in Strict Mode", perms.deviceAdminGranted) {
                    val strictTimerActive = timerState.isRunning &&
                        timerState.protectionMode == com.regain.clone.data.model.FocusProtectionMode.STRICT &&
                        settings.isProUnlocked
                    val lockedNow = settings.isStrictLockedNow(System.currentTimeMillis()) || strictTimerActive
                    if (perms.deviceAdminGranted && !lockedNow) {
                        PermissionHelper.disableDeviceAdmin(context)
                        vm.refreshSystemState()
                    } else {
                        PermissionHelper.requestDeviceAdmin(context)
                    }
                }
                GroupDivider()
                PermissionRow("Unrestricted Battery", "Keep timer & blocker alive", perms.batteryUnrestricted) {
                    PermissionHelper.openBatteryOptimizationSettings(context)
                }
                GroupDivider()
                PermissionRow("Do Not Disturb Policy", "Auto-DND during Deep Focus", perms.dndPolicyGranted) {
                    PermissionHelper.openDndPolicySettings(context)
                }
                GroupDivider()
                PermissionRow("Physical Activity (Steps)", "Optional Step-Walk Unlock", perms.activityRecognitionGranted) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        stepPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    }
                }
                GroupDivider()
                PermissionRow("Fine Location (Wi-Fi SSID)", "Optional Wi-Fi auto-schedules", perms.locationGranted) {
                    locPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            }
        }

        // Focus & Appearance Preferences
        item {
            GlassCard {
                Text("Focus & Display Preferences", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showThemes = true }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Palette, null, tint = p.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Active Theme", style = MaterialTheme.typography.bodyLarge, color = p.textPrimary)
                        Text(settings.activeTheme.label, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    }
                    Text("Change", color = p.primary, style = MaterialTheme.typography.labelLarge)
                }
                ToggleLine("Keep Screen On While Focusing", settings.keepScreenOn) {
                    vm.updateSettings { s -> s.copy(keepScreenOn = it) }
                }
                ToggleLine("Auto-start Breaks (Pomodoro)", settings.autoStartBreaks) {
                    vm.updateSettings { s -> s.copy(autoStartBreaks = it) }
                }
                ToggleLine("Auto-start Next Focus Cycle", settings.autoStartNextFocus) {
                    vm.updateSettings { s -> s.copy(autoStartNextFocus = it) }
                }
                ToggleLine("Completion Sound Chime", settings.completionSoundEnabled) {
                    vm.updateSettings { s -> s.copy(completionSoundEnabled = it) }
                }
                ToggleLine("Vibration Feedback", settings.vibrationEnabled) {
                    vm.updateSettings { s -> s.copy(vibrationEnabled = it) }
                }
                ToggleLine("Flip-to-Focus Detection", settings.flipToFocusEnabled) {
                    vm.updateSettings { s -> s.copy(flipToFocusEnabled = it) }
                }
                ToggleLine("Morning Focus Briefing (8:30 AM)", settings.morningBriefingEnabled) {
                    vm.updateSettings { s -> s.copy(morningBriefingEnabled = it) }
                    vm.syncDigestAlarms()
                }
                ToggleLine("Weekly Focus Wrap Digest (Sun 8 PM)", settings.weeklyDigestEnabled) {
                    vm.updateSettings { s -> s.copy(weeklyDigestEnabled = it) }
                    vm.syncDigestAlarms()
                }
                ToggleLine("Burnout Guard & Adaptive Goals", settings.burnoutGuardEnabled) {
                    vm.updateSettings { s -> s.copy(burnoutGuardEnabled = it) }
                }
                ToggleLine("Grayscale Dim Overlay (Pro)", settings.grayscaleOverlayEnabled) {
                    vm.toggleGrayscaleOverlay(it)
                }
                if (settings.grayscaleOverlayEnabled) {
                    RegainSlider(
                        value = settings.grayscaleStrength,
                        onValueChange = { vm.setGrayscaleStrength(it) },
                        valueRange = 0.2f..0.85f,
                    )
                }
                TextButton(onClick = { PermissionHelper.openGrayscaleDisplaySettings(context) }) {
                    Text("Open Android System Grayscale / Color Correction", color = p.secondary)
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily Focus Goal", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Text(TimeFormatters.formatDurationShort(settings.dailyFocusGoalMinutes), style = MaterialTheme.typography.labelLarge, color = p.primary)
                }
                RegainSlider(
                    value = settings.dailyFocusGoalMinutes.toFloat(),
                    onValueChange = { vm.updateSettings { s -> s.copy(dailyFocusGoalMinutes = (it.toInt() / 15) * 15) } },
                    valueRange = 30f..720f,
                )
            }
        }

        // Home Screen Widgets & Data Backup
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Widgets, null, tint = p.primary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Home Screen Widgets", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text("Long-press your launcher → Widgets → Regain to add the Focus Streak or Screen Time Guard widget.", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                    }
                }
            }
        }

        item {
            GlassCard {
                Text("Backup, Export & Onboarding", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            vm.exportJsonBackup { json ->
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, "Regain Backup JSON")
                                    putExtra(Intent.EXTRA_TEXT, json)
                                }
                                runCatching { context.startActivity(Intent.createChooser(send, "Export Regain Backup")) }
                                    .onFailure { vm.toast("No share app found.") }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = { showImportJson = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Upload, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import JSON")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Watchdog Status", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                    Text(
                        if (serviceHealth.usageMonitorRunning) "App Guard LIVE" else "Grant Usage Access",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (serviceHealth.usageMonitorRunning) p.primary else p.warning,
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { showExamDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (settings.targetExamName.isBlank()) "Set Target Exam / Goal Countdown"
                        else "🎯 Exam Countdown: ${settings.targetExamName}",
                        color = p.secondary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            vm.exportRulesetPackJson("${settings.userName}'s Pack", compact = true) { json ->
                                qrPackBitmap = QrCodeUtil.generateQrBitmap(json, 720)
                                showQrPackDialog = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Share Pack QR") }
                    OutlinedButton(
                        onClick = { showImportPack = true },
                        modifier = Modifier.weight(1f),
                    ) { Text("Import Pack") }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { vm.setFocusHomeOpen(true) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Open Minimalist Focus Home", color = p.primary)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { vm.replayOnboarding() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Replay Onboarding Walkthrough", color = p.textSecondary)
                }
            }
        }

        item {
            GlassCard {
                Text("100% On-Device Privacy", style = MaterialTheme.typography.titleMedium, color = p.primary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Zero Accessibility Service, zero QUERY_ALL_PACKAGES, and cloud backup disabled. INTERNET permission is declared strictly for forwarding allowed UDP port-53 DNS lookups inside the opt-in Local DNS Shield VPN (zero HTTP calls, zero analytics, zero accounts). All app rules, focus logs, urge tags, and salted PIN hashes stay 100% on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textMuted,
                )
                Spacer(Modifier.height(4.dp))
                Text("Clear Mind Focus v2.1.1", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            settings = settings,
            onSave = { name, emoji ->
                vm.updateSettings { it.copy(userName = name.trim().ifBlank { "Focus Explorer" }, userAvatarEmoji = emoji) }
                showEditProfile = false
            },
            onDismiss = { showEditProfile = false },
        )
    }
    if (showThemes) {
        ThemePickerDialog(
            settings = settings,
            onSelectTheme = { vm.selectTheme(it) },
            onDismiss = { showThemes = false },
        )
    }
    if (showImportJson) {
        var raw by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showImportJson = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Restore JSON Backup", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    OutlinedTextField(value = raw, onValueChange = { raw = it }, label = { Text("Paste Regain backup JSON") }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showImportJson = false }) { Text("Cancel", color = p.textMuted) }
                        Button(onClick = { vm.importJsonBackup(raw); showImportJson = false }) { Text("Restore") }
                    }
                }
            }
        }
    }
    if (showExamDialog) {
        com.regain.clone.ui.screens.focus.TargetExamDialog(
            initialName = settings.targetExamName,
            initialDays = if (settings.targetExamEpochDay > 0L) {
                (settings.targetExamEpochDay - java.time.LocalDate.now().toEpochDay()).toInt().coerceIn(1, 365)
            } else 30,
            onSave = { name, days ->
                vm.setTargetExam(name, days)
                showExamDialog = false
            },
            onDismiss = { showExamDialog = false },
        )
    }
    if (showQrPackDialog) {
        QrPreviewDialog(
            title = "Shareable Focus Ruleset",
            subtitle = "Friends can scan or import this pack offline to copy your focus goals, rules, and schedules.",
            bitmap = qrPackBitmap,
            onShare = {
                qrPackBitmap?.let { bmp ->
                    QrCodeUtil.shareBitmapPng(context, bmp, "regain_ruleset_qr.png", "Share Regain Focus Ruleset QR")
                }
            },
            onDismiss = { showQrPackDialog = false },
        )
    }
    if (showImportPack) {
        var packRaw by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showImportPack = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Import Focus Ruleset Pack", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    OutlinedTextField(value = packRaw, onValueChange = { packRaw = it }, label = { Text("Paste ruleset JSON") }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showImportPack = false }) { Text("Cancel", color = p.textMuted) }
                        Button(onClick = { vm.importRulesetPackJson(packRaw); showImportPack = false }) { Text("Import Pack") }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    settings: AppSettings,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var name by remember { mutableStateOf(settings.userName) }
    var emoji by remember { mutableStateOf(settings.userAvatarEmoji) }
    val emojis = listOf("🦉", "🔥", "🎯", "💻", "📚", "🧠", "⚡", "🚀", "🧘")

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Edit Profile", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    emojis.forEach { e ->
                        Text(
                            e,
                            fontSize = 24.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (emoji == e) p.primaryDim else Color.Transparent)
                                .clickable { emoji = e }
                                .padding(6.dp),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                    Button(onClick = { onSave(name, emoji) }) { Text("Save") }
                }
            }
        }
    }
}

@Composable
fun ProPaywallDialog(
    isProUnlocked: Boolean,
    reasonPrompt: String?,
    onSetPro: (Boolean, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var selectedPlan by remember { mutableStateOf("Lifetime") }

    val proFeatures = listOf(
        "Strict Mode & Anti-Uninstall Device Admin Lock",
        "Unlimited App Limits & Shared App Groups",
        "Unlimited Smart Schedules & Bedtime Strict Mode",
        "YouTube Study Mode Channel Allowlist & JSON Sync",
        "Website Blocker Category Filters (Social, News, Gaming…)",
        "8 Premium Themes & Dynamic Ambient Backdrops",
        "10+ Synthesized Soundscapes & Binaural 40Hz/10Hz Beats",
        "Floating Draggable Timer Bubble & Grayscale Overlay",
        "Home Screen Shield & Settings Force-Stop Defense",
        "Extended 30-Day & All-Time Analytics + CSV/JSON Export",
        "Unlimited Custom Subjects & Private Focus Rooms",
        "100% Ad-Free Experience",
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(14.dp).heightIn(max = 700.dp),
            shape = RoundedCornerShape(28.dp),
            color = p.surface,
        ) {
            LazyColumn(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        ProBadge(unlocked = isProUnlocked, label = "REGAIN PRO")
                        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = p.textSecondary) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RegaMascot(mood = RegaMood.SHIELD, size = 68.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Unlock Every Superpower", style = MaterialTheme.typography.headlineMedium, color = p.textPrimary)
                            Text(
                                reasonPrompt ?: "All Pro features are unlocked free in this build — toggle Free mode anytime to test paywall gates.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.textSecondary,
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        proFeatures.forEach { feat ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = p.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(feat, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PlanCard("Monthly", "₹199/mo", selectedPlan == "Monthly", Modifier.weight(1f)) { selectedPlan = "Monthly" }
                        PlanCard("Annual", "₹999/yr", selectedPlan == "Annual", Modifier.weight(1f)) { selectedPlan = "Annual" }
                        PlanCard("Lifetime", "FREE", selectedPlan == "Lifetime", Modifier.weight(1f)) { selectedPlan = "Lifetime" }
                    }
                }

                item {
                    RegainPrimaryButton(
                        text = if (isProUnlocked) "Keep Regain Pro Active" else "Unlock Regain Pro Free",
                        accentStart = p.proGold,
                        accentEnd = Color(0xFFFF8C42),
                        contentColor = Color.Black,
                        onClick = {
                            onSetPro(true, "Regain Pro $selectedPlan (Unlocked)")
                            onDismiss()
                        },
                        height = 52.dp,
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            onSetPro(false, "Free Plan (Test Mode)")
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text("Switch to Free Plan (Test Gates)", color = p.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanCard(title: String, price: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = RegainColors.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) p.proGold.copy(alpha = 0.16f) else p.surfaceElevated)
            .border(1.dp, if (selected) p.proGold else p.surfaceBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
        Text(price, style = MaterialTheme.typography.titleMedium, color = if (selected) p.proGold else p.textPrimary, fontWeight = FontWeight.Bold)
    }
}
