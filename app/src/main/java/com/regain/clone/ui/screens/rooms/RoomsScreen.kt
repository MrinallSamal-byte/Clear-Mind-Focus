package com.regain.clone.ui.screens.rooms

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.Send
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.regain.clone.data.db.FocusRoomEntity
import com.regain.clone.data.db.FriendEntity
import com.regain.clone.data.engine.StatsCalculator
import com.regain.clone.data.model.LeagueTier
import com.regain.clone.ui.components.GlassCard
import com.regain.clone.ui.components.ProBadge
import com.regain.clone.ui.components.RegainPrimaryButton
import com.regain.clone.ui.components.RegainSegmentedControl
import com.regain.clone.ui.components.RegainSlider
import com.regain.clone.ui.components.SectionHeader
import com.regain.clone.ui.components.StatusPill
import com.regain.clone.ui.screens.blocks.ToggleLine
import com.regain.clone.ui.theme.RegainColors
import com.regain.clone.ui.viewmodel.RegainViewModel
import com.regain.clone.util.TimeFormatters
import kotlinx.coroutines.delay

private enum class RoomsTab(val label: String) {
    ROOMS("Rooms"),
    LEADERBOARD("Leagues"),
    FRIENDS("Friends"),
    CHALLENGES("Challenges"),
}

private data class LeaderboardRow(
    val name: String,
    val emoji: String,
    val minutes: Int,
    val streak: Int,
    val league: LeagueTier,
    val isMe: Boolean,
)

