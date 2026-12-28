package com.regain.clone.ui.screens.blocks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.regain.clone.data.db.AppGroupEntity
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.BlockedNotificationEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.model.InstalledAppInfo
import com.regain.clone.ui.components.ProBadge
import com.regain.clone.ui.components.RegainSlider
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.util.TimeFormatters
import java.util.UUID

@Composable
fun AppRuleEditorDialog(
    app: InstalledAppInfo,
    initial: AppRuleEntity,
    groups: List<AppGroupEntity>,
    isPro: Boolean,
    onSave: (AppRuleEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var blockedAlways by remember { mutableStateOf(initial.isBlockedAlways) }
    var blockFocus by remember { mutableStateOf(initial.blockDuringFocus) }
    var dailyLimit by remember { mutableIntStateOf(initial.dailyLimitMinutes) }
    var openLimit by remember { mutableIntStateOf(initial.dailyOpenLimit) }
    var mindfulPause by remember { mutableStateOf(initial.mindfulPauseEnabled) }
    var strictLock by remember { mutableStateOf(initial.strictLock) }
    var muteNotifs by remember { mutableStateOf(initial.muteNotifications) }
    var selectedGroupId by remember { mutableStateOf(initial.groupId) }
    var appTag by remember { mutableStateOf(initial.appClassification) }
    var sessionAllowance by remember { mutableIntStateOf(initial.sessionAllowanceMinutes) }
    var sessionCooldown by remember { mutableIntStateOf(initial.sessionCooldownMinutes) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(
                modifier = Modifier.padding(20.dp).heightIn(max = 600.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(app.appName, style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                Text("${TimeFormatters.formatDurationShort(app.todayUsageMinutes)} used today · ${app.todayLaunches} opens", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                Text("Classification (feeds Focus Score)", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("DISTRACTING" to "Distracting", "NEUTRAL" to "Neutral", "PRODUCTIVE" to "Productive").forEach { (key, lbl) ->
                        val picked = appTag == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (picked) {
                                        when (key) {
                                            "PRODUCTIVE" -> p.primaryDim
                                            "DISTRACTING" -> p.danger.copy(alpha = 0.22f)
                                            else -> p.surfaceElevated
                                        }
                                    } else p.surfaceElevated,
                                )
                                .border(1.dp, if (picked) p.primary else p.surfaceBorder, RoundedCornerShape(50))
                                .clickable { appTag = key }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (picked) p.textPrimary else p.textMuted)
                        }
                    }
                }
                ToggleLine("Block Always (Hard Lock)", blockedAlways) { blockedAlways = it }
                ToggleLine("Block During Focus Sessions", blockFocus) { blockFocus = it }
                ToggleLine("Mindful Breathing Pause", mindfulPause) { mindfulPause = it }
                ToggleLine("Mute Notifications", muteNotifs) { muteNotifs = it }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.weight(1f)) {
                        ToggleLine("Strict Lock on Rule", strictLock) { strictLock = it }
                    }
                    ProBadge(unlocked = isPro)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily Time Limit", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Text(if (dailyLimit == 0) "Unlimited" else "${dailyLimit}m", style = MaterialTheme.typography.labelLarge, color = p.primary)
                }
                RegainSlider(
                    value = dailyLimit.toFloat(),
                    onValueChange = { dailyLimit = (it.toInt() / 5) * 5 },
                    valueRange = 0f..240f,
                    accentColor = p.primary,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily Open Cap", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Text(if (openLimit == 0) "Unlimited" else "$openLimit opens", style = MaterialTheme.typography.labelLarge, color = p.primary)
                }
                RegainSlider(
                    value = openLimit.toFloat(),
                    onValueChange = { openLimit = it.toInt() },
                    valueRange = 0f..40f,
                    accentColor = p.primary,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Paced Session Cap", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Text(if (sessionAllowance == 0) "Off" else "${sessionAllowance}m use", style = MaterialTheme.typography.labelLarge, color = p.secondary)
                }
                RegainSlider(
                    value = sessionAllowance.toFloat(),
                    onValueChange = { sessionAllowance = (it.toInt() / 5) * 5 },
                    valueRange = 0f..60f,
                    accentColor = p.secondary,
                )
                if (sessionAllowance > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rest Cooldown After", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Text("${sessionCooldown.coerceAtLeast(5)}m rest", style = MaterialTheme.typography.labelLarge, color = p.warning)
                    }
                    RegainSlider(
                        value = sessionCooldown.coerceAtLeast(5).toFloat(),
                        onValueChange = { sessionCooldown = (it.toInt() / 5) * 5 },
                        valueRange = 5f..60f,
                        accentColor = p.warning,
                    )
                }
                if (groups.isNotEmpty()) {
                    Text("App Group", style = MaterialTheme.typography.labelLarge, color = p.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selectedGroupId == null) p.primaryDim else p.surfaceElevated)
                                    .clickable { selectedGroupId = null }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text("None", style = MaterialTheme.typography.labelSmall, color = if (selectedGroupId == null) p.primary else p.textMuted)
                            }
                        }
                        items(groups, key = { it.id }) { grp ->
                            val picked = selectedGroupId == grp.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (picked) p.primaryDim else p.surfaceElevated)
                                    .clickable { selectedGroupId = grp.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    "${grp.emoji} ${grp.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (picked) p.primary else p.textMuted,
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                    Button(
                        onClick = {
                            onSave(
                                initial.copy(
                                    appName = app.appName,
                                    isBlockedAlways = blockedAlways,
                                    blockDuringFocus = blockFocus,
                                    dailyLimitMinutes = dailyLimit,
                                    dailyOpenLimit = openLimit,
                                    mindfulPauseEnabled = mindfulPause,
                                    strictLock = strictLock,
                                    muteNotifications = muteNotifs,
                                    groupId = selectedGroupId,
                                    appClassification = appTag,
                                    sessionAllowanceMinutes = sessionAllowance,
                                    sessionCooldownMinutes = if (sessionAllowance > 0) sessionCooldown.coerceAtLeast(5) else 0,
                                ),
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                    ) { Text("Save Rule") }
                }
            }
        }
    }
}

