package com.regain.clone.ui.screens.blocks

import android.Manifest
import android.app.Activity
import android.net.VpnService
import android.os.Build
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.regain.clone.RegainApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.regain.clone.data.db.AppGroupEntity
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.model.AppClassification
import com.regain.clone.data.model.CognitiveChallengeMode
import com.regain.clone.data.model.FeedBlockMode
import com.regain.clone.data.model.InstalledAppInfo
import com.regain.clone.data.model.ShortFeedPlatform
import com.regain.clone.data.model.WebsiteCategory
import com.regain.clone.service.PermissionHelper
import com.regain.clone.util.QrCodeUtil
import com.regain.clone.ui.components.AppIconBadge
import com.regain.clone.ui.components.GlassCard
import com.regain.clone.ui.components.ProBadge
import com.regain.clone.ui.components.RegainSegmentedControl
import com.regain.clone.ui.components.RegainSlider
import com.regain.clone.ui.components.RegainSwitch
import com.regain.clone.ui.components.SectionHeader
import com.regain.clone.ui.components.StatusPill
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.viewmodel.RegainViewModel
import com.regain.clone.util.TimeFormatters

enum class BlocksSection(val label: String) {
    APPS("Apps"),
    FEEDS("Reels & YT"),
    SCHEDULES("Schedules"),
    WEB("Websites"),
    STRICT("Shield"),
}

