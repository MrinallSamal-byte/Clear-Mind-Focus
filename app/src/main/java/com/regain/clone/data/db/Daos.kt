package com.regain.clone.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY createdAt ASC")
    suspend fun getAll(): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(subject: SubjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(subjects: List<SubjectEntity>)

    @Delete
    suspend fun delete(subject: SubjectEntity)

    @Query("DELETE FROM subjects")
    suspend fun clear()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAtMillis DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startedAtMillis DESC")
    suspend fun getAll(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE startedAtMillis >= :sinceMillis ORDER BY startedAtMillis DESC")
    fun observeSince(sinceMillis: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FocusSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<FocusSessionEntity>)

    @Update
    suspend fun update(session: FocusSessionEntity)

    @Delete
    suspend fun delete(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions")
    suspend fun clear()
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY appName ASC")
    fun observeAll(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules")
    suspend fun getAll(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :pkg LIMIT 1")
    suspend fun getByPackage(pkg: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: AppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<AppRuleEntity>)

    @Query("DELETE FROM app_rules WHERE packageName = :pkg")
    suspend fun deleteByPackage(pkg: String)

    @Query("DELETE FROM app_rules")
    suspend fun clear()
}

@Dao
interface AppGroupDao {
    @Query("SELECT * FROM app_groups ORDER BY name ASC")
    fun observeAll(): Flow<List<AppGroupEntity>>

    @Query("SELECT * FROM app_groups")
    suspend fun getAll(): List<AppGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(group: AppGroupEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(groups: List<AppGroupEntity>)

    @Delete
    suspend fun delete(group: AppGroupEntity)

    @Query("DELETE FROM app_groups")
    suspend fun clear()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY startMinuteOfDay ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules")
    suspend fun getAll(): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: ScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(schedules: List<ScheduleEntity>)

    @Delete
    suspend fun delete(schedule: ScheduleEntity)

    @Query("DELETE FROM schedules")
    suspend fun clear()
}

@Dao
interface BlockedSiteDao {
    @Query("SELECT * FROM blocked_sites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<BlockedSiteEntity>>

    @Query("SELECT * FROM blocked_sites")
    suspend fun getAll(): List<BlockedSiteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(site: BlockedSiteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sites: List<BlockedSiteEntity>)

    @Delete
    suspend fun delete(site: BlockedSiteEntity)

    @Query("DELETE FROM blocked_sites")
    suspend fun clear()
}

@Dao
interface YoutubeRuleDao {
    @Query("SELECT * FROM youtube_rules ORDER BY ruleType ASC, value ASC")
    fun observeAll(): Flow<List<YoutubeRuleEntity>>

    @Query("SELECT * FROM youtube_rules")
    suspend fun getAll(): List<YoutubeRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: YoutubeRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<YoutubeRuleEntity>)

    @Delete
    suspend fun delete(rule: YoutubeRuleEntity)

    @Query("DELETE FROM youtube_rules WHERE ruleType = :type")
    suspend fun clearByType(type: String)

    @Query("DELETE FROM youtube_rules")
    suspend fun clear()
}

@Dao
interface FocusTaskDao {
    @Query("SELECT * FROM focus_tasks ORDER BY isDone ASC, priority DESC, createdAt DESC")
    fun observeAll(): Flow<List<FocusTaskEntity>>

    @Query("SELECT * FROM focus_tasks")
    suspend fun getAll(): List<FocusTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: FocusTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<FocusTaskEntity>)

    @Delete
    suspend fun delete(task: FocusTaskEntity)

    @Query("DELETE FROM focus_tasks")
    suspend fun clear()
}

@Dao
interface BlockedNotificationDao {
    @Query("SELECT * FROM blocked_notifications ORDER BY timestampMillis DESC LIMIT 200")
    fun observeRecent(): Flow<List<BlockedNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notif: BlockedNotificationEntity)

    @Query("UPDATE blocked_notifications SET isReviewed = 1")
    suspend fun markAllReviewed()

    @Query("DELETE FROM blocked_notifications")
    suspend fun clear()
}

@Dao
interface BlockEventDao {
    @Query("SELECT * FROM block_events ORDER BY timestampMillis DESC LIMIT 500")
    fun observeRecent(): Flow<List<BlockEventEntity>>

    @Query("SELECT * FROM block_events WHERE timestampMillis >= :sinceMillis ORDER BY timestampMillis DESC")
    fun observeSince(sinceMillis: Long): Flow<List<BlockEventEntity>>

    @Query("SELECT COUNT(*) FROM block_events WHERE timestampMillis >= :sinceMillis")
    suspend fun countSince(sinceMillis: Long): Int

    @Query("SELECT COUNT(*) FROM block_events WHERE reason = 'REELS_SHORTS' AND timestampMillis >= :sinceMillis")
    suspend fun countReelsSince(sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: BlockEventEntity): Long

    @Query("SELECT * FROM block_events WHERE packageName = :pkg ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun getLatestForPackage(pkg: String): BlockEventEntity?

    @Query("UPDATE block_events SET intentTag = :intentTag, bypassed = :bypassed WHERE id = :id")
    suspend fun updateIntent(id: Long, intentTag: String, bypassed: Boolean)

    @Query("DELETE FROM block_events")
    suspend fun clear()
}

@Dao
interface SocialDao {
    @Query("SELECT * FROM friends ORDER BY weekFocusMinutes DESC")
    fun observeFriends(): Flow<List<FriendEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFriend(friend: FriendEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFriends(friends: List<FriendEntity>)

    @Delete
    suspend fun deleteFriend(friend: FriendEntity)

    @Query("SELECT * FROM focus_rooms ORDER BY isJoined DESC, activeNowCount DESC")
    fun observeRooms(): Flow<List<FocusRoomEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoom(room: FocusRoomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRooms(rooms: List<FocusRoomEntity>)

    @Query("SELECT * FROM room_messages WHERE roomId = :roomId ORDER BY timestampMillis ASC")
    fun observeMessages(roomId: String): Flow<List<RoomMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: RoomMessageEntity)

    @Query("SELECT * FROM challenges ORDER BY isJoined DESC, daysRemaining ASC")
    fun observeChallenges(): Flow<List<ChallengeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChallenge(challenge: ChallengeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChallenges(challenges: List<ChallengeEntity>)
}
