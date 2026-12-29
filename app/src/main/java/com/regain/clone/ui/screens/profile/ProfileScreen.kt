package com.regain.clone.ui.screens.profile

import android.Manifest
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import com.regain.clone.ui.components.ExpandableRow
import com.regain.clone.ui.components.ScreenHeader
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            ScreenHeader("Profile", "Your goal, permissions and settings")
        }

        item(key = "profile") {
            GlassCard(onClick = { showEditProfile = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(settings.userAvatarEmoji, fontSize = 36.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(settings.userName, style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                        Text("Level ${metrics.level} · ${metrics.leagueTier.label} · ${metrics.totalXp} XP", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { metrics.levelProgress },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                            color = p.primary,
                            trackColor = p.surfaceBorder,
                            drawStopIndicator = {},
                            gapSize = 0.dp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = p.textMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        item(key = "goal") {
            GlassCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily focus goal", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                    Text(TimeFormatters.formatDurationShort(settings.dailyFocusGoalMinutes), style = MaterialTheme.typography.titleMedium, color = p.primary)
                }
                RegainSlider(
                    value = settings.dailyFocusGoalMinutes.toFloat(),
                    onValueChange = { vm.updateSettings { s -> s.copy(dailyFocusGoalMinutes = (it.toInt() / 15) * 15) } },
                    valueRange = 30f..720f,
                )
            }
        }

        item(key = "settings") {
            val coreOn = perms.coreGrantedCount
            GroupedSection {
                ExpandableRow(
                    Icons.Rounded.Shield,
                    "Permissions",
                    if (coreOn == 4) "All set" else "$coreOn of 4 main permissions are on",
                    summaryColor = if (coreOn == 4) p.primary else p.warning,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    PermissionRow("Usage access", "Needed to block apps and show screen time", perms.usageStatsGranted) {
                        PermissionHelper.openUsageAccessSettings(context)
                    }
                    GroupDivider()
                    PermissionRow("Display over other apps", "Needed to show the block screen", perms.overlayGranted) {
                        PermissionHelper.openOverlaySettings(context)
                    }
                    GroupDivider()
                    PermissionRow("Notification access", "To quiet and save notifications", perms.notificationListenerGranted) {
                        PermissionHelper.openNotificationListenerSettings(context)
                    }
                    GroupDivider()
                    PermissionRow("Uninstall protection", "Stops removing the app in strict mode", perms.deviceAdminGranted) {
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
                    PermissionRow("Notifications", "Timer countdown and alerts", perms.postNotificationsGranted) {
                        PermissionHelper.openAppNotificationSettings(context)
                    }
                    GroupDivider()
                    PermissionRow("Unrestricted battery", "Keeps the timer and blocking running", perms.batteryUnrestricted) {
                        PermissionHelper.openBatteryOptimizationSettings(context)
                    }
                    GroupDivider()
                    PermissionRow("Do Not Disturb", "Optional, for quiet focus", perms.dndPolicyGranted) {
                        PermissionHelper.openDndPolicySettings(context)
                    }
                    GroupDivider()
                    PermissionRow("Physical activity", "Optional, for walk to unlock", perms.activityRecognitionGranted) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            stepPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                        }
                    }
                    GroupDivider()
                    PermissionRow("Precise location", "Optional, for Wi-Fi schedules", perms.locationGranted) {
                        locPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    TextButton(onClick = { vm.refreshSystemState() }, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text("Check again", color = p.primary)
                    }
                }
                GroupDivider()
                ExpandableRow(Icons.Rounded.Palette, "Look", settings.activeTheme.label) {
                    TextButton(onClick = { showThemes = true }) { Text("Change theme", color = p.primary) }
                    ToggleLine("Keep screen on while focusing", settings.keepScreenOn) {
                        vm.updateSettings { s -> s.copy(keepScreenOn = it) }
                    }
                    ToggleLine("Grayscale screen dimmer", settings.grayscaleOverlayEnabled) {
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
                        Text("Android colour settings", color = p.primary)
                    }
                    TextButton(onClick = { vm.setFocusHomeOpen(true) }) {
                        Text("Open calm home screen", color = p.primary)
                    }
                }
                GroupDivider()
                ExpandableRow(Icons.Rounded.Timer, "Timer", "Breaks, sounds and gestures") {
                    ToggleLine("Start breaks automatically", settings.autoStartBreaks) {
                        vm.updateSettings { s -> s.copy(autoStartBreaks = it) }
                    }
                    ToggleLine("Start the next round automatically", settings.autoStartNextFocus) {
                        vm.updateSettings { s -> s.copy(autoStartNextFocus = it) }
                    }
                    ToggleLine("Sound when a session ends", settings.completionSoundEnabled) {
                        vm.updateSettings { s -> s.copy(completionSoundEnabled = it) }
                    }
                    ToggleLine("Vibration", settings.vibrationEnabled) {
                        vm.updateSettings { s -> s.copy(vibrationEnabled = it) }
                    }
                    ToggleLine("Flip phone face down to start", settings.flipToFocusEnabled) {
                        vm.updateSettings { s -> s.copy(flipToFocusEnabled = it) }
                    }
                }
                GroupDivider()
                ExpandableRow(
                    Icons.Rounded.Notifications,
                    "Reminders and goals",
                    if (settings.targetExamName.isBlank()) "Daily, weekly and burnout nudges" else "Counting down to ${settings.targetExamName}",
                ) {
                    ToggleLine("Morning reminder at 8:30", settings.morningBriefingEnabled) {
                        vm.updateSettings { s -> s.copy(morningBriefingEnabled = it) }
                        vm.syncDigestAlarms()
                    }
                    ToggleLine("Weekly summary on Sunday evening", settings.weeklyDigestEnabled) {
                        vm.updateSettings { s -> s.copy(weeklyDigestEnabled = it) }
                        vm.syncDigestAlarms()
                    }
                    ToggleLine("Suggest a lighter goal when tired", settings.burnoutGuardEnabled) {
                        vm.updateSettings { s -> s.copy(burnoutGuardEnabled = it) }
                    }
                    TextButton(onClick = { showExamDialog = true }) {
                        Text(if (settings.targetExamName.isBlank()) "Add an exam or deadline countdown" else "Edit countdown", color = p.primary)
                    }
                }
                GroupDivider()
                ExpandableRow(Icons.Rounded.SwapVert, "Backup and sharing", "Save, restore or share your setup") {
                    TextButton(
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
                    ) { Text("Back up my data", color = p.primary) }
                    TextButton(onClick = { showImportJson = true }) { Text("Restore a backup", color = p.primary) }
                    TextButton(
                        onClick = {
                            vm.exportRulesetPackJson("${settings.userName}'s Pack", compact = true) { json ->
                                qrPackBitmap = QrCodeUtil.generateQrBitmap(json, 720)
                                showQrPackDialog = true
                            }
                        },
                    ) { Text("Share my rules as a QR code", color = p.primary) }
                    TextButton(onClick = { showImportPack = true }) { Text("Import someone's rules", color = p.primary) }
                }
                GroupDivider()
                ExpandableRow(
                    Icons.Rounded.WorkspacePremium,
                    "Regain Pro",
                    if (settings.isProUnlocked) "Active" else "Free plan",
                    iconTint = p.proGold,
                ) {
                    Text(settings.activePlanLabel, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    TextButton(onClick = { vm.openPaywall() }) { Text("View plans", color = p.primary) }
                    ToggleLine("Pro features (test switch)", settings.isProUnlocked) { vm.toggleProStatus(it) }
                }
                GroupDivider()
                ExpandableRow(Icons.Rounded.Info, "About and privacy", "Everything stays on your phone") {
                    Text(
                        "No accounts, no ads and no analytics. Your rules and history never leave this phone, and cloud backup is off. " +
                            "The internet permission is only used to pass along allowed DNS lookups when you turn on website blocking.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Widgets: long-press your home screen, choose Widgets, then this app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textSecondary,
                    )
                    TextButton(onClick = { vm.replayOnboarding() }) { Text("Replay the introduction", color = p.primary) }
                    Text("Clear Mind Focus v2.1.1", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                }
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
        "Website Blocker Category Filters (Social, News, Gaming…)",
        "8 Premium Themes & Dynamic Ambient Backdrops",
        "10+ Synthesized Soundscapes & Binaural 40Hz/10Hz Beats",
        "Floating Draggable Timer Bubble & Grayscale Overlay",
        "Home screen blocking in Strict mode",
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
                        ProBadge(unlocked = isProUnlocked, label = "REGAIN PRO", showWhenUnlocked = true)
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
        Text(price, style = MaterialTheme.typography.titleMedium, color = if (selected) p.proGold else p.textPrimary, fontWeight = FontWeight.Medium)
    }
}