@Composable
fun BlocksScreen(
    vm: RegainViewModel,
    contentPadding: PaddingValues,
) {
    val p = RegainColors.palette
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val perms by vm.permissions.collectAsState()
    val apps by vm.installedApps.collectAsState()
    val rules by vm.appRules.collectAsState()
    val groups by vm.appGroups.collectAsState()
    val schedules by vm.schedules.collectAsState()
    val sites by vm.blockedSites.collectAsState()
    val ytRules by vm.youtubeRules.collectAsState()
    val mutedNotifs by vm.blockedNotifications.collectAsState()
    val metrics by vm.metrics.collectAsState()
    val serviceHealth by vm.serviceHealth.collectAsState()

    var section by remember { mutableStateOf(BlocksSection.APPS) }
    var searchQuery by remember { mutableStateOf("") }
    var classFilter by remember { mutableStateOf("ALL") }
    var editingApp by remember { mutableStateOf<Pair<InstalledAppInfo, AppRuleEntity>?>(null) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }
    var showNewScheduleDialog by remember { mutableStateOf(false) }
    var showDigestDialog by remember { mutableStateOf(false) }
    var showImportYtDialog by remember { mutableStateOf(false) }
    var showPhysicalKeyDialog by remember { mutableStateOf(false) }
    var showPartnerPinDialog by remember { mutableStateOf(false) }
    var pendingPinGate by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var scannedNfcTag by remember { mutableStateOf<String?>(null) }
    var newDomain by remember { mutableStateOf("") }
    var newYtAllow by remember { mutableStateOf("") }
    var newYtKeyword by remember { mutableStateOf("") }
    val uiScope = rememberCoroutineScope()

    fun requirePinThen(title: String, action: () -> Unit) {
        if (settings.partnerPinEnabled) {
            pendingPinGate = title to action
        } else {
            action()
        }
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        RegainApp.instance.scannedNfcTagEvents.collect { tagHex ->
            scannedNfcTag = tagHex
            if (!showPhysicalKeyDialog && settings.physicalKeyEnabled && vm.verifyPhysicalKey(tagHex)) {
                vm.clearStrictLock()
            }
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            vm.setDnsVpnState(true)
        } else {
            vm.setDnsVpnState(false)
        }
    }

    val stepPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        vm.refreshSystemState()
        if (granted) {
            vm.updateSettings { s -> s.copy(stepUnlockEnabled = true) }
        } else {
            vm.toast("Physical Activity permission is needed for Step-Walk Unlock.")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { vm.refreshSystemState() }

    val pairBarcodeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bmp ->
        if (bmp == null) return@rememberLauncherForActivityResult
        uiScope.launch {
            val decoded = withContext(Dispatchers.IO) { QrCodeUtil.decodeFromBitmap(bmp) }
            if (decoded != null) {
                vm.savePhysicalKey(decoded, "Scanned Barcode / QR", authorized = true)
                showPhysicalKeyDialog = false
            } else {
                vm.toast("Could not read QR/barcode — try brighter light or a printed QR.")
            }
        }
    }

    val unlockBarcodeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bmp ->
        if (bmp == null) return@rememberLauncherForActivityResult
        uiScope.launch {
            val decoded = withContext(Dispatchers.IO) { QrCodeUtil.decodeFromBitmap(bmp) }
            when {
                decoded == null -> vm.toast("Could not read QR/barcode — try again in brighter light.")
                vm.verifyPhysicalKey(decoded) -> vm.clearStrictLock()
                else -> vm.toast("Wrong key scanned — lock remains active.")
            }
        }
    }

    val rulesMap = remember(rules) { rules.associateBy { it.packageName } }
    val filteredApps = remember(apps, searchQuery, classFilter, rulesMap) {
        apps.filter { app ->
            val matchesQuery = searchQuery.isBlank() ||
                app.appName.contains(searchQuery, ignoreCase = true) ||
                app.category.contains(searchQuery, ignoreCase = true)
            val rule = rulesMap[app.packageName]
            val matchesTag = when (classFilter) {
                "ALL" -> true
                "LIMITED" -> rule != null && (rule.dailyLimitMinutes > 0 || rule.isBlockedAlways || rule.dailyOpenLimit > 0 || rule.mindfulPauseEnabled)
                else -> (rule?.appClassification ?: "NEUTRAL") == classFilter
            }
            matchesQuery && matchesTag
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 100.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Blocks & Limits", style = MaterialTheme.typography.headlineLarge, color = p.textPrimary)
                    Text(
                        "${metrics.todayBlocksCount} blocked · ${TimeFormatters.formatDurationShort(metrics.estimatedMinutesSavedToday)} saved today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.primary,
                    )
                }
                StatusPill(
                    text = "${perms.coreGrantedCount}/4 Active",
                    color = if (perms.usageStatsGranted && perms.overlayGranted) p.primary else p.warning,
                    onClick = {
                        when {
                            !perms.usageStatsGranted -> PermissionHelper.openUsageAccessSettings(context)
                            !perms.overlayGranted -> PermissionHelper.openOverlaySettings(context)
                            !perms.notificationListenerGranted -> PermissionHelper.openNotificationListenerSettings(context)
                            else -> PermissionHelper.requestDeviceAdmin(context)
                        }
                    },
                )
            }
        }

        // Section Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BlocksSection.entries) { sec ->
                    val selected = sec == section
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) p.primary else p.surface)
                            .border(1.dp, if (selected) p.primary else p.surfaceBorder, RoundedCornerShape(50))
                            .clickable { section = sec }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                    ) {
                        Text(
                            sec.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) p.onPrimary else p.textSecondary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Quick Missing-Permission Alert (Zero Accessibility required!)
        if (!perms.usageStatsGranted || !perms.overlayGranted) {
            item {
                GlassCard(
                    borderColor = p.warning.copy(alpha = 0.6f),
                    backgroundColor = p.warning.copy(alpha = 0.08f),
                    onClick = {
                        if (!perms.usageStatsGranted) PermissionHelper.openUsageAccessSettings(context)
                        else PermissionHelper.openOverlaySettings(context)
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, null, tint = p.warning)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Enable Standard App Guard", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                            Text(
                                buildString {
                                    if (!perms.usageStatsGranted) append("Usage Access powers blocking & daily caps (no Accessibility needed). ")
                                    if (!perms.overlayGranted) append("Display Over Other Apps lets Regain show the block screen.")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted,
                            )
                        }
                        Text("Fix", color = p.warning, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        when (section) {
            BlocksSection.APPS -> {
                // App Groups
                item {
                    SectionHeader(
                        title = "App Groups",
                        subtitle = "Shared daily budgets across categories",
                        trailing = {
                            TextButton(onClick = { showGroupDialog = true }) {
                                Icon(Icons.Rounded.Add, null, tint = p.primary, modifier = Modifier.size(16.dp))
                                Text("New Group", color = p.primary)
                            }
                        },
                    )
                }
                items(groups, key = { it.id }) { grp ->
                    GlassCard(contentPadding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(grp.emoji, style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(grp.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    ProBadge(unlocked = settings.isProUnlocked, label = "GROUP")
                                }
                                Text(
                                    "${grp.packages.size} apps · ${grp.sharedDailyLimitMinutes}m shared daily cap",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = p.textMuted,
                                )
                            }
                            RegainSwitch(
                                checked = grp.isEnabled,
                                onCheckedChange = { vm.saveAppGroup(grp.copy(isEnabled = it)) },
                            )
                            Spacer(Modifier.width(6.dp))
                            IconButton(onClick = { vm.deleteAppGroup(grp) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Delete, null, tint = p.textMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Search bar + Installed apps
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(
                        title = "App Limits",
                        subtitle = if (settings.isProUnlocked) "Unlimited app caps active" else "Free tier: up to 3 app limits",
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = p.textMuted) },
                        placeholder = { Text("Search installed apps…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("ALL" to "All", "LIMITED" to "Limited", "DISTRACTING" to "Distracting", "PRODUCTIVE" to "Productive", "NEUTRAL" to "Neutral")) { (key, lbl) ->
                            val picked = classFilter == key
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (picked) p.primaryDim else p.surfaceElevated)
                                    .border(1.dp, if (picked) p.primary else p.surfaceBorder, RoundedCornerShape(50))
                                    .clickable { classFilter = key }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (picked) p.primary else p.textMuted)
                            }
                        }
                    }
                }

                items(filteredApps, key = { it.packageName }) { app ->
                    val existingGroupId = groups.firstOrNull { app.packageName in it.packages }?.id
                    val rule = rulesMap[app.packageName] ?: AppRuleEntity(
                        packageName = app.packageName,
                        appName = app.appName,
                        blockDuringFocus = existingGroupId != null,
                        groupId = existingGroupId,
                    )
                    val hasLimit = rule.dailyLimitMinutes > 0 || rule.isBlockedAlways || rule.dailyOpenLimit > 0
                    GlassCard(
                        contentPadding = 12.dp,
                        borderColor = if (rule.isBlockedAlways) p.danger.copy(alpha = 0.6f)
                        else if (hasLimit) p.primary.copy(alpha = 0.45f)
                        else p.surfaceBorder,
                        onClick = { editingApp = app to rule },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIconBadge(app.appName, vm.getAppIcon(app.packageName), size = 42.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.appName, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, maxLines = 1)
                                Text(
                                    buildString {
                                        append(TimeFormatters.formatDurationShort(app.todayUsageMinutes))
                                        append(" today")
                                        if (rule.isBlockedAlways) append(" · Always Blocked")
                                        else if (rule.dailyLimitMinutes > 0) append(" · Cap ${rule.dailyLimitMinutes}m")
                                        if (rule.mindfulPauseEnabled) append(" · Pause")
                                        if (rule.strictLock) append(" · Strict")
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (rule.isBlockedAlways) p.danger else if (hasLimit) p.primary else p.textMuted,
                                )
                            }
                            Text(
                                if (hasLimit) "Edit" else "Set Cap",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hasLimit) p.primary else p.textSecondary,
                            )
                        }
                    }
                }
            }

            BlocksSection.FEEDS -> {
                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayCircle, null, tint = p.primary, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Reels & Shorts Pattern Breaker", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Text("Rules saved locally. Note: without Accessibility permission, Android allows full-app blocking (e.g. YouTube/Instagram) via Usage Access rather than reading inside app feeds.", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Blocked today: ${metrics.todayReelsBlocked} short-form loops",
                            style = MaterialTheme.typography.labelLarge,
                            color = p.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Daily Shorts/Reels Cap", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            Text("${settings.dailyShortFeedCap} / day", style = MaterialTheme.typography.labelLarge, color = p.primary)
                        }
                        RegainSlider(
                            value = settings.dailyShortFeedCap.toFloat(),
                            onValueChange = { vm.setDailyShortFeedCap(it.toInt()) },
                            valueRange = 1f..30f,
                            accentColor = p.primary,
                        )
                    }
                }

                items(ShortFeedPlatform.entries) { platform ->
                    val currentMode = settings.feedBlockModes[platform.packageName] ?: FeedBlockMode.OFF
                    GlassCard(contentPadding = 14.dp) {
                        Text(platform.label, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FeedBlockMode.entries.forEach { mode ->
                                val selected = currentMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) p.primaryDim else p.surfaceElevated)
                                        .border(1.dp, if (selected) p.primary else p.surfaceBorder, RoundedCornerShape(10.dp))
                                        .clickable { vm.setFeedBlockMode(platform.packageName, mode) }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        mode.label.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) p.primary else p.textMuted,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // YouTube Study Mode
                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("YouTube Study Mode", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                                    ProBadge(unlocked = settings.isProUnlocked, label = "ALLOWLIST")
                                }
                                Text("Blocks Shorts, distractions & non-study channels during learning.", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                            }
                            RegainSwitch(
                                checked = settings.youtubeStudyModeEnabled,
                                onCheckedChange = { vm.toggleYoutubeStudyMode(it) },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        ToggleLine("Hide Home Feed & Recommendations", settings.youtubeHideHomeFeed) {
                            vm.updateSettings { s -> s.copy(youtubeHideHomeFeed = it) }
                        }
                        ToggleLine("Hide Shorts Shelf", settings.youtubeHideShortsShelf) {
                            vm.updateSettings { s -> s.copy(youtubeHideShortsShelf = it) }
                        }
                        ToggleLine("Hide Comments Section", settings.youtubeHideComments) {
                            vm.updateSettings { s -> s.copy(youtubeHideComments = it) }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Whitelisted Study Channels (Pro)", style = MaterialTheme.typography.titleMedium, color = p.primary)
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newYtAllow,
                                onValueChange = { newYtAllow = it },
                                placeholder = { Text("Add channel e.g. 3Blue1Brown") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (newYtAllow.isNotBlank()) {
                                        vm.addYoutubeRule(newYtAllow, "CHANNEL_ALLOW")
                                        newYtAllow = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                            ) { Icon(Icons.Rounded.Add, null) }
                        }
                        Spacer(Modifier.height(8.dp))
                        ytRules.filter { it.ruleType == "CHANNEL_ALLOW" }.forEach { r ->
                            RuleChipRow(r.value, r.isEnabled, { vm.toggleYoutubeRule(r) }, { vm.deleteYoutubeRule(r) })
                        }

                        Spacer(Modifier.height(12.dp))
                        Text("Blocked Video Keywords", style = MaterialTheme.typography.titleMedium, color = p.warning)
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newYtKeyword,
                                onValueChange = { newYtKeyword = it },
                                placeholder = { Text("Block word e.g. vlog, gaming") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (newYtKeyword.isNotBlank()) {
                                        vm.addYoutubeRule(newYtKeyword, "KEYWORD_BLOCK")
                                        newYtKeyword = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = p.warning, contentColor = Color.Black),
                            ) { Icon(Icons.Rounded.Add, null) }
                        }
                        Spacer(Modifier.height(8.dp))
                        ytRules.filter { it.ruleType == "KEYWORD_BLOCK" }.forEach { r ->
                            RuleChipRow(r.value, r.isEnabled, { vm.toggleYoutubeRule(r) }, { vm.deleteYoutubeRule(r) })
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            TextButton(
                                onClick = {
                                    val json = vm.exportYoutubeJson()
                                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(android.content.Intent.EXTRA_SUBJECT, "Regain YouTube Study Mode Allowlist")
                                        putExtra(android.content.Intent.EXTRA_TEXT, json)
                                    }
                                    runCatching {
                                        context.startActivity(android.content.Intent.createChooser(send, "Export Study Allowlist JSON"))
                                    }.onFailure { vm.toast("No share app found.") }
                                },
                            ) { Text("Export Allowlist JSON", color = p.secondary) }
                            TextButton(onClick = { showImportYtDialog = true }) {
                                Text("Import JSON", color = p.primary)
                            }
                        }
                    }
                }
            }

            BlocksSection.SCHEDULES -> {
                // Bedtime Quick Card
                item {
                    GlassCard(borderColor = p.secondary.copy(alpha = 0.5f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bedtime, null, tint = p.secondary, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Bedtime Wind-Down", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                                Text(
                                    "${TimeFormatters.formatMinuteOfDay(settings.bedtimeStartMinute)} → ${TimeFormatters.formatMinuteOfDay(settings.bedtimeEndMinute)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = p.secondary,
                                )
                            }
                            RegainSwitch(
                                checked = settings.bedtimeEnabled,
                                onCheckedChange = { vm.updateSettings { s -> s.copy(bedtimeEnabled = it) } },
                                activeColor = p.secondary,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        ToggleLine("Strict Lock during Bedtime (Pro)", settings.bedtimeStrictMode) { on ->
                            if (!on || vm.requirePro("Bedtime Strict Mode")) {
                                vm.updateSettings { s -> s.copy(bedtimeStrictMode = on) }
                            }
                        }
                        ToggleLine("Grayscale Hint at Bedtime", settings.bedtimeGrayscaleHint) {
                            vm.updateSettings { s -> s.copy(bedtimeGrayscaleHint = it) }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bedtime Start", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            Text(TimeFormatters.formatMinuteOfDay(settings.bedtimeStartMinute), style = MaterialTheme.typography.labelLarge, color = p.secondary)
                        }
                        RegainSlider(
                            value = (settings.bedtimeStartMinute / 30).toFloat(),
                            onValueChange = { vm.updateSettings { s -> s.copy(bedtimeStartMinute = it.toInt() * 30) } },
                            valueRange = 0f..47f,
                            accentColor = p.secondary,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Wake-Up End", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            Text(TimeFormatters.formatMinuteOfDay(settings.bedtimeEndMinute), style = MaterialTheme.typography.labelLarge, color = p.secondary)
                        }
                        RegainSlider(
                            value = (settings.bedtimeEndMinute / 30).toFloat(),
                            onValueChange = { vm.updateSettings { s -> s.copy(bedtimeEndMinute = it.toInt() * 30) } },
                            valueRange = 0f..47f,
                            accentColor = p.secondary,
                        )
                    }
                }

                item {
                    SectionHeader(
                        title = "Smart Schedules",
                        subtitle = if (settings.isProUnlocked) "Unlimited automated routines" else "Free tier: 1 active schedule",
                        trailing = {
                            TextButton(onClick = { showNewScheduleDialog = true }) {
                                Icon(Icons.Rounded.Add, null, tint = p.primary, modifier = Modifier.size(16.dp))
                                Text("New", color = p.primary)
                            }
                        },
                    )
                    GlassCard(contentPadding = 12.dp) {
                        ToggleLine("Wi-Fi SSID Auto-Schedules", settings.contextAutoScheduleEnabled) { on ->
                            if (on && !perms.locationGranted) {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                            vm.updateSettings { s -> s.copy(contextAutoScheduleEnabled = on) }
                        }
                        if (serviceHealth.activeWifiSsid.isNotBlank()) {
                            Text("Connected Wi-Fi: ${serviceHealth.activeWifiSsid}", style = MaterialTheme.typography.labelSmall, color = p.primary)
                        } else if (settings.contextAutoScheduleEnabled && !perms.locationGranted) {
                            Text("Grant Fine Location so Android lets Regain read your Wi-Fi SSID.", style = MaterialTheme.typography.labelSmall, color = p.warning)
                        }
                    }
                }

                items(schedules, key = { it.id }) { sch ->
                    GlassCard(onClick = { editingSchedule = sch }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(sch.emoji, style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(sch.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    if (sch.isStrictMode) StatusPill("STRICT", p.proGold)
                                }
                                Text(
                                    "${TimeFormatters.formatMinuteOfDay(sch.startMinuteOfDay)} – ${TimeFormatters.formatMinuteOfDay(sch.endMinuteOfDay)} · ${sch.daysOfWeek.size} days/wk",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = p.textMuted,
                                )
                                if (sch.locationLabel.isNotBlank()) {
                                    Text("📍 ${sch.locationLabel} (${sch.locationRadiusMeters}m)", style = MaterialTheme.typography.labelSmall, color = p.secondary)
                                }
                            }
                            RegainSwitch(
                                checked = sch.isEnabled,
                                onCheckedChange = { vm.saveSchedule(sch.copy(isEnabled = it)) },
                            )
                        }
                    }
                }
            }

            BlocksSection.WEB -> {
                item {
                    GlassCard(borderColor = if (serviceHealth.dnsVpnRunning) p.primary.copy(alpha = 0.6f) else p.surfaceBorder) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Language, null, tint = p.primary, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Local DNS Shield (VpnService)", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                                Text(
                                    if (serviceHealth.dnsVpnRunning) {
                                        "LIVE · ${serviceHealth.dnsBlockedCount} blocked${if (serviceHealth.lastDnsBlockedDomain.isNotBlank()) " (last: ${serviceHealth.lastDnsBlockedDomain})" else ""}"
                                    } else {
                                        "On-device DNS-only filter (zero Accessibility, zero HTTPS inspection). Note: Android permits 1 active VPN app at a time."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (serviceHealth.dnsVpnRunning) p.primary else p.textMuted,
                                )
                            }
                            RegainSwitch(
                                checked = settings.dnsVpnEnabled || serviceHealth.dnsVpnRunning,
                                onCheckedChange = { wantOn ->
                                    if (wantOn) {
                                        val prep = VpnService.prepare(context)
                                        if (prep != null) vpnPermissionLauncher.launch(prep)
                                        else vm.setDnsVpnState(true)
                                    } else {
                                        vm.setDnsVpnState(false)
                                    }
                                },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        ToggleLine("Safe Search Preference", settings.safeSearchEnabled) {
                            vm.updateSettings { s -> s.copy(safeSearchEnabled = it) }
                        }
                    }
                }

                item {
                    SectionHeader(title = "Category Shields", subtitle = "Adult filter is always free; extra categories are Pro")
                }

                items(WebsiteCategory.entries) { category ->
                    val enabled = category in settings.blockedWebsiteCategories
                    GlassCard(contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(category.label, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    if (category.isPro) ProBadge(unlocked = settings.isProUnlocked)
                                }
                            }
                            RegainSwitch(
                                checked = enabled,
                                onCheckedChange = { vm.toggleWebsiteCategory(category) },
                                activeColor = if (category == WebsiteCategory.ADULT) p.danger else p.primary,
                            )
                        }
                    }
                }

                item {
                    GlassCard {
                        Text("Custom Blocked Websites", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newDomain,
                                onValueChange = { newDomain = it },
                                placeholder = { Text("e.g. twitch.tv or reddit.com") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    if (newDomain.isNotBlank()) {
                                        vm.addBlockedSite(newDomain)
                                        newDomain = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                            ) { Icon(Icons.Rounded.Add, null) }
                        }
                        Spacer(Modifier.height(10.dp))
                        sites.forEach { site ->
                            RuleChipRow(site.domain, site.isEnabled, { vm.toggleBlockedSite(site) }, { vm.deleteBlockedSite(site) })
                        }
                    }
                }
            }

            BlocksSection.STRICT -> {
                item {
                    val lockedNow = settings.isStrictLockedNow(System.currentTimeMillis())
                    GlassCard(borderColor = p.proGold.copy(alpha = 0.65f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, null, tint = p.proGold, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Strict Anti-Cheat Center", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                                    ProBadge(unlocked = settings.isProUnlocked)
                                }
                                Text(
                                    if (lockedNow) "Locked until ${TimeFormatters.formatDateTime(settings.strictLockUntilEpochMillis)}"
                                    else "Prevent bypassing rules, force-stopping, or uninstalling Regain.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (lockedNow) p.proGold else p.textMuted,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(1, 4, 12, 24).forEach { hrs ->
                                Button(
                                    onClick = { vm.activateStrictLockForHours(hrs) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = p.proGold.copy(alpha = 0.18f), contentColor = p.proGold),
                                ) {
                                    Text("${hrs}h", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (lockedNow) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Settings Lock is active. Strict Locks cannot be bypassed early from this screen.",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.proGold,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        ToggleLine("Block Uninstall (Device Admin)", settings.blockUninstallInStrictMode) { on ->
                            if (!on || vm.requirePro("Uninstall Protection")) {
                                vm.updateSettings { s -> s.copy(blockUninstallInStrictMode = on) }
                            }
                        }
                        ToggleLine("Block Settings Force-Stop Bypass", settings.blockSettingsBypassInStrictMode) { on ->
                            if (!on || vm.requirePro("Settings Force-Stop Guard")) {
                                vm.updateSettings { s -> s.copy(blockSettingsBypassInStrictMode = on) }
                            }
                        }
                        ToggleLine("Home Screen Shield during Strict Focus", settings.homeScreenShieldInStrictMode) { on ->
                            if (!on || vm.requirePro("Home Screen Shield")) {
                                vm.updateSettings { s -> s.copy(homeScreenShieldInStrictMode = on) }
                            }
                        }
                        ToggleLine("Block Split-Screen / Floating Bypass", settings.blockSplitScreenInStrictMode) { on ->
                            if (!on || vm.requirePro("Split-Screen Guard")) {
                                vm.updateSettings { s -> s.copy(blockSplitScreenInStrictMode = on) }
                            }
                        }
                        ToggleLine("Prevent Editing Locked Limits", settings.preventLimitEditDuringBlock) {
                            vm.updateSettings { s -> s.copy(preventLimitEditDuringBlock = it) }
                        }
                        ToggleLine("Require Emergency Vow Phrase", settings.requireEmergencyVowPhrase) {
                            vm.updateSettings { s -> s.copy(requireEmergencyVowPhrase = it) }
                        }
                    }
                }

                // Notification Shield & Digest Vault
                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsOff, null, tint = p.secondary, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Notification Shield", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                                Text(
                                    "${mutedNotifs.count { !it.isReviewed }} muted notifications saved in Digest Vault",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = p.textMuted,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        ToggleLine("Silence during Focus Sessions", settings.notificationShieldDuringFocus) {
                            vm.updateSettings { s -> s.copy(notificationShieldDuringFocus = it) }
                        }
                        ToggleLine("Silence during Smart Schedules", settings.notificationShieldDuringSchedules) {
                            vm.updateSettings { s -> s.copy(notificationShieldDuringSchedules = it) }
                        }
                        ToggleLine("Block ALL except Calls & Alarms", settings.notificationBlockAllExceptCalls) {
                            vm.updateSettings { s -> s.copy(notificationBlockAllExceptCalls = it) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { showDigestDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.surfaceElevated, contentColor = p.textPrimary),
                        ) {
                            Text("Open Notification Digest Vault (${mutedNotifs.size})")
                        }
                    }
                }

                // Mindful Pause Preferences
                item {
                    GlassCard {
                        Text("Mindful Pause Breathing Prompt", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        ToggleLine("Enable before guarded apps", settings.mindfulPauseEnabled) { on ->
                            if (!on) requirePinThen("Disable Mindful Pause") { vm.updateSettings { s -> s.copy(mindfulPauseEnabled = false) } }
                            else vm.updateSettings { s -> s.copy(mindfulPauseEnabled = true) }
                        }
                        ToggleLine("Escalating Delays (5s → 10s → 15s → 20s)", settings.escalatingPauseEnabled) {
                            vm.updateSettings { s -> s.copy(escalatingPauseEnabled = it) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Base Pause Duration", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            Text("${settings.mindfulPauseSeconds}s", style = MaterialTheme.typography.labelLarge, color = p.primary)
                        }
                        RegainSlider(
                            value = settings.mindfulPauseSeconds.toFloat(),
                            onValueChange = { vm.updateSettings { s -> s.copy(mindfulPauseSeconds = it.toInt()) } },
                            valueRange = 3f..25f,
                            accentColor = p.primary,
                        )
                    }
                }

                // Cognitive Unlock Friction & Step-Walk Gate
                item {
                    GlassCard {
                        Text("Cognitive Friction Gate", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text("Require solving math or typing a code before allowing a 3-min break.", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                        Spacer(Modifier.height(8.dp))
                        RegainSegmentedControl(
                            options = CognitiveChallengeMode.entries,
                            selected = settings.cognitiveChallengeMode,
                            labelOf = { it.label },
                            onSelect = { next ->
                                if (next == CognitiveChallengeMode.OFF && settings.cognitiveChallengeMode != CognitiveChallengeMode.OFF) {
                                    requirePinThen("Disable Cognitive Gate") { vm.setCognitiveChallengeMode(next) }
                                } else {
                                    vm.setCognitiveChallengeMode(next)
                                }
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        ToggleLine("Step-Walk Unlock", settings.stepUnlockEnabled) { on ->
                            if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !perms.activityRecognitionGranted) {
                                stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            } else if (!on) {
                                requirePinThen("Disable Step-Walk Unlock") {
                                    vm.updateSettings { s -> s.copy(stepUnlockEnabled = false) }
                                }
                            } else {
                                vm.updateSettings { s -> s.copy(stepUnlockEnabled = true) }
                            }
                        }
                        if (settings.stepUnlockEnabled) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Steps Required", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                                Text("${settings.stepUnlockTarget} steps", style = MaterialTheme.typography.labelLarge, color = p.primary)
                            }
                            RegainSlider(
                                value = settings.stepUnlockTarget.toFloat(),
                                onValueChange = { vm.updateSettings { s -> s.copy(stepUnlockTarget = (it.toInt() / 10) * 10) } },
                                valueRange = 10f..150f,
                            )
                        }
                    }
                }

                // DIY Physical NFC / Printable QR / Barcode Key
                item {
                    val nowDate = java.time.LocalDate.now()
                    val monthKey = nowDate.year * 100 + nowDate.monthValue
                    val emergencyLeft = if (settings.physicalKeyResetMonthKey != monthKey) 2 else settings.physicalKeyEmergencyLeft
                    GlassCard(borderColor = if (settings.physicalKeyEnabled) p.proGold.copy(alpha = 0.6f) else p.surfaceBorder) {
                        Text("DIY Physical NFC / QR / Barcode Key", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text(
                            if (settings.physicalKeyEnabled) "Paired: ${settings.physicalKeyLabel} · $emergencyLeft emergency bypasses left this month"
                            else "Replace $59 hardware pucks using any NFC sticker, printed QR code, or household barcode.",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (settings.physicalKeyEnabled) p.proGold else p.textMuted,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    if (settings.physicalKeyEnabled) {
                                        requirePinThen("Re-Pair Physical Key") { showPhysicalKeyDialog = true }
                                    } else {
                                        showPhysicalKeyDialog = true
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = p.surfaceElevated, contentColor = p.textPrimary),
                            ) { Text(if (settings.physicalKeyEnabled) "Re-Pair Key" else "Pair Key") }
                            if (settings.physicalKeyEnabled) {
                                Button(
                                    onClick = { unlockBarcodeLauncher.launch(null) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = p.primaryDim, contentColor = p.primary),
                                ) { Text("Scan Unlock") }
                            }
                        }
                        if (settings.physicalKeyEnabled) {
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = { vm.usePhysicalKeyEmergencyBypass() }) { Text("Emergency Bypass", color = p.warning) }
                                TextButton(onClick = {
                                    requirePinThen("Unpair Physical Key") {
                                        vm.clearPhysicalKey(authorized = settings.partnerPinEnabled)
                                    }
                                }) { Text("Unpair", color = p.danger) }
                            }
                        }
                    }
                }

                // Delayed Rule Cooldown & Offline Accountability Partner PIN
                item {
                    GlassCard {
                        Text("Anti-Impulse Cooldown & Partner PIN", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Rule-Weakening Cooldown", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            Text(if (settings.ruleEditCooldownMinutes == 0) "Off" else "${settings.ruleEditCooldownMinutes}m delay", style = MaterialTheme.typography.labelLarge, color = p.secondary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(0, 5, 15, 60).forEach { mins ->
                                val picked = settings.ruleEditCooldownMinutes == mins
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (picked) p.secondary.copy(alpha = 0.2f) else p.surfaceElevated)
                                        .clickable {
                                            if (mins < settings.ruleEditCooldownMinutes) {
                                                requirePinThen("Lower Rule Cooldown") { vm.setRuleEditCooldownMinutes(mins) }
                                            } else {
                                                vm.setRuleEditCooldownMinutes(mins)
                                            }
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(if (mins == 0) "Off" else "${mins}m", color = if (picked) p.secondary else p.textMuted, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (settings.pendingRuleChanges.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            settings.pendingRuleChanges.forEach { ch ->
                                val ready = System.currentTimeMillis() >= ch.unlockAtMillis
                                val minsLeft = ((ch.unlockAtMillis - System.currentTimeMillis() + 59_999L) / 60_000L).coerceAtLeast(0)
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${ch.label} (${if (ready) "Ready" else "${minsLeft}m left"})", style = MaterialTheme.typography.labelMedium, color = p.textPrimary, modifier = Modifier.weight(1f))
                                    if (ready) TextButton(onClick = { vm.executePendingCooldown(ch) }) { Text("Apply", color = p.primary) }
                                    TextButton(onClick = { vm.cancelPendingCooldown(ch.id) }) { Text("Keep", color = p.danger) }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        ToggleLine("Pause Overlays During Phone Calls", settings.pauseOnPhoneCall) {
                            vm.updateSettings { s -> s.copy(pauseOnPhoneCall = it) }
                        }
                        ToggleLine("Auto-DND During Deep Focus", settings.autoDndDuringFocus) { on ->
                            if (on && !perms.dndPolicyGranted) PermissionHelper.openDndPolicySettings(context)
                            vm.updateSettings { s -> s.copy(autoDndDuringFocus = on) }
                        }
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = { showPartnerPinDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = p.surfaceElevated, contentColor = p.textPrimary),
                        ) {
                            Text(if (settings.partnerPinEnabled) "Manage Offline Partner PIN (Active)" else "Set Offline Accountability Partner PIN")
                        }
                    }
                }

                // Service Reliability Watchdog & Live Heartbeat Diagnostic
                item {
                    GlassCard(borderColor = if (serviceHealth.usageMonitorRunning) p.primary.copy(alpha = 0.5f) else p.warning.copy(alpha = 0.6f)) {
                        Text("Service Reliability Watchdog", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                        Text(
                            "Monitors Regain's zero-Accessibility UsageStats App Guard.",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.textMuted,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("UsageStats App Guard", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            Text(
                                if (serviceHealth.usageMonitorRunning) "LIVE · ${serviceHealth.monitorEventCount} switches"
                                else "STOPPED",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (serviceHealth.usageMonitorRunning) p.primary else p.warning,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Last Guard Heartbeat", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            Text(
                                if (serviceHealth.lastMonitorPollMillis > 0L) TimeFormatters.formatRelativeAgo(serviceHealth.lastMonitorPollMillis)
                                else "Waiting for poll",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Notification Listener", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            Text(
                                if (serviceHealth.notificationListenerConnected) "CONNECTED" else "NOT CONNECTED",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (serviceHealth.notificationListenerConnected) p.primary else p.textMuted,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                vm.refreshSystemState()
                                if (!perms.usageStatsGranted) PermissionHelper.openUsageAccessSettings(context)
                                else PermissionHelper.openBatteryOptimizationSettings(context)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = p.surfaceElevated, contentColor = p.textPrimary),
                        ) {
                            Text(if (!perms.usageStatsGranted) "Enable Usage Access" else "Check Battery Optimization")
                        }
                    }
                }
            }
        }
    }

    editingApp?.let { (app, rule) ->
        AppRuleEditorDialog(
            app = app,
            initial = rule,
            groups = groups,
            isPro = settings.isProUnlocked,
            onSave = {
                vm.saveAppRule(it)
                editingApp = null
            },
            onDismiss = { editingApp = null },
        )
    }
    if (showGroupDialog) {
        CreateAppGroupDialog(
            apps = apps,
            onSave = {
                vm.saveAppGroup(it)
                showGroupDialog = false
            },
            onDismiss = { showGroupDialog = false },
        )
    }
    if (showNewScheduleDialog || editingSchedule != null) {
        ScheduleEditorDialog(
            initial = editingSchedule,
            groups = groups,
            isPro = settings.isProUnlocked,
            onSave = {
                vm.saveSchedule(it)
                showNewScheduleDialog = false
                editingSchedule = null
            },
            onDelete = editingSchedule?.let { sch ->
                {
                    vm.deleteSchedule(sch)
                    editingSchedule = null
                }
            },
            onDismiss = {
                showNewScheduleDialog = false
                editingSchedule = null
            },
        )
    }
    if (showDigestDialog) {
        NotificationDigestDialog(
            items = mutedNotifs,
            onMarkReviewed = { vm.markNotificationsReviewed() },
            onClearAll = { vm.clearNotifications() },
            onDismiss = { showDigestDialog = false },
        )
    }
    if (showImportYtDialog) {
        var rawYt by remember { mutableStateOf("") }
        androidx.compose.ui.window.Dialog(onDismissRequest = { showImportYtDialog = false }) {
            androidx.compose.material3.Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Import YouTube Allowlist JSON", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    OutlinedTextField(
                        value = rawYt,
                        onValueChange = { rawYt = it },
                        label = { Text("Paste exported allowlist JSON") },
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showImportYtDialog = false }) { Text("Cancel", color = p.textMuted) }
                        Button(onClick = { vm.importYoutubeJson(rawYt); showImportYtDialog = false }) { Text("Import") }
                    }
                }
            }
        }
    }
    if (showPhysicalKeyDialog) {
        PhysicalKeySetupDialog(
            nfcAvailable = perms.nfcAvailable,
            scannedNfcTag = scannedNfcTag,
            onPair = { raw, lbl -> vm.savePhysicalKey(raw, lbl, authorized = true) },
            onScanQrCamera = { pairBarcodeLauncher.launch(null) },
            onSharePrintableQr = { token ->
                val bmp = QrCodeUtil.generateQrBitmap(token, 720)
                if (bmp != null) {
                    QrCodeUtil.shareBitmapPng(context, bmp, "regain_physical_key.png", "Print Regain Physical Key QR")
                } else false
            },
            onDismiss = {
                scannedNfcTag = null
                showPhysicalKeyDialog = false
            },
        )
    }
    pendingPinGate?.let { (title, action) ->
        PartnerPinConfirmDialog(
            title = title,
            subtitle = "Enter your Accountability Partner PIN to continue.",
            onVerify = { vm.verifyPartnerPin(it) },
            onSuccess = action,
            onDismiss = { pendingPinGate = null },
        )
    }
    if (showPartnerPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        androidx.compose.ui.window.Dialog(onDismissRequest = { showPartnerPinDialog = false }) {
            androidx.compose.material3.Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (settings.partnerPinEnabled) "Verify or Clear Partner PIN" else "Set Accountability Partner PIN",
                        style = MaterialTheme.typography.titleLarge,
                        color = p.textPrimary,
                    )
                    Text(
                        "Stored as a salted SHA-256 hash on-device (never plain text). Hand this PIN to a friend or family member.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textMuted,
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it },
                        label = { Text("4+ char PIN / passphrase") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showPartnerPinDialog = false }) { Text("Cancel", color = p.textMuted) }
                        if (settings.partnerPinEnabled) {
                            Button(onClick = {
                                if (vm.verifyAndDisablePartnerPin(pinInput)) showPartnerPinDialog = false
                            }) { Text("Unlock & Clear") }
                        } else {
                            Button(onClick = {
                                vm.setPartnerPin(pinInput)
                                showPartnerPinDialog = false
                            }) { Text("Save PIN") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ToggleLine(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val p = RegainColors.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = p.textSecondary, modifier = Modifier.weight(1f).padding(end = 10.dp))
        RegainSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun RuleChipRow(
    label: String,
    enabled: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val p = RegainColors.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.surfaceElevated)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) p.textPrimary else p.textMuted,
            modifier = Modifier.weight(1f),
        )
        RegainSwitch(checked = enabled, onCheckedChange = { onToggle() })
        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.Delete, null, tint = p.textMuted, modifier = Modifier.size(16.dp))
        }
    }
}
