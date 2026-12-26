package com.regain.clone.data.repository

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import com.regain.clone.data.model.InstalledAppInfo
import com.regain.clone.util.TimeFormatters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class TodayUsageSnapshot(
    val totalScreenMinutes: Int = 0,
    val yesterdayScreenMinutes: Int = 0,
    val totalLaunches: Int = 0,
    val appUsageMinutes: Map<String, Int> = emptyMap(),
    val appLaunches: Map<String, Int> = emptyMap(),
    val hourlyScreenMinutes: Map<Int, Int> = emptyMap(),
    val screenMinutesByDay: Map<LocalDate, Int> = emptyMap(),
)

class UsageStatsRepository(private val context: Context) {

    private val iconCache = mutableMapOf<String, Drawable?>()

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getAppIcon(packageName: String): Drawable? {
        synchronized(iconCache) {
            if (iconCache.containsKey(packageName)) {
                val cached = iconCache[packageName]
                return cached?.constantState?.newDrawable()?.mutate() ?: cached
            }
        }
        val icon = runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
        synchronized(iconCache) {
            iconCache[packageName] = icon
        }
        return icon?.constantState?.newDrawable()?.mutate() ?: icon
    }

    fun getInstalledApps(usage: TodayUsageSnapshot): List<InstalledAppInfo> {
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launchIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launchIntent, 0)
            }
        }.getOrDefault(emptyList())

        val apps = resolved
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { info ->
                val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                InstalledAppInfo(
                    packageName = info.packageName,
                    appName = label,
                    category = categorize(info),
                    todayUsageMinutes = usage.appUsageMinutes[info.packageName] ?: 0,
                    todayLaunches = usage.appLaunches[info.packageName] ?: 0,
                )
            }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { it.todayUsageMinutes }
                    .thenBy { distractionPriority(it.packageName, it.category) }
                    .thenBy { it.appName.lowercase() },
            )

        return if (apps.isNotEmpty()) apps else fallbackPopularApps(usage)
    }

    private fun distractionPriority(packageName: String, category: String): Int {
        val pkg = packageName.lowercase()
        return when {
            pkg == "com.google.android.youtube" || pkg == "com.instagram.android" ||
                pkg == "com.linkedin.android" || pkg == "com.zhiliaoapp.musically" ||
                pkg == "com.snapchat.android" || pkg == "com.reddit.frontpage" ||
                pkg == "com.twitter.android" || pkg == "com.facebook.katana" ||
                pkg == "org.telegram.messenger" || pkg == "com.whatsapp" -> 0
            category == "Social" || category == "Video & Media" || category == "Games" -> 1
            category == "Browser" || category == "Shopping" -> 2
            else -> 3
        }
    }

    fun queryTodayUsage(): TodayUsageSnapshot {
        if (!hasUsageAccess()) return TodayUsageSnapshot()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return TodayUsageSnapshot()
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val startToday = TimeFormatters.startOfTodayMillis(zone)
        val startYesterday = TimeFormatters.startOfDaysAgoMillis(1, zone)

        val todayMap = mutableMapOf<String, Long>()
        val launches = mutableMapOf<String, Int>()
        val hourlyMs = mutableMapOf<Int, Long>()

        val events = runCatching { usm.queryEvents(startToday, now) }.getOrNull()
        val activeStart = mutableMapOf<String, Long>()
        var lastResumedPkg = ""
        val event = UsageEvents.Event()
        if (events != null) {
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (pkg == context.packageName) continue
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        activeStart[pkg] = event.timeStamp
                        if (pkg != lastResumedPkg) {
                            launches[pkg] = (launches[pkg] ?: 0) + 1
                            lastResumedPkg = pkg
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val started = activeStart.remove(pkg) ?: continue
                        val delta = (event.timeStamp - started).coerceIn(0L, 6 * 3600_000L)
                        if (delta > 0L) {
                            todayMap[pkg] = (todayMap[pkg] ?: 0L) + delta
                            val hour = Instant.ofEpochMilli(started).atZone(zone).hour
                            hourlyMs[hour] = (hourlyMs[hour] ?: 0L) + delta
                        }
                    }
                }
            }
            // Account for the single currently-open foreground app session
            if (lastResumedPkg.isNotEmpty()) {
                activeStart[lastResumedPkg]?.let { started ->
                    val delta = (now - started).coerceIn(0L, 2 * 3600_000L)
                    if (delta > 0L) {
                        todayMap[lastResumedPkg] = (todayMap[lastResumedPkg] ?: 0L) + delta
                        val hour = Instant.ofEpochMilli(started).atZone(zone).hour
                        hourlyMs[hour] = (hourlyMs[hour] ?: 0L) + delta
                    }
                }
            }
        }

        // Fall back to aggregated stats if UsageEvents returned sparse foreground pairs
        if (todayMap.isEmpty()) {
            val stats = runCatching {
                usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startToday, now)
            }.getOrDefault(emptyList())
            for (s in stats) {
                if (s.packageName == context.packageName || s.totalTimeInForeground <= 0L) continue
                todayMap[s.packageName] = (todayMap[s.packageName] ?: 0L) + s.totalTimeInForeground
            }
        }

        // Multi-day screen time map (last 30 days)
        val screenByDay = mutableMapOf<LocalDate, Int>()
        val monthStart = TimeFormatters.startOfDaysAgoMillis(29, zone)
        val dailyStats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, monthStart, now)
        }.getOrDefault(emptyList())
        for (s in dailyStats) {
            if (s.packageName == context.packageName || s.totalTimeInForeground <= 0L) continue
            val day = Instant.ofEpochMilli(s.firstTimeStamp).atZone(zone).toLocalDate()
            val mins = (s.totalTimeInForeground / 60_000L).toInt()
            screenByDay[day] = (screenByDay[day] ?: 0) + mins
        }

        val todayMinutesMap = todayMap.mapValues { (it.value / 60_000L).toInt() }.filterValues { it > 0 }
        val totalTodayMinutes = todayMinutesMap.values.sum()
        val yesterdayDate = LocalDate.now(zone).minusDays(1)
        val yesterdayMinutes = screenByDay[yesterdayDate] ?: runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startYesterday, startToday)
                .filter { it.packageName != context.packageName }
                .sumOf { (it.totalTimeInForeground / 60_000L).toInt() }
        }.getOrDefault(0)
        screenByDay[LocalDate.now(zone)] = totalTodayMinutes

        return TodayUsageSnapshot(
            totalScreenMinutes = totalTodayMinutes,
            yesterdayScreenMinutes = yesterdayMinutes,
            totalLaunches = launches.values.sum(),
            appUsageMinutes = todayMinutesMap,
            appLaunches = launches,
            hourlyScreenMinutes = hourlyMs.mapValues { (it.value / 60_000L).toInt() },
            screenMinutesByDay = screenByDay,
        )
    }

    private fun categorize(info: ApplicationInfo): String {
        val pkg = info.packageName.lowercase()
        return when {
            pkg.contains("instagram") || pkg.contains("facebook") || pkg.contains("snapchat") ||
                pkg.contains("twitter") || pkg.contains("reddit") || pkg.contains("whatsapp") ||
                pkg.contains("telegram") || pkg.contains("threads") -> "Social"
            pkg.contains("youtube") || pkg.contains("netflix") || pkg.contains("hotstar") ||
                pkg.contains("primevideo") || pkg.contains("spotify") || pkg.contains("twitch") -> "Video & Media"
            pkg.contains("game") || pkg.contains("pubg") || pkg.contains("clash") ||
                pkg.contains("chess") || pkg.contains("roblox") || pkg.contains("minecraft") -> "Games"
            pkg.contains("chrome") || pkg.contains("firefox") || pkg.contains("brave") ||
                pkg.contains("edge") || pkg.contains("browser") -> "Browser"
            pkg.contains("amazon") || pkg.contains("flipkart") || pkg.contains("myntra") -> "Shopping"
            info.category == ApplicationInfo.CATEGORY_SOCIAL -> "Social"
            info.category == ApplicationInfo.CATEGORY_VIDEO -> "Video & Media"
            info.category == ApplicationInfo.CATEGORY_GAME -> "Games"
            info.category == ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
            else -> "Apps"
        }
    }

    private fun fallbackPopularApps(usage: TodayUsageSnapshot): List<InstalledAppInfo> {
        return listOf(
            InstalledAppInfo("com.instagram.android", "Instagram", "Social", usage.appUsageMinutes["com.instagram.android"] ?: 0, 0),
            InstalledAppInfo("com.google.android.youtube", "YouTube", "Video & Media", usage.appUsageMinutes["com.google.android.youtube"] ?: 0, 0),
            InstalledAppInfo("com.zhiliaoapp.musically", "TikTok", "Social", usage.appUsageMinutes["com.zhiliaoapp.musically"] ?: 0, 0),
            InstalledAppInfo("com.snapchat.android", "Snapchat", "Social", usage.appUsageMinutes["com.snapchat.android"] ?: 0, 0),
            InstalledAppInfo("com.facebook.katana", "Facebook", "Social", usage.appUsageMinutes["com.facebook.katana"] ?: 0, 0),
            InstalledAppInfo("com.reddit.frontpage", "Reddit", "Social", usage.appUsageMinutes["com.reddit.frontpage"] ?: 0, 0),
            InstalledAppInfo("com.twitter.android", "X (Twitter)", "Social", usage.appUsageMinutes["com.twitter.android"] ?: 0, 0),
            InstalledAppInfo("com.android.chrome", "Chrome", "Browser", usage.appUsageMinutes["com.android.chrome"] ?: 0, 0),
            InstalledAppInfo("com.netflix.mediaclient", "Netflix", "Video & Media", usage.appUsageMinutes["com.netflix.mediaclient"] ?: 0, 0),
            InstalledAppInfo("com.whatsapp", "WhatsApp", "Social", usage.appUsageMinutes["com.whatsapp"] ?: 0, 0),
        )
    }
}
