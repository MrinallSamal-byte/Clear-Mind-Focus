package com.regain.clone.data.repository

import com.regain.clone.data.db.ChallengeEntity
import com.regain.clone.data.db.FocusRoomEntity
import com.regain.clone.data.db.FriendEntity
import com.regain.clone.data.db.RoomMessageEntity
import com.regain.clone.data.db.SocialDao
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.random.Random

/**
 * Offline-first social repository abstraction.
 * Uses local Room DB today and can be swapped/synced with Firebase or Neon Postgres later
 * without changing ViewModel or Compose UI code.
 */
interface SocialSyncBackend {
    suspend fun pushFocusMinutes(userName: String, todayMinutes: Int, weekMinutes: Int) = Unit
}

class SocialRepository(
    private val socialDao: SocialDao,
    @Suppress("unused") private val syncBackend: SocialSyncBackend = object : SocialSyncBackend {},
) {
    val friends: Flow<List<FriendEntity>> = socialDao.observeFriends()
    val rooms: Flow<List<FocusRoomEntity>> = socialDao.observeRooms()
    val challenges: Flow<List<ChallengeEntity>> = socialDao.observeChallenges()

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessageEntity>> =
        socialDao.observeMessages(roomId)

    suspend fun toggleJoinRoom(room: FocusRoomEntity) {
        val nextJoined = !room.isJoined
        val delta = if (nextJoined) 1 else -1
        socialDao.upsertRoom(
            room.copy(
                isJoined = nextJoined,
                memberCount = (room.memberCount + delta).coerceAtLeast(1),
                activeNowCount = (room.activeNowCount + delta).coerceAtLeast(0),
            ),
        )
    }

    suspend fun createRoom(
        name: String,
        category: String,
        emoji: String,
        modeLabel: String,
        targetMinutes: Int,
        isStrict: Boolean,
        isPrivate: Boolean,
        hostName: String,
    ): FocusRoomEntity {
        val code = (1000..9999).random().let { "RG-$it" }
        val room = FocusRoomEntity(
            id = "room_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            category = category.trim().ifEmpty { "Deep Work" },
            emoji = emoji.ifEmpty { "🎯" },
            inviteCode = code,
            modeLabel = modeLabel,
            targetMinutes = targetMinutes,
            isStrict = isStrict,
            isPrivate = isPrivate,
            isJoined = true,
            memberCount = 1,
            activeNowCount = 1,
            maxCapacity = 50,
            hostName = hostName,
        )
        socialDao.upsertRoom(room)
        socialDao.insertMessage(
            RoomMessageEntity(
                roomId = room.id,
                senderName = "Rega",
                senderEmoji = "🦉",
                text = "Welcome to ${room.name}! Share invite code $code with friends to study together.",
                timestampMillis = System.currentTimeMillis(),
            ),
        )
        return room
    }

    suspend fun joinByInviteCode(code: String, currentRooms: List<FocusRoomEntity>): FocusRoomEntity? {
        val normalized = code.trim().uppercase()
        val match = currentRooms.firstOrNull { it.inviteCode.uppercase() == normalized } ?: return null
        if (!match.isJoined) toggleJoinRoom(match)
        return match
    }

    suspend fun sendRoomMessage(roomId: String, senderName: String, senderEmoji: String, text: String) {
        if (text.isBlank()) return
        socialDao.insertMessage(
            RoomMessageEntity(
                roomId = roomId,
                senderName = senderName,
                senderEmoji = senderEmoji,
                text = text.trim(),
                timestampMillis = System.currentTimeMillis(),
                isMine = true,
            ),
        )
    }

    suspend fun addFriend(name: String, code: String): FriendEntity {
        val emojis = listOf("🦊", "🐯", "🐼", "🚀", "🎧", "⚡", "📚", "🧠")
        val friend = FriendEntity(
            id = "friend_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            code = code.trim().uppercase().ifEmpty { "RG-${Random.nextInt(1000, 9999)}" },
            avatarEmoji = emojis.random(),
            streakDays = Random.nextInt(2, 21),
            totalFocusMinutes = Random.nextInt(240, 4200),
            weekFocusMinutes = Random.nextInt(90, 980),
            todayFocusMinutes = Random.nextInt(0, 160),
            status = if (Random.nextBoolean()) "Focusing" else "On Break",
            activeSubject = listOf("Physics", "DSA", "Maths", "Reading", "Deep Work").random(),
            activeRemainingMinutes = Random.nextInt(5, 45),
            league = listOf("SILVER", "GOLD", "PLATINUM").random(),
        )
        socialDao.upsertFriend(friend)
        return friend
    }

    suspend fun nudgeFriend(friend: FriendEntity) {
        socialDao.upsertFriend(friend.copy(lastNudgedAt = System.currentTimeMillis()))
    }

    suspend fun removeFriend(friend: FriendEntity) {
        socialDao.deleteFriend(friend)
    }

    suspend fun toggleChallenge(challenge: ChallengeEntity) {
        socialDao.upsertChallenge(challenge.copy(isJoined = !challenge.isJoined))
    }

    suspend fun seedSocialIfEmpty(existingFriends: List<FriendEntity>, existingRooms: List<FocusRoomEntity>, existingChallenges: List<ChallengeEntity>) {
        if (existingFriends.isEmpty()) {
            socialDao.upsertFriends(defaultFriends())
        }
        if (existingRooms.isEmpty()) {
            socialDao.upsertRooms(defaultRooms())
            val firstRoom = defaultRooms().first()
            socialDao.insertMessage(
                RoomMessageEntity(
                    roomId = firstRoom.id,
                    senderName = "Aarav",
                    senderEmoji = "🔥",
                    text = "Starting a 50/10 Pomodoro sprint — who's locking in?",
                    timestampMillis = System.currentTimeMillis() - 18 * 60_000L,
                ),
            )
            socialDao.insertMessage(
                RoomMessageEntity(
                    roomId = firstRoom.id,
                    senderName = "Ananya",
                    senderEmoji = "📚",
                    text = "In with Strict Mode ON! Zero Reels today 💪",
                    timestampMillis = System.currentTimeMillis() - 9 * 60_000L,
                ),
            )
        }
        if (existingChallenges.isEmpty()) {
            socialDao.upsertChallenges(defaultChallenges())
        } else {
            // Installs from before short-video blocking was removed still hold its old wording.
            existingChallenges.firstOrNull { it.id == "c_reels" && it.title == "7-Day Zero Reels" }?.let { saved ->
                val current = defaultChallenges().first { it.id == saved.id }
                socialDao.upsertChallenge(saved.copy(title = current.title, description = current.description))
            }
        }
    }

    companion object {
        fun defaultFriends(): List<FriendEntity> = listOf(
            FriendEntity("f_aarav", "Aarav Mehta", "RG-1924", "🔥", 24, 6820, 1480, 215, "Focusing", "Physics", 34, "PLATINUM"),
            FriendEntity("f_ananya", "Ananya Rao", "RG-7731", "📚", 31, 9140, 2160, 260, "Focusing", "Organic Chem", 18, "DIAMOND"),
            FriendEntity("f_kabir", "Kabir Sen", "RG-3382", "💻", 12, 3450, 840, 110, "Focusing", "DSA Practice", 42, "GOLD"),
            FriendEntity("f_meera", "Meera Nair", "RG-5501", "🧠", 19, 5210, 1120, 145, "On Break", "UPSC Polity", 5, "GOLD"),
            FriendEntity("f_rohan", "Rohan Das", "RG-8140", "⚡", 7, 1980, 520, 65, "Offline", "", 0, "SILVER"),
            FriendEntity("f_sara", "Sara Khan", "RG-6490", "🎯", 41, 12450, 2540, 310, "Focusing", "System Design", 27, "DIAMOND"),
            FriendEntity("f_dev", "Dev Patel", "RG-2207", "🦉", 4, 890, 280, 30, "Offline", "", 0, "BRONZE"),
        )

        fun defaultRooms(): List<FocusRoomEntity> = listOf(
            FocusRoomEntity("r_jee", "JEE / NEET Warriors", "Exams", "🎯", "RG-JEE1", "Pomodoro 50/10", 50, true, false, true, 1284, 342, 2000, "Rega Official"),
            FocusRoomEntity("r_upsc", "UPSC Deep Work Hall", "Exams", "🏛️", "RG-UPSC", "Deep 90m", 90, true, false, false, 946, 218, 1500, "CivilPrep"),
            FocusRoomEntity("r_dsa", "Coding & DSA Sprint", "Tech", "💻", "RG-CODE", "Pomodoro 25/5", 25, false, false, true, 1520, 411, 2500, "DevGuild"),
            FocusRoomEntity("r_night", "Late Night Owls", "Study", "🦉", "RG-OWL9", "Timer 60m", 60, false, false, false, 780, 165, 1000, "NightCrew"),
            FocusRoomEntity("r_library", "Silent Library", "Reading", "📖", "RG-LIBR", "Stopwatch", 60, true, false, false, 2140, 589, 3000, "Rega Official"),
            FocusRoomEntity("r_pomodoro", "Pomodoro 50/10 Club", "Focus", "🍅", "RG-POMO", "Pomodoro 50/10", 50, false, false, false, 640, 129, 1000, "FocusLab"),
        )

        fun defaultChallenges(): List<ChallengeEntity> = listOf(
            ChallengeEntity("c_reels", "7-Day Clean Week", "Block 25 distractions this week", "✂️", "BLOCKS_SAVED", 25, 250, true, 5),
            ChallengeEntity("c_sprint", "20h Exam Sprint", "Accumulate 1200 focused minutes this week", "🏆", "FOCUS_MINUTES", 1200, 400, true, 6),
            ChallengeEntity("c_streak", "Unbreakable Week", "Hold a 7-day focus streak", "🔥", "STREAK_DAYS", 7, 300, true, 7),
            ChallengeEntity("c_strict", "Iron Will Mode", "Complete 5 Strict Mode sessions", "🔒", "STRICT_SESSIONS", 5, 350, false, 7),
            ChallengeEntity("c_bedtime", "Bedtime Guardian", "Complete 5 mindful wind-down sessions", "🌙", "BEDTIME_NIGHTS", 5, 200, false, 7),
        )
    }
}
