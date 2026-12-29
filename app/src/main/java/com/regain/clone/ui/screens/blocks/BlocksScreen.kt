package com.regain.clone.ui.screens.blocks

import android.Manifest
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Wifi
import com.regain.clone.ui.components.ChoiceChip
import com.regain.clone.ui.components.ExpandableRow
import com.regain.clone.ui.components.GroupDivider
import com.regain.clone.ui.components.GroupedSection
import com.regain.clone.ui.components.IconTile
import com.regain.clone.ui.components.NavRow
import com.regain.clone.ui.components.NoticeBar
import com.regain.clone.ui.components.ScreenHeader
import android.app.Activity
import android.net.VpnService
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.regain.clone.RegainApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.regain.clone.data.db.AppRuleEntity
import com.regain.clone.data.db.ScheduleEntity
import com.regain.clone.data.model.CognitiveChallengeMode
import com.regain.clone.data.model.InstalledAppInfo
import com.regain.clone.data.model.WebsiteCategory
import com.regain.clone.service.PermissionHelper
import com.regain.clone.util.QrCodeUtil
import com.regain.clone.ui.components.AppIconBadge
import com.regain.clone.ui.components.ProBadge
import com.regain.clone.ui.components.RegainSegmentedControl
import com.regain.clone.ui.components.RegainSlider
import com.regain.clone.ui.components.RegainSwitch
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.viewmodel.RegainViewModel
import com.regain.clone.util.TimeFormatters