@Composable
fun CreateAppGroupDialog(
    apps: List<InstalledAppInfo>,
    onSave: (AppGroupEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var name by remember { mutableStateOf("") }
    var budget by remember { mutableIntStateOf(45) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter { it.appName.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(max = 560.dp), shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Create App Group", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Group name (e.g. Games)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Shared Daily Budget", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Text("${budget}m", style = MaterialTheme.typography.labelLarge, color = p.primary)
                }
                RegainSlider(value = budget.toFloat(), onValueChange = { budget = (it.toInt() / 5) * 5 }, valueRange = 10f..240f)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = p.textMuted) },
                    placeholder = { Text("Search apps…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.packageName }) { app ->
                        val picked = app.packageName in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (picked) p.primaryDim else p.surfaceElevated)
                                .clickable { selected = if (picked) selected - app.packageName else selected + app.packageName }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(app.appName, color = p.textPrimary)
                            Text(if (picked) "Added" else "Add", color = if (picked) p.primary else p.textMuted)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onSave(
                                    AppGroupEntity(
                                        id = "grp_${UUID.randomUUID().toString().take(8)}",
                                        name = name.trim(),
                                        emoji = "📦",
                                        colorHex = 0xFF60A5FA,
                                        sharedDailyLimitMinutes = budget,
                                        packagesCsv = selected.joinToString(","),
                                    ),
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                    ) { Text("Save Group") }
                }
            }
        }
    }
}

