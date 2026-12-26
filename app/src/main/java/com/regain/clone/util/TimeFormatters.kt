package com.regain.clone.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormatters {
    private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ROOT)
    private val dateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ROOT)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, hh:mm a", Locale.ROOT)

    fun formatClock(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", mins, secs)
        }
    }

    fun formatDurationShort(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val safe = ((minuteOfDay % 1440) + 1440) % 1440
        val hour = safe / 60
        val min = safe % 60
        val suffix = if (hour >= 12) "PM" else "AM"
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.ROOT, "%d:%02d %s", h12, min, suffix)
    }

    fun formatTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFormatter)

    fun formatDate(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateFormatter)

    fun formatDateTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateTimeFormatter)

    fun startOfTodayMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()

    fun startOfDaysAgoMillis(daysAgo: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zone).minusDays(daysAgo).atStartOfDay(zone).toInstant().toEpochMilli()

    fun currentMinuteOfDay(zone: ZoneId = ZoneId.systemDefault()): Int {
        val now = LocalDateTime.now(zone)
        return now.hour * 60 + now.minute
    }

    fun currentIsoDayOfWeek(zone: ZoneId = ZoneId.systemDefault()): Int =
        LocalDate.now(zone).dayOfWeek.value

    fun formatRelativeAgo(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffSec = ((nowMillis - millis) / 1000).coerceAtLeast(0)
        return when {
            diffSec < 60 -> "Just now"
            diffSec < 3600 -> "${diffSec / 60}m ago"
            diffSec < 86400 -> "${diffSec / 3600}h ago"
            else -> "${diffSec / 86400}d ago"
        }
    }
}