enum class BlocksSection(val label: String) {
    APPS("Apps"),
    SCHEDULES("Schedules"),
    WEB("Websites"),
    STRICT("Strict"),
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
    var showPhysicalKeyDialog by remember { mutableStateOf(false) }
    var showPartnerPinDialog by remember { mutableStateOf(false) }
    var pendingPinGate by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var scannedNfcTag by remember { mutableStateOf<String?>(null) }
    var newDomain by remember { mutableStateOf("") }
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
            val matchesTag = classFilter == "ALL" || rule != null &&
                (rule.isBlockedAlways || rule.blockDuringFocus || rule.dailyLimitMinutes > 0 || rule.dailyOpenLimit > 0 ||
                    rule.sessionAllowanceMinutes > 0 || rule.mindfulPauseEnabled)
            matchesQuery && matchesTag
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            ScreenHeader(
                "Blocks",
                if (metrics.todayBlocksCount > 0) {
                    "${metrics.todayBlocksCount} blocked · ${TimeFormatters.formatDurationShort(metrics.estimatedMinutesSavedToday)} saved today"
                } else {
                    "Choose what to block, and when"
                },
            )
        }

        item(key = "sections") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BlocksSection.entries.forEach { sec ->
                    ChoiceChip(sec.label, sec == section) { section = sec }
                }
            }
        }

        if (!perms.usageStatsGranted || !perms.overlayGranted) {
            item(key = "permission") {
                NoticeBar(
                    title = "Blocking is not on yet",
                    message = if (!perms.usageStatsGranted) "Allow usage access so apps can be blocked."
                    else "Allow display over other apps so the block screen can show.",
                    accent = p.warning,
                    actionLabel = "Turn on",
                    onClick = {
                        if (!perms.usageStatsGranted) PermissionHelper.openUsageAccessSettings(context)
                        else PermissionHelper.openOverlaySettings(context)
                    },
                )
            }
        }

        // Only shown when something is wrong, in place of a permanent status panel.
        if (perms.usageStatsGranted && perms.overlayGranted && !serviceHealth.usageMonitorRunning) {
            item(key = "stopped") {
                NoticeBar(
                    title = "Blocking has stopped",
                    message = "Let the app run without battery limits.",
                    accent = p.warning,
                    actionLabel = "Fix",
                    onClick = {
                        vm.refreshSystemState()
                        PermissionHelper.openBatteryOptimizationSettings(context)
                    },
                )
            }
        }

        when (section) {
            BlocksSection.APPS -> {
                item(key = "groups") {
                    GroupedSection {
                        groups.forEach { grp ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(grp.emoji, style = MaterialTheme.typography.headlineMedium)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(grp.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    Text(
                                        "${grp.packages.size} apps · ${grp.sharedDailyLimitMinutes}m a day together",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = p.textMuted,
                                    )
                                }
                                RegainSwitch(checked = grp.isEnabled, onCheckedChange = { vm.saveAppGroup(grp.copy(isEnabled = it)) })
                                IconButton(onClick = { vm.deleteAppGroup(grp) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete group", tint = p.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                            GroupDivider()
                        }
                        NavRow(Icons.Rounded.Add, "New app group", "One shared daily limit for several apps") { showGroupDialog = true }
                    }
                }

                item(key = "search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = p.textMuted) },
                        placeholder = { Text("Search your apps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("ALL" to "All apps", "LIMITED" to "Blocked or limited").forEach { (key, lbl) ->
                            ChoiceChip(lbl, classFilter == key) { classFilter = key }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (settings.isProUnlocked) "Tap an app to block or limit it." else "Tap an app to block or limit it. Free plan: 3 limits.",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textMuted,
                    )
                }

                items(filteredApps, key = { it.packageName }) { app ->
                    val existingGroupId = groups.firstOrNull { app.packageName in it.packages }?.id
                    val rule = rulesMap[app.packageName] ?: AppRuleEntity(
                        packageName = app.packageName,
                        appName = app.appName,
                        blockDuringFocus = existingGroupId != null,
                        groupId = existingGroupId,
                    )
                    val limit = when {
                        rule.isBlockedAlways -> "Always blocked"
                        rule.dailyLimitMinutes > 0 -> "${rule.dailyLimitMinutes}m a day"
                        rule.dailyOpenLimit > 0 -> "${rule.dailyOpenLimit} opens a day"
                        rule.blockDuringFocus -> "In focus"
                        rule.mindfulPauseEnabled -> "Pause"
                        else -> ""
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { editingApp = app to rule }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIconBadge(app.appName, vm.getAppIcon(app.packageName), size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, maxLines = 1)
                            Text(
                                "${TimeFormatters.formatDurationShort(app.todayUsageMinutes)} today",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted,
                            )
                        }
                        if (limit.isNotEmpty()) {
                            Text(
                                limit,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (rule.isBlockedAlways) p.danger else p.primary,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted)
                    }
                }
            }

            BlocksSection.SCHEDULES -> {
                item(key = "schedules") {
                    GroupedSection(title = if (settings.isProUnlocked) "Your schedules" else "Your schedules · free plan allows 1") {
                        schedules.forEach { sch ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { editingSchedule = sch }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(sch.emoji, style = MaterialTheme.typography.headlineMedium)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(sch.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    Text(
                                        "${TimeFormatters.formatMinuteOfDay(sch.startMinuteOfDay)} – ${TimeFormatters.formatMinuteOfDay(sch.endMinuteOfDay)} · ${sch.daysOfWeek.size} days" +
                                            if (sch.isStrictMode) " · No breaks" else "",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = p.textMuted,
                                    )
                                    val blocks = listOfNotNull(
                                        groups.firstOrNull { it.id == sch.groupId }?.name,
                                        "${sch.packages.size} apps".takeIf { sch.packages.isNotEmpty() },
                                    ).joinToString(" + ")
                                    Text(
                                        if (blocks.isEmpty()) "No apps chosen" else "Blocks $blocks",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (blocks.isEmpty()) p.warning else p.textMuted,
                                    )
                                }
                                RegainSwitch(checked = sch.isEnabled, onCheckedChange = { vm.saveSchedule(sch.copy(isEnabled = it)) })
                            }
                            GroupDivider()
                        }
                        NavRow(Icons.Rounded.Add, "New schedule", "Block apps at set times") { showNewScheduleDialog = true }
                    }
                }

                item(key = "bedtime") {
                    val start = TimeFormatters.formatMinuteOfDay(settings.bedtimeStartMinute)
                    val end = TimeFormatters.formatMinuteOfDay(settings.bedtimeEndMinute)
                    GroupedSection {
                        ExpandableRow(
                            Icons.Rounded.Bedtime,
                            "Bedtime",
                            if (settings.bedtimeEnabled) "On · $start to $end" else "Off",
                        ) {
                            ToggleLine("Block my apps at night", settings.bedtimeEnabled) {
                                vm.updateSettings { s -> s.copy(bedtimeEnabled = it) }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Starts", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                                Text(start, style = MaterialTheme.typography.labelLarge, color = p.secondary)
                            }
                            RegainSlider(
                                value = (settings.bedtimeStartMinute / 30).toFloat(),
                                onValueChange = { vm.updateSettings { s -> s.copy(bedtimeStartMinute = it.toInt() * 30) } },
                                valueRange = 0f..47f,
                                accentColor = p.secondary,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Ends", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                                Text(end, style = MaterialTheme.typography.labelLarge, color = p.secondary)
                            }
                            RegainSlider(
                                value = (settings.bedtimeEndMinute / 30).toFloat(),
                                onValueChange = { vm.updateSettings { s -> s.copy(bedtimeEndMinute = it.toInt() * 30) } },
                                valueRange = 0f..47f,
                                accentColor = p.secondary,
                            )
                            ToggleLine("No breaks at bedtime (Pro)", settings.bedtimeStrictMode) { on ->
                                if (!on || vm.requirePro("Bedtime Strict Mode")) {
                                    vm.updateSettings { s -> s.copy(bedtimeStrictMode = on) }
                                }
                            }
                        }
                        GroupDivider()
                        ExpandableRow(
                            Icons.Rounded.Wifi,
                            "Switch by Wi-Fi",
                            if (settings.contextAutoScheduleEnabled) "On" else "Off",
                        ) {
                            ToggleLine("Start a schedule on its Wi-Fi", settings.contextAutoScheduleEnabled) { on ->
                                if (on && !perms.locationGranted) {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                }
                                vm.updateSettings { s -> s.copy(contextAutoScheduleEnabled = on) }
                            }
                            if (serviceHealth.activeWifiSsid.isNotBlank()) {
                                Text("Connected to ${serviceHealth.activeWifiSsid}", style = MaterialTheme.typography.labelMedium, color = p.primary)
                            } else if (settings.contextAutoScheduleEnabled && !perms.locationGranted) {
                                Text("Allow precise location so Android can share the Wi-Fi name.", style = MaterialTheme.typography.labelMedium, color = p.warning)
                            }
                        }
                    }
                }
            }

            BlocksSection.WEB -> {
                item(key = "web-switch") {
                    GroupedSection {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconTile(Icons.Rounded.Language, p.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Block websites", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Text(
                                    if (serviceHealth.dnsVpnRunning) {
                                        "On · ${serviceHealth.dnsBlockedCount} blocked"
                                    } else {
                                        "Off. Uses your phone's VPN, so other VPN apps stop."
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
                        GroupDivider()
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                            ToggleLine("Safe search", settings.safeSearchEnabled) {
                                vm.updateSettings { s -> s.copy(safeSearchEnabled = it) }
                            }
                            Text(
                                "Filters Google, Bing and DuckDuckGo results while website blocking is on.",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                    }
                }

                item(key = "web-categories") {
                    GroupedSection(title = "What to block") {
                        WebsiteCategory.entries.forEachIndexed { index, category ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(category.label, style = MaterialTheme.typography.bodyLarge, color = p.textPrimary, modifier = Modifier.weight(1f))
                                if (category.isPro) ProBadge(unlocked = settings.isProUnlocked)
                                Spacer(Modifier.width(8.dp))
                                RegainSwitch(
                                    checked = category in settings.blockedWebsiteCategories,
                                    onCheckedChange = { vm.toggleWebsiteCategory(category) },
                                    activeColor = if (category == WebsiteCategory.ADULT) p.danger else p.primary,
                                )
                            }
                            if (index < WebsiteCategory.entries.lastIndex) GroupDivider(startInset = 14.dp)
                        }
                    }
                }

                item(key = "web-custom") {
                    GroupedSection(title = "Your own sites") {
                        Column(Modifier.padding(14.dp)) {
                            AddLine(newDomain, { newDomain = it }, "e.g. reddit.com") {
                                vm.addBlockedSite(newDomain)
                                newDomain = ""
                            }
                            sites.forEach { site ->
                                RuleChipRow(site.domain, site.isEnabled, { vm.toggleBlockedSite(site) }, { vm.deleteBlockedSite(site) })
                            }
                        }
                    }
                }
            }

            BlocksSection.STRICT -> {
                item(key = "strict") {
                    val lockedNow = settings.isStrictLockedNow(System.currentTimeMillis())
                    val nowDate = java.time.LocalDate.now()
                    val monthKey = nowDate.year * 100 + nowDate.monthValue
                    val emergencyLeft = if (settings.physicalKeyResetMonthKey != monthKey) 2 else settings.physicalKeyEmergencyLeft
                    val waiting = settings.pendingRuleChanges.size
                    GroupedSection {
                        ExpandableRow(
                            Icons.Rounded.Lock,
                            "Strict lock",
                            if (lockedNow) "Locked until ${TimeFormatters.formatDateTime(settings.strictLockUntilEpochMillis)}"
                            else "Commit for a few hours",
                            iconTint = p.proGold,
                            summaryColor = if (lockedNow) p.proGold else null,
                        ) {
                            Text(
                                "While locked: no 3-minute breaks, and you can't remove blocked websites, app groups or no-break schedules.",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(1, 4, 12, 24).forEach { hrs ->
                                    // A real button: one tap starts the lock.
                                    Button(
                                        onClick = { vm.activateStrictLockForHours(hrs) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = p.proGold.copy(alpha = 0.18f), contentColor = p.proGold),
                                    ) { Text("${hrs}h") }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            RuleSwitch(
                                "Block the home screen too",
                                "Only during a Strict focus session.",
                                settings.homeScreenShieldInStrictMode,
                            ) { on ->
                                if (!on || vm.requirePro("Home Screen Shield")) {
                                    vm.updateSettings { s -> s.copy(homeScreenShieldInStrictMode = on) }
                                }
                            }
                            RuleSwitch(
                                "Freeze no-break apps",
                                "Apps marked No breaks can't be edited while locked.",
                                settings.preventLimitEditDuringBlock,
                            ) {
                                vm.updateSettings { s -> s.copy(preventLimitEditDuringBlock = it) }
                            }
                            RuleSwitch(
                                "Type a promise to quit",
                                "Needed to end a Strict focus session early.",
                                settings.requireEmergencyVowPhrase,
                            ) {
                                vm.updateSettings { s -> s.copy(requireEmergencyVowPhrase = it) }
                            }
                            Text(
                                "To stop the app being uninstalled, turn on Uninstall protection in Profile, Permissions.",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted,
                            )
                        }
                        GroupDivider()
                        ExpandableRow(
                            Icons.Rounded.HourglassTop,
                            "Slow me down",
                            listOfNotNull(
                                "Pause ${settings.mindfulPauseSeconds}s".takeIf { settings.mindfulPauseEnabled },
                                settings.cognitiveChallengeMode.takeIf { it != CognitiveChallengeMode.OFF }?.label,
                                "walk ${settings.stepUnlockTarget} steps".takeIf { settings.stepUnlockEnabled },
                            ).joinToString(" · ").ifEmpty { "Off" },
                        ) {
                            RuleSwitch(
                                "Pause before opening",
                                "A countdown for apps where you turned on Pause before it opens.",
                                settings.mindfulPauseEnabled,
                                details = {
                                    ToggleLine("Wait longer each time", settings.escalatingPauseEnabled) {
                                        vm.updateSettings { s -> s.copy(escalatingPauseEnabled = it) }
                                    }
                                    Text("Countdown: ${settings.mindfulPauseSeconds}s", style = MaterialTheme.typography.labelLarge, color = p.primary)
                                    RegainSlider(
                                        value = settings.mindfulPauseSeconds.toFloat(),
                                        onValueChange = { vm.updateSettings { s -> s.copy(mindfulPauseSeconds = it.toInt()) } },
                                        valueRange = 3f..25f,
                                        accentColor = p.primary,
                                    )
                                },
                            ) { on ->
                                if (!on) requirePinThen("Disable Mindful Pause") { vm.updateSettings { s -> s.copy(mindfulPauseEnabled = false) } }
                                else vm.updateSettings { s -> s.copy(mindfulPauseEnabled = true) }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Before a 3-minute break", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                            Text("Solve this first.", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                            Spacer(Modifier.height(6.dp))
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
                            RuleSwitch(
                                "Walk to unlock",
                                "Take some steps before the break is allowed.",
                                settings.stepUnlockEnabled,
                                details = {
                                    Text("${settings.stepUnlockTarget} steps", style = MaterialTheme.typography.labelLarge, color = p.primary)
                                    RegainSlider(
                                        value = settings.stepUnlockTarget.toFloat(),
                                        onValueChange = { vm.updateSettings { s -> s.copy(stepUnlockTarget = (it.toInt() / 10) * 10) } },
                                        valueRange = 10f..150f,
                                    )
                                },
                            ) { on ->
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
                        }
                        GroupDivider()
                        ExpandableRow(
                            Icons.Rounded.NotificationsOff,
                            "Quiet notifications",
                            "${mutedNotifs.count { !it.isReviewed }} saved for later",
                        ) {
                            ToggleLine("While focusing", settings.notificationShieldDuringFocus) {
                                vm.updateSettings { s -> s.copy(notificationShieldDuringFocus = it) }
                            }
                            ToggleLine("During schedules", settings.notificationShieldDuringSchedules) {
                                vm.updateSettings { s -> s.copy(notificationShieldDuringSchedules = it) }
                            }
                            ToggleLine("From every app, except calls and alarms", settings.notificationBlockAllExceptCalls) {
                                vm.updateSettings { s -> s.copy(notificationBlockAllExceptCalls = it) }
                            }
                            ToggleLine("Turn on Do Not Disturb while focusing", settings.autoDndDuringFocus) { on ->
                                if (on && !perms.dndPolicyGranted) PermissionHelper.openDndPolicySettings(context)
                                vm.updateSettings { s -> s.copy(autoDndDuringFocus = on) }
                            }
                            ToggleLine("Don't show block screens during calls", settings.pauseOnPhoneCall) {
                                vm.updateSettings { s -> s.copy(pauseOnPhoneCall = it) }
                            }
                            TextButton(onClick = { showDigestDialog = true }) {
                                Text("See saved notifications (${mutedNotifs.size})", color = p.primary)
                            }
                        }
                        GroupDivider()
                        ExpandableRow(
                            Icons.Rounded.Key,
                            "Extra locks",
                            listOfNotNull(
                                "$waiting change waiting".takeIf { waiting > 0 },
                                "${settings.ruleEditCooldownMinutes}m wait".takeIf { settings.ruleEditCooldownMinutes > 0 },
                                "PIN set".takeIf { settings.partnerPinEnabled },
                                "key paired".takeIf { settings.physicalKeyEnabled },
                            ).joinToString(" · ").ifEmpty { "For when willpower isn't enough" },
                        ) {
                            Text("Wait before loosening a block", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                            Text("A change that makes things easier only counts after this long.", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(0, 5, 15, 60).forEach { mins ->
                                    ChoiceChip(
                                        if (mins == 0) "Off" else "${mins}m",
                                        settings.ruleEditCooldownMinutes == mins,
                                        Modifier.weight(1f),
                                    ) {
                                        if (mins < settings.ruleEditCooldownMinutes) {
                                            requirePinThen("Lower Rule Cooldown") { vm.setRuleEditCooldownMinutes(mins) }
                                        } else {
                                            vm.setRuleEditCooldownMinutes(mins)
                                        }
                                    }
                                }
                            }
                            settings.pendingRuleChanges.forEach { ch ->
                                val ready = System.currentTimeMillis() >= ch.unlockAtMillis
                                val minsLeft = ((ch.unlockAtMillis - System.currentTimeMillis() + 59_999L) / 60_000L).coerceAtLeast(0)
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${ch.label} (${if (ready) "Ready" else "${minsLeft}m left"})", style = MaterialTheme.typography.labelMedium, color = p.textPrimary, modifier = Modifier.weight(1f))
                                    if (ready) TextButton(onClick = { vm.executePendingCooldown(ch) }) { Text("Apply", color = p.primary) }
                                    TextButton(onClick = { vm.cancelPendingCooldown(ch.id) }) { Text("Keep", color = p.danger) }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Partner PIN", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                            Text("A friend keeps it. You need them to switch protections off.", style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                            TextButton(onClick = { showPartnerPinDialog = true }) {
                                Text(if (settings.partnerPinEnabled) "Manage PIN" else "Set a PIN", color = p.primary)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Unlock key", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                            Text(
                                if (settings.physicalKeyEnabled) "Scan it to end a strict lock early. $emergencyLeft emergency skips left this month."
                                else "An NFC sticker, QR code or barcode you scan to end a strict lock early.",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                TextButton(
                                    onClick = {
                                        if (settings.physicalKeyEnabled) {
                                            requirePinThen("Re-Pair Physical Key") { showPhysicalKeyDialog = true }
                                        } else {
                                            showPhysicalKeyDialog = true
                                        }
                                    },
                                ) { Text(if (settings.physicalKeyEnabled) "Pair again" else "Pair a key", color = p.primary) }
                                if (settings.physicalKeyEnabled) {
                                    TextButton(onClick = { unlockBarcodeLauncher.launch(null) }) { Text("Scan", color = p.primary) }
                                    TextButton(onClick = { vm.usePhysicalKeyEmergencyBypass() }) { Text("Skip", color = p.warning) }
                                    TextButton(onClick = {
                                        requirePinThen("Unpair Physical Key") {
                                            vm.clearPhysicalKey(authorized = settings.partnerPinEnabled)
                                        }
                                    }) { Text("Unpair", color = p.danger) }
                                }
                            }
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
            canBlock = perms.usageStatsGranted && perms.overlayGranted,
            pauseEnabled = settings.mindfulPauseEnabled,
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

/** A text field with its add button. Blank input is ignored. */
@Composable
private fun AddLine(value: String, onChange: (String) -> Unit, hint: String, onAdd: () -> Unit) {
    val p = RegainColors.palette
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            placeholder = { Text(hint) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
        )
        IconButton(onClick = { if (value.isNotBlank()) onAdd() }) {
            Icon(Icons.Rounded.Add, contentDescription = "Add", tint = p.primary)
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
