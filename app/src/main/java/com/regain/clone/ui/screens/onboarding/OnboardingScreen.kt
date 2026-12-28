package com.regain.clone.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.regain.clone.ui.components.riseIn
import com.regain.clone.ui.components.selectionBounce
import com.regain.clone.ui.components.ConfettiBurst
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.regain.clone.data.model.GoalPreset
import com.regain.clone.data.model.RegaMood
import com.regain.clone.service.PermissionHelper
import com.regain.clone.ui.components.BlockingRadar
import com.regain.clone.ui.components.AppIconBadge
import com.regain.clone.ui.components.GlassCard
import com.regain.clone.ui.components.GroupDivider
import com.regain.clone.ui.components.GroupedSection
import com.regain.clone.ui.components.IconTile
import com.regain.clone.ui.components.PermissionRow
import com.regain.clone.ui.components.ProBadge
import com.regain.clone.ui.components.RegaMascot
import com.regain.clone.ui.components.RegainPrimaryButton
import com.regain.clone.ui.components.RegainScreenBackdrop
import com.regain.clone.ui.components.RegainSlider
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.viewmodel.RegainViewModel
import com.regain.clone.util.TimeFormatters

@Composable
fun OnboardingScreen(vm: RegainViewModel) {
    val p = RegainColors.palette
    val context = LocalContext.current
    val installedApps by vm.installedApps.collectAsState()
    val perms by vm.permissions.collectAsState()
    val settings by vm.settings.collectAsState()

    var step by remember { mutableIntStateOf(0) }
    var showIntro by remember { mutableStateOf(false) }
    var leavingIntro by remember { mutableStateOf(false) }
    var showStory by remember { mutableStateOf(false) }
    var selectedGoal by remember { mutableStateOf(GoalPreset.DEEP_WORK) }
    var dailyFocusMin by remember { mutableIntStateOf(180) }
    var dailyScreenMin by remember { mutableIntStateOf(150) }
    var selectedApps by remember { mutableStateOf(emptySet<String>()) }
    var initializedDefaults by remember { mutableStateOf(false) }
    var appSearch by remember { mutableStateOf("") }
    val haptics = LocalHapticFeedback.current

    // Default-select only distracting apps actually installed on this phone
    if (!initializedDefaults && installedApps.isNotEmpty()) {
        val candidates = setOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.linkedin.android",
            "com.snapchat.android",
            "com.reddit.frontpage",
            "com.twitter.android",
            "com.zhiliaoapp.musically",
        )
        selectedApps = installedApps.map { it.packageName }.filter { it in candidates }.toSet()
        initializedDefaults = true
    }
    val totalSteps = 5

    RegainScreenBackdrop {
        if (showStory) {
            DotStory(
                capMinutes = dailyScreenMin,
                onSkip = { vm.completeOnboarding(selectedGoal, dailyFocusMin, dailyScreenMin, selectedApps) },
                onFinished = {
                    step = 3
                    showStory = false
                },
            )
        } else Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            // Top bar with crisp segmented progress bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (step > 0) {
                    IconButton(
                        onClick = { step-- },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(p.surface),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = p.textPrimary, modifier = Modifier.size(19.dp))
                    }
                } else {
                    Spacer(Modifier.size(40.dp))
                }
                Row(
                    modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    repeat(totalSteps) { idx ->
                        val fill by animateFloatAsState(
                            targetValue = if (idx <= step) 1f else 0f,
                            animationSpec = tween(450, easing = FastOutSlowInEasing),
                            label = "stepFill",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(p.surfaceBorder),
                        ) {
                            Box(Modifier.fillMaxWidth(fill).fillMaxHeight().background(p.primary))
                        }
                    }
                }
                TextButton(onClick = { vm.completeOnboarding(selectedGoal, dailyFocusMin, dailyScreenMin, selectedApps) }) {
                    Text("Skip", style = MaterialTheme.typography.labelLarge, color = p.textMuted)
                }
            }

            if (showIntro) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    MascotIntro("Let's set things up\nbefore we focus", leaving = leavingIntro) {
                        step = 1
                        showIntro = false
                        leavingIntro = false
                    }
                }
            } else AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
                    }
                },
                label = "onboardStep",
            ) { curr ->
                when (curr) {
                    0 -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        BlockingRadar(size = 280.dp) {
                            RegaMascot(mood = RegaMood.HAPPY, size = 72.dp)
                        }
                        Spacer(Modifier.height(18.dp))
                        ProBadge(
                            unlocked = settings.isProUnlocked,
                            label = if (settings.isProUnlocked) "PRO EDITION · UNLOCKED" else "FREE PLAN PREVIEW",
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Reclaim your\nattention.",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 42.sp, lineHeight = 46.sp),
                            color = p.textPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.riseIn(1),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Deep focus timers, automatic Reels & Shorts loop breaking, YouTube Study Mode, and global accountability — 100% private on your phone.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = p.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp).riseIn(2),
                        )
                        Spacer(Modifier.height(28.dp))
                        GroupedSection(modifier = Modifier.riseIn(3)) {
                            FeatureHighlightRow(Icons.Rounded.PhoneDisabled, p.danger, "Stop Doomscrolling", "Breaks Instagram Reels, Shorts & Spotlight loops")
                            GroupDivider()
                            FeatureHighlightRow(Icons.Rounded.Lock, p.proGold, "Unbreakable Strict Mode", "Anti-cheat timer & Device Admin uninstall guard")
                            GroupDivider()
                            FeatureHighlightRow(Icons.Rounded.Shield, p.primary, "100% Local Privacy", "No tracking, no cloud uploads, zero ads")
                        }
                    }

                    1 -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        MascotQuestion("What are you focusing on?")
                        Text("We'll tailor your timer presets, schedules, and study room recommendations.", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                        Spacer(Modifier.height(8.dp))
                        GoalPreset.entries.forEachIndexed { index, preset ->
                            val selected = selectedGoal == preset
                            val (icon, tint, sub) = goalVisuals(preset, p.primary, p.secondary, p.warning, p.danger)
                            GlassCard(
                                modifier = Modifier.riseIn(index).selectionBounce(selected),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedGoal = preset
                                },
                                contentPadding = 14.dp,
                                borderColor = if (selected) tint.copy(alpha = 0.75f) else null,
                                backgroundColor = if (selected) tint.copy(alpha = 0.12f) else p.surface,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconTile(icon = icon, tint = tint, size = 44.dp, iconSize = 22.dp)
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(preset.label, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                        Text(sub, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) tint else Color.Transparent)
                                            .border(1.5.dp, if (selected) tint else p.surfaceBorder, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = p.background, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    2 -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        MascotQuestion("Design your daily rhythm", mood = if (dailyFocusMin >= 240) RegaMood.HAPPY else RegaMood.FOCUSING)
                        Text("Choose realistic targets you can hit every single day.", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)

                        // Quick ambition presets
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            PresetPill("Balanced", "2h · 3h", dailyFocusMin == 120 && dailyScreenMin == 180, Modifier.weight(1f)) {
                                dailyFocusMin = 120; dailyScreenMin = 180
                            }
                            PresetPill("Focused", "4h · 2h", dailyFocusMin == 240 && dailyScreenMin == 120, Modifier.weight(1f)) {
                                dailyFocusMin = 240; dailyScreenMin = 120
                            }
                            PresetPill("Monk Mode", "6h · 1h", dailyFocusMin == 360 && dailyScreenMin == 60, Modifier.weight(1f)) {
                                dailyFocusMin = 360; dailyScreenMin = 60
                            }
                        }

                        // Daily Focus Goal Card
                        GlassCard(modifier = Modifier.riseIn(1), contentPadding = 18.dp) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("DAILY FOCUS GOAL", style = MaterialTheme.typography.labelSmall, color = p.textMuted, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(2.dp))
                                    Text("Deep, uninterrupted work", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                                }
                                Text(
                                    TimeFormatters.formatDurationShort(dailyFocusMin),
                                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                                    color = p.primary,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            RegainSlider(
                                value = dailyFocusMin.toFloat(),
                                onValueChange = { dailyFocusMin = ((it.toInt() / 15) * 15).coerceIn(30, 720) },
                                valueRange = 30f..720f,
                                accentColor = p.primary,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("30m", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                Text("6h", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                Text("12h", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            }
                        }

                        // Daily Screen Time Cap Card
                        GlassCard(modifier = Modifier.riseIn(2), contentPadding = 18.dp) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("SCREEN TIME CAP", style = MaterialTheme.typography.labelSmall, color = p.textMuted, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(2.dp))
                                    Text("Maximum daily phone budget", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
                                }
                                Text(
                                    TimeFormatters.formatDurationShort(dailyScreenMin),
                                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                                    color = p.warning,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            RegainSlider(
                                value = dailyScreenMin.toFloat(),
                                onValueChange = { dailyScreenMin = ((it.toInt() / 15) * 15).coerceIn(30, 480) },
                                valueRange = 30f..480f,
                                accentColor = p.warning,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("30m", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                Text("4h", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                                Text("8h", style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                            }
                        }

                        // Live Focus vs Screen Balance Card
                        val totalSum = (dailyFocusMin + dailyScreenMin).coerceAtLeast(1)
                        val focusShare = dailyFocusMin.toFloat() / totalSum.toFloat()
                        val estSavedYearlyHours = ((240 - dailyScreenMin).coerceAtLeast(30) * 365) / 60
                        val shownHours by animateIntAsState(estSavedYearlyHours, tween(600), label = "savedHours")
                        GlassCard(modifier = Modifier.riseIn(3), contentPadding = 16.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RegaMascot(mood = if (dailyFocusMin >= 240) RegaMood.HAPPY else RegaMood.FOCUSING, size = 54.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        when {
                                            dailyFocusMin >= 420 -> "Beast mode! Remember to take breaks."
                                            dailyFocusMin >= 240 -> "Ambitious & focused. Rega loves this!"
                                            else -> "Sweet spot for building lasting streaks."
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = p.textPrimary,
                                    )
                                    Text(
                                        "Est. ~${shownHours} hrs reclaimed per year",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = p.primary,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(p.surfaceElevated),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(focusShare.coerceAtLeast(0.08f))
                                        .fillMaxHeight()
                                        .background(p.primary),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight((1f - focusShare).coerceAtLeast(0.08f))
                                        .fillMaxHeight()
                                        .background(p.warning.copy(alpha = 0.85f)),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Focus ${(focusShare * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.primary, fontWeight = FontWeight.Medium)
                                Text("Screen ${((1f - focusShare) * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.warning, fontWeight = FontWeight.Medium)
                            }
                        }
                        val screenDays = dailyScreenMin * 365 / (24 * 60)
                        GlassCard(modifier = Modifier.riseIn(4), contentPadding = 16.dp) {
                            Text("Your year at this cap", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                            Text(
                                "Using all of it adds up to $screenDays full days on your phone.",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textMuted,
                            )
                            Spacer(Modifier.height(12.dp))
                            YearDots(filledDays = screenDays)
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    3 -> {
                        val filteredOnboardingApps = remember(installedApps, appSearch, selectedApps) {
                            val list = if (appSearch.isBlank()) installedApps
                            else installedApps.filter {
                                it.appName.contains(appSearch, ignoreCase = true) ||
                                    it.category.contains(appSearch, ignoreCase = true) ||
                                    it.packageName.contains(appSearch, ignoreCase = true)
                            }
                            list.sortedByDescending { it.packageName in selectedApps }
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            Spacer(Modifier.height(12.dp))
                            MascotQuestion("Guard your top distractions")
                            Text("${selectedApps.size} selected · showing ${filteredOnboardingApps.size} of ${installedApps.size} apps", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = appSearch,
                                onValueChange = { appSearch = it },
                                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = p.textMuted) },
                                placeholder = { Text("Search LinkedIn, YouTube, WhatsApp…") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(filteredOnboardingApps, key = { it.packageName }) { app ->
                                    val isSelected = app.packageName in selectedApps
                                    GlassCard(
                                        modifier = Modifier.selectionBounce(isSelected),
                                        contentPadding = 12.dp,
                                        borderColor = if (isSelected) p.primary.copy(alpha = 0.7f) else null,
                                        backgroundColor = if (isSelected) p.primaryDim.copy(alpha = 0.35f) else p.surface,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedApps = if (isSelected) selectedApps - app.packageName else selectedApps + app.packageName
                                        },
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            AppIconBadge(app.appName, vm.getAppIcon(app.packageName), size = 40.dp)
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(app.appName, style = MaterialTheme.typography.titleMedium, color = p.textPrimary, maxLines = 1)
                                                Text(app.category, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) p.primary else Color.Transparent)
                                                    .border(1.5.dp, if (isSelected) p.primary else p.surfaceBorder, CircleShape),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (isSelected) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = p.onPrimary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    4 -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        val allGuardsOn = perms.coreGrantedCount >= 4
                        MascotQuestion("Activate real protection", mood = if (allGuardsOn) RegaMood.HAPPY else RegaMood.SHIELD)
                        if (allGuardsOn) ConfettiBurst()
                        Text("All guards run locally with ZERO Accessibility Service. INTERNET is only used if you enable the opt-in Local DNS Shield VPN.", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                        GroupedSection(title = "Standard Guards (${perms.coreGrantedCount}/4 Active)", modifier = Modifier.riseIn(1)) {
                            PermissionRow("Usage Access", "Real screen time & zero-Accessibility app blocking", perms.usageStatsGranted) {
                                PermissionHelper.openUsageAccessSettings(context)
                            }
                            GroupDivider()
                            PermissionRow("Display Over Other Apps", "Block shield overlay, floating bubble & dim tint", perms.overlayGranted) {
                                PermissionHelper.openOverlaySettings(context)
                            }
                            GroupDivider()
                            PermissionRow("Notification Shield", "Mute pings during focus sessions", perms.notificationListenerGranted) {
                                PermissionHelper.openNotificationListenerSettings(context)
                            }
                            GroupDivider()
                            PermissionRow("App Notifications", "Live countdown & milestone alerts", perms.postNotificationsGranted) {
                                PermissionHelper.openAppNotificationSettings(context)
                            }
                            GroupDivider()
                            PermissionRow("Uninstall Protection", "Device Admin guard in Strict Mode", perms.deviceAdminGranted) {
                                PermissionHelper.requestDeviceAdmin(context)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            if (step == 0 && !showIntro) {
                RotatingLine(
                    listOf("No account needed", "Everything stays on your phone", "No ads, no tracking"),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            RegainPrimaryButton(
                text = if (step < totalSteps - 1) "Continue" else "Start Reclaiming Time",
                trailingIcon = if (step < totalSteps - 1) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.AutoAwesome,
                onClick = {
                    if (step == 0) {
                        if (showIntro) leavingIntro = true else showIntro = true
                    } else if (step == 2) showStory = true
                    else if (step < totalSteps - 1) step++
                    else vm.completeOnboarding(selectedGoal, dailyFocusMin, dailyScreenMin, selectedApps)
                },
                modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun FeatureHighlightRow(icon: ImageVector, tint: Color, title: String, subtitle: String) {
    val p = RegainColors.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon = icon, tint = tint)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = p.textMuted)
        }
    }
}

@Composable
private fun PresetPill(
    title: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val p = RegainColors.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) p.primary.copy(alpha = 0.16f) else p.surface)
            .border(1.dp, if (selected) p.primary.copy(alpha = 0.65f) else p.surfaceBorder.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = if (selected) p.primary else p.textPrimary, fontWeight = FontWeight.Medium)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = p.textMuted)
    }
}

private fun goalVisuals(
    preset: GoalPreset,
    primary: Color,
    secondary: Color,
    warning: Color,
    danger: Color,
): Triple<ImageVector, Color, String> = when (preset) {
    GoalPreset.COMPETITIVE_EXAMS -> Triple(Icons.Rounded.TrackChanges, primary, "JEE, NEET, UPSC, SAT & timed sprints")
    GoalPreset.UNIVERSITY -> Triple(Icons.Rounded.School, secondary, "Lectures, assignments & YouTube Study Mode")
    GoalPreset.DEEP_WORK -> Triple(Icons.Rounded.LaptopMac, primary, "Coding, writing & uninterrupted blocks")
    GoalPreset.QUIT_SCROLLING -> Triple(Icons.Rounded.PhoneDisabled, danger, "Reels/Shorts loop breaker & app caps")
    GoalPreset.BETTER_SLEEP -> Triple(Icons.Rounded.NightlightRound, warning, "Bedtime wind-down & notification silence")
}