@Composable
fun ScheduleEditorDialog(
    initial: ScheduleEntity?,
    groups: List<AppGroupEntity>,
    isPro: Boolean,
    onSave: (ScheduleEntity) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var startSlot by remember { mutableIntStateOf((initial?.startMinuteOfDay ?: 9 * 60) / 30) }
    var endSlot by remember { mutableIntStateOf((initial?.endMinuteOfDay ?: 12 * 60) / 30) }
    var days by remember { mutableStateOf(initial?.daysOfWeek ?: setOf(1, 2, 3, 4, 5)) }
    var isStrict by remember { mutableStateOf(initial?.isStrictMode ?: false) }
    var muteNotifs by remember { mutableStateOf(initial?.muteNotifications ?: true) }
    var lockReels by remember { mutableStateOf(initial?.lockReelsShorts ?: true) }
    var locationLabel by remember { mutableStateOf(initial?.locationLabel ?: "") }
    var wifiSsid by remember { mutableStateOf(initial?.wifiSsid ?: "") }

    val dayLabels = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(
                modifier = Modifier.padding(20.dp).heightIn(max = 600.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(if (initial == null) "New Smart Schedule" else "Edit Schedule", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Schedule Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Start: ${TimeFormatters.formatMinuteOfDay(startSlot * 30)}", color = p.primary)
                    Text("End: ${TimeFormatters.formatMinuteOfDay(endSlot * 30)}", color = p.secondary)
                }
                RegainSlider(value = startSlot.toFloat(), onValueChange = { startSlot = it.toInt() }, valueRange = 0f..47f, accentColor = p.primary)
                RegainSlider(value = endSlot.toFloat(), onValueChange = { endSlot = it.toInt() }, valueRange = 0f..47f, accentColor = p.secondary)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    dayLabels.forEach { (iso, lbl) ->
                        val picked = iso in days
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (picked) p.primary else p.surfaceElevated)
                                .clickable { days = if (picked) days - iso else days + iso }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(lbl, color = if (picked) p.onPrimary else p.textMuted, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                ToggleLine("Strict Mode Lock (Pro)", isStrict) { isStrict = it }
                ToggleLine("Mute Notifications", muteNotifs) { muteNotifs = it }
                ToggleLine("Lock Reels & Shorts", lockReels) { lockReels = it }
                OutlinedTextField(
                    value = locationLabel,
                    onValueChange = { locationLabel = it },
                    label = { Text("Optional location label (e.g. Library, Campus)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = wifiSsid,
                    onValueChange = { wifiSsid = it },
                    label = { Text("Optional Wi-Fi SSID auto-trigger (e.g. CampusWiFi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (onDelete != null) {
                        TextButton(onClick = onDelete) { Text("Delete", color = p.danger) }
                    } else Spacer(Modifier.width(1.dp))
                    Row {
                        TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                        Button(
                            onClick = {
                                if (name.isNotBlank() && days.isNotEmpty() && startSlot != endSlot) {
                                    onSave(
                                        (initial ?: ScheduleEntity(
                                            id = "sch_${UUID.randomUUID().toString().take(8)}",
                                            name = name.trim(),
                                            emoji = "📅",
                                            startMinuteOfDay = startSlot * 30,
                                            endMinuteOfDay = endSlot * 30,
                                            daysOfWeekCsv = days.sorted().joinToString(","),
                                            groupId = groups.firstOrNull()?.id,
                                        )).copy(
                                            name = name.trim(),
                                            startMinuteOfDay = startSlot * 30,
                                            endMinuteOfDay = endSlot * 30,
                                            daysOfWeekCsv = days.sorted().joinToString(","),
                                            isStrictMode = isStrict,
                                            muteNotifications = muteNotifs,
                                            lockReelsShorts = lockReels,
                                            locationLabel = locationLabel.trim(),
                                            locationRadiusMeters = if (locationLabel.isNotBlank()) 150 else 0,
                                            wifiSsid = wifiSsid.trim(),
                                        ),
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                        ) { Text("Save") }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationDigestDialog(
    items: List<BlockedNotificationEntity>,
    onMarkReviewed: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(max = 580.dp), shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Notification Digest Vault", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = p.textSecondary) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onMarkReviewed) { Text("Mark All Read", color = p.primary) }
                    TextButton(onClick = onClearAll) { Text("Clear", color = p.danger) }
                }
                if (items.isEmpty()) {
                    Text("No muted notifications yet. When Focus Mode or a Schedule silences pings, they appear safely here.", color = p.textMuted, modifier = Modifier.padding(vertical = 24.dp))
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(items, key = { it.id }) { n ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(p.surfaceElevated)
                                    .padding(12.dp),
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(n.appName, style = MaterialTheme.typography.labelLarge, color = p.primary)
                                    Text(TimeFormatters.formatRelativeAgo(n.timestampMillis), style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                }
                                Text(n.title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Text(n.text, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhysicalKeySetupDialog(
    nfcAvailable: Boolean,
    scannedNfcTag: String?,
    onPair: (rawKey: String, label: String) -> Unit,
    onScanQrCamera: () -> Unit,
    onSharePrintableQr: (rawKey: String) -> Boolean,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var label by remember { mutableStateOf("Desk Focus Key") }
    var pendingQrToken by remember { mutableStateOf<String?>(null) }
    var pendingQrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    pendingQrToken?.let { token ->
        QrPreviewDialog(
            title = "Confirm & Print QR Key",
            subtitle = "Save or print this QR BEFORE pairing so you never lock yourself out.",
            bitmap = pendingQrBitmap,
            onShare = { onSharePrintableQr(token) },
            onConfirmLabel = "Confirm & Pair Key",
            onConfirm = {
                if (pendingQrBitmap != null) {
                    onPair(token, "$label (QR)")
                    pendingQrToken = null
                    pendingQrBitmap = null
                    onDismiss()
                }
            },
            onDismiss = {
                pendingQrToken = null
                pendingQrBitmap = null
            },
        )
        return
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(
                modifier = Modifier.padding(20.dp).heightIn(max = 600.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("DIY NFC / QR / Barcode Key", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                Text(
                    "Replaces expensive hardware pucks. Pair any NTAG215 sticker, household barcode, or print our QR key and keep it in another room.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textMuted,
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Key nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (nfcAvailable) {
                    Text(
                        if (scannedNfcTag != null) "NFC Tag Detected: $scannedNfcTag"
                        else "Tap an NFC sticker against your phone now to pair instantly.",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (scannedNfcTag != null) p.primary else p.secondary,
                    )
                    if (scannedNfcTag != null) {
                        Button(
                            onClick = { onPair(scannedNfcTag, label); onDismiss() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                        ) { Text("Pair Detected NFC Tag") }
                    }
                }
                Button(
                    onClick = {
                        val token = "REGAIN-KEY-${UUID.randomUUID().toString().take(8).uppercase()}"
                        val bmp = com.regain.clone.util.QrCodeUtil.generateQrBitmap(token, 720)
                        if (bmp != null) {
                            pendingQrBitmap = bmp
                            pendingQrToken = token
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.secondary.copy(alpha = 0.2f), contentColor = p.secondary),
                ) { Text("Generate & Print QR Key") }
                Button(
                    onClick = onScanQrCamera,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.surfaceElevated, contentColor = p.textPrimary),
                ) { Text("Scan Household Barcode / QR") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = p.textMuted) }
                }
            }
        }
    }
}

@Composable
fun QrPreviewDialog(
    title: String,
    subtitle: String,
    bitmap: android.graphics.Bitmap?,
    onShare: () -> Unit,
    onConfirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                if (bitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = title,
                        modifier = Modifier.padding(4.dp).fillMaxWidth().height(240.dp),
                    )
                } else {
                    Text("Payload too large for a single QR code — share as JSON file instead.", color = p.warning)
                }
                if (onConfirm != null && onConfirmLabel != null && bitmap != null) {
                    Button(onClick = onConfirm, modifier = Modifier.fillMaxWidth()) {
                        Text(onConfirmLabel)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = p.textMuted) }
                    if (bitmap != null) {
                        Button(onClick = onShare) { Text("Share PNG") }
                    }
                }
            }
        }
    }
}

@Composable
fun PartnerPinConfirmDialog(
    title: String,
    subtitle: String,
    onVerify: (String) -> Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var pin by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it; failed = false },
                    label = { Text("Enter Partner PIN") },
                    singleLine = true,
                    isError = failed,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (failed) {
                    Text("Incorrect PIN.", style = MaterialTheme.typography.labelSmall, color = p.danger)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                    Button(onClick = {
                        if (onVerify(pin)) {
                            onSuccess()
                            onDismiss()
                        } else {
                            failed = true
                        }
                    }) { Text("Unlock") }
                }
            }
        }
    }
}