@Composable
fun RoomsScreen(
    vm: RegainViewModel,
    contentPadding: PaddingValues,
) {
    val p = RegainColors.palette
    val settings by vm.settings.collectAsState()
    val rooms by vm.rooms.collectAsState()
    val friends by vm.friends.collectAsState()
    val challenges by vm.challenges.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val blockEvents by vm.blockEvents.collectAsState()
    val metrics by vm.metrics.collectAsState()

    var subTab by remember { mutableStateOf(RoomsTab.ROOMS) }
    var activeRoom by remember { mutableStateOf<FocusRoomEntity?>(null) }
    var showCreateRoom by remember { mutableStateOf(false) }
    var showJoinByCode by remember { mutableStateOf(false) }
    var showAddFriend by remember { mutableStateOf(false) }
    var lbPeriod by remember { mutableStateOf("Week") }

    val totalActiveGlobally = remember(rooms) { rooms.sumOf { it.activeNowCount } }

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
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Focus Rooms", style = MaterialTheme.typography.headlineLarge, color = p.textPrimary)
                    Text("Multiplayer study rooms · offline-first local mode", style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                }
                StatusPill("$totalActiveGlobally live", p.primary)
            }
        }

        // Animated Sub-tab Segmented Control
        item {
            RegainSegmentedControl(
                options = RoomsTab.entries,
                selected = subTab,
                labelOf = { it.label },
                onSelect = { subTab = it },
            )
        }

        when (subTab) {
            RoomsTab.ROOMS -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showCreateRoom = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Create Room", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showJoinByCode = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Key, null, modifier = Modifier.size(16.dp), tint = p.secondary)
                            Spacer(Modifier.width(4.dp))
                            Text("Join Code", color = p.secondary)
                        }
                    }
                }

                items(rooms, key = { it.id }) { room ->
                    GlassCard(
                        borderColor = if (room.isJoined) p.primary.copy(alpha = 0.55f) else p.surfaceBorder,
                        onClick = { activeRoom = room },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(room.emoji, fontSize = 30.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(room.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                    if (room.isStrict) StatusPill("STRICT", p.proGold)
                                }
                                Text(
                                    "${room.modeLabel} · ${room.category} · Code ${room.inviteCode}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = p.textMuted,
                                )
                                Text(
                                    "🟢 ${room.activeNowCount} focusing · ${room.memberCount} members",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.primary,
                                )
                            }
                            TextButton(onClick = { vm.toggleJoinRoom(room) }) {
                                Text(if (room.isJoined) "Joined" else "Join", color = if (room.isJoined) p.primary else p.textSecondary)
                            }
                        }
                    }
                }
            }

            RoomsTab.LEADERBOARD -> {
                item {
                    GlassCard(borderColor = Color(metrics.leagueTier.colorHex).copy(alpha = 0.6f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text("${metrics.leagueTier.label} League", style = MaterialTheme.typography.headlineMedium, color = Color(metrics.leagueTier.colorHex))
                                Text("Your weekly focus: ${TimeFormatters.formatDurationShort(metrics.weekFocusMinutes)} · ${metrics.totalXp} XP", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                            }
                            Text("🏆", fontSize = 34.sp)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Today", "Week", "All Time").forEach { period ->
                            val selected = lbPeriod == period
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) p.primary else p.surfaceElevated)
                                    .clickable { lbPeriod = period }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(period, color = if (selected) p.onPrimary else p.textSecondary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                val rows = buildList {
                    friends.forEach { f ->
                        val mins = when (lbPeriod) {
                            "Today" -> f.todayFocusMinutes
                            "Week" -> f.weekFocusMinutes
                            else -> f.totalFocusMinutes
                        }
                        add(LeaderboardRow(f.name, f.avatarEmoji, mins, f.streakDays, runCatching { LeagueTier.valueOf(f.league) }.getOrDefault(LeagueTier.GOLD), false))
                    }
                    val myMins = when (lbPeriod) {
                        "Today" -> metrics.todayFocusMinutes
                        "Week" -> metrics.weekFocusMinutes
                        else -> metrics.totalFocusMinutes
                    }
                    add(LeaderboardRow("${settings.userName} (You)", settings.userAvatarEmoji, myMins, metrics.currentStreak, metrics.leagueTier, true))
                }.sortedByDescending { it.minutes }

                items(rows.withIndex().toList()) { (idx, row) ->
                    val rank = idx + 1
                    GlassCard(
                        contentPadding = 12.dp,
                        borderColor = if (row.isMe) p.primary else p.surfaceBorder,
                        backgroundColor = if (row.isMe) p.primaryDim.copy(alpha = 0.45f) else p.surface,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                when (rank) { 1 -> "🥇"; 2 -> "🥈"; 3 -> "🥉"; else -> "#$rank" },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (rank <= 3) p.proGold else p.textMuted,
                                modifier = Modifier.width(34.dp),
                            )
                            Text(row.emoji, fontSize = 22.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(row.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Text("🔥 ${row.streak}d streak · ${row.league.label}", style = MaterialTheme.typography.labelSmall, color = Color(row.league.colorHex))
                            }
                            Text(
                                TimeFormatters.formatDurationShort(row.minutes),
                                style = MaterialTheme.typography.titleMedium,
                                color = p.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            RoomsTab.FRIENDS -> {
                item {
                    SectionHeader(
                        title = "Study Partners (${friends.size})",
                        subtitle = "Your friend code: ${settings.userFriendCode}",
                        trailing = {
                            TextButton(onClick = { showAddFriend = true }) {
                                Icon(Icons.Rounded.Add, null, tint = p.primary, modifier = Modifier.size(16.dp))
                                Text("Add", color = p.primary)
                            }
                        },
                    )
                }
                items(friends, key = { it.id }) { f ->
                    GlassCard(contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(f.avatarEmoji, fontSize = 28.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.name, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Text(
                                    when (f.status) {
                                        "Focusing" -> "🟢 Focusing · ${f.activeSubject} (${f.activeRemainingMinutes}m left)"
                                        "On Break" -> "🟡 On Break · ${f.activeSubject}"
                                        else -> "⚪ Offline · ${f.code}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (f.status == "Focusing") p.primary else p.textMuted,
                                )
                                Text("🔥 ${f.streakDays}d streak · ${TimeFormatters.formatDurationShort(f.todayFocusMinutes)} today", style = MaterialTheme.typography.labelSmall, color = p.textSecondary)
                            }
                            IconButton(onClick = { vm.nudgeFriend(f) }) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = "Nudge", tint = p.proGold)
                            }
                            IconButton(onClick = { vm.removeFriend(f) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = p.textMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            RoomsTab.CHALLENGES -> {
                val weekStart = TimeFormatters.startOfDaysAgoMillis(6)
                items(challenges, key = { it.id }) { ch ->
                    val progressVal = StatsCalculator.calculateChallengeProgress(ch, sessions, blockEvents, metrics.currentStreak, weekStart)
                    val pct = (progressVal.toFloat() / ch.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val isClaimed = ch.id in settings.claimedChallengeIds
                    GlassCard(borderColor = if (ch.isJoined) p.primary.copy(alpha = 0.5f) else p.surfaceBorder) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ch.emoji, fontSize = 30.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ch.title, style = MaterialTheme.typography.titleMedium, color = p.textPrimary)
                                Text(ch.description, style = MaterialTheme.typography.bodyMedium, color = p.textMuted)
                                Text("+${ch.rewardXp} XP · ${ch.daysRemaining}d left", style = MaterialTheme.typography.labelSmall, color = p.proGold)
                            }
                            when {
                                isClaimed -> StatusPill("Claimed", p.proGold)
                                pct >= 1f && ch.isJoined -> TextButton(onClick = { vm.claimChallengeReward(ch) }) {
                                    Text("Claim XP", color = p.proGold, fontWeight = FontWeight.Bold)
                                }
                                else -> TextButton(onClick = { vm.toggleChallenge(ch) }) {
                                    Text(if (ch.isJoined) "Joined" else "Join", color = if (ch.isJoined) p.primary else p.secondary)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                            color = if (pct >= 1f) p.proGold else p.primary,
                            trackColor = p.surfaceBorder,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("$progressVal / ${ch.targetValue}", style = MaterialTheme.typography.labelSmall, color = p.textSecondary)
                    }
                }
            }
        }
    }

    activeRoom?.let { room ->
        LiveRoomDetailDialog(
            room = room,
            friends = friends,
            vm = vm,
            onStartSession = {
                activeRoom = null
                vm.startFocusInRoom(room)
            },
            onDismiss = { activeRoom = null },
        )
    }

    if (showCreateRoom) {
        CreateRoomDialog(
            isPro = settings.isProUnlocked,
            onCreate = { name, cat, mode, min, strict, priv ->
                vm.createRoom(name, cat, "🎯", mode, min, strict, priv)
                showCreateRoom = false
            },
            onDismiss = { showCreateRoom = false },
        )
    }

    if (showJoinByCode) {
        var code by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showJoinByCode = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Join Room by Invite Code", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("e.g. RG-JEE1 or RG-CODE") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showJoinByCode = false }) { Text("Cancel", color = p.textMuted) }
                        Button(onClick = { vm.joinRoomByCode(code); showJoinByCode = false }) { Text("Join") }
                    }
                }
            }
        }
    }

    if (showAddFriend) {
        var fname by remember { mutableStateOf("") }
        var fcode by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showAddFriend = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Add Study Partner", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    OutlinedTextField(value = fname, onValueChange = { fname = it }, label = { Text("Friend's name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = fcode, onValueChange = { fcode = it }, label = { Text("Regain friend code (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddFriend = false }) { Text("Cancel", color = p.textMuted) }
                        Button(onClick = { vm.addFriend(fname, fcode); showAddFriend = false }) { Text("Add") }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRoomDetailDialog(
    room: FocusRoomEntity,
    friends: List<FriendEntity>,
    vm: RegainViewModel,
    onStartSession: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    val messages by vm.observeRoomMessages(room.id).collectAsState(initial = emptyList())
    var msgText by remember { mutableStateOf("") }
    var elapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(room.id) {
        while (true) {
            delay(1000L)
            elapsedSec++
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth().padding(14.dp).heightIn(max = 640.dp), shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(room.emoji, fontSize = 26.sp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(room.name, style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                            Text("🟢 ${room.activeNowCount} focusing · Code ${room.inviteCode}", style = MaterialTheme.typography.labelMedium, color = p.primary)
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = p.textSecondary) }
                }

                // Live ticking participant strip
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    friends.filter { it.status == "Focusing" }.take(4).forEach { f ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.surfaceElevated)
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(f.avatarEmoji, fontSize = 20.sp)
                            Text(f.name.substringBefore(" "), style = MaterialTheme.typography.labelSmall, color = p.textPrimary, maxLines = 1)
                            val remSecs = ((f.activeRemainingMinutes * 60) - elapsedSec).coerceAtLeast(0)
                            Text(TimeFormatters.formatClock(remSecs), style = MaterialTheme.typography.labelSmall, color = p.primary)
                        }
                    }
                }

                // Start focusing in this room CTA
                Button(
                    onClick = onStartSession,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Start ${room.targetMinutes}m Focus in Room", fontWeight = FontWeight.Bold)
                }

                // Quick reaction chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("🔥 Locked in!", "💪 Keep going!", "📚 Focusing!", "🎯 Zero Reels!").forEach { rx ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(p.surfaceElevated)
                                .clickable(enabled = room.isJoined) { vm.sendRoomMessage(room.id, rx) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(rx, style = MaterialTheme.typography.labelSmall, color = if (room.isJoined) p.textSecondary else p.textMuted)
                        }
                    }
                }

                // Room feed
                LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(min = 120.dp, max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(messages, key = { it.id }) { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (m.isMine) p.primaryDim.copy(alpha = 0.55f) else p.surfaceElevated)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(m.senderEmoji, fontSize = 18.sp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(m.senderName, style = MaterialTheme.typography.labelMedium, color = p.primary)
                                Text(m.text, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            }
                            Text(TimeFormatters.formatRelativeAgo(m.timestampMillis), style = MaterialTheme.typography.labelSmall, color = p.textMuted)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = msgText, onValueChange = { msgText = it }, placeholder = { Text("Encourage your room…") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(
                        enabled = room.isJoined,
                        onClick = {
                            if (msgText.isNotBlank()) {
                                vm.sendRoomMessage(room.id, msgText)
                                msgText = ""
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, tint = if (room.isJoined) p.primary else p.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateRoomDialog(
    isPro: Boolean,
    onCreate: (String, String, String, Int, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = RegainColors.palette
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Study") }
    var mins by remember { mutableIntStateOf(50) }
    var strict by remember { mutableStateOf(true) }
    var isPrivate by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = p.surface) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Create Focus Room", style = MaterialTheme.typography.titleLarge, color = p.textPrimary)
                    ProBadge(unlocked = isPro)
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Room name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category (e.g. Exams, Coding)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Target Duration", color = p.textSecondary)
                    Text("${mins}m", color = p.primary, fontWeight = FontWeight.Bold)
                }
                RegainSlider(value = mins.toFloat(), onValueChange = { mins = (it.toInt() / 5) * 5 }, valueRange = 15f..120f)
                ToggleLine("Strict Mode Room", strict) { strict = it }
                ToggleLine("Private (Invite Code Only)", isPrivate) { isPrivate = it }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                    Button(
                        onClick = { if (name.isNotBlank()) onCreate(name, category, "Pomodoro ${mins}/10", mins, strict, isPrivate) },
                        colors = ButtonDefaults.buttonColors(containerColor = p.primary, contentColor = p.onPrimary),
                    ) { Text("Create") }
                }
            }
        }
    }
}
