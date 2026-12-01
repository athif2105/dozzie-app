package com.athif.dozzie

import java.util.Calendar

/**
 * Sleep-window helpers. Times are minutes since midnight (0..1439) so the
 * window can start and end anywhere, including wrapping past midnight
 * (e.g. 10:30 PM → 7:00 AM).
 */
internal object Bedtime {

    const val DEFAULT_START_MIN = 0     // 12:00 AM
    const val DEFAULT_END_MIN   = 360   // 6:00 AM

    /** Shortest window allowed — below this the pet can't recover enough energy. */
    const val MIN_SLEEP_MIN = 6 * 60

    fun nowMinuteOfDay(cal: Calendar = Calendar.getInstance()): Int =
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

    /** Minutes the window covers, counting a wrap past midnight. */
    fun windowLengthMin(startMin: Int, endMin: Int): Int =
        if (endMin >= startMin) endMin - startMin else endMin + 24 * 60 - startMin

    /** False when the window is empty (start == end). */
    fun isWithin(nowMin: Int, startMin: Int, endMin: Int): Boolean = when {
        startMin == endMin -> false
        startMin < endMin  -> nowMin in startMin until endMin
        else               -> nowMin >= startMin || nowMin < endMin
    }

    fun isNow(startMin: Int, endMin: Int): Boolean = isWithin(nowMinuteOfDay(), startMin, endMin)

    /**
     * Epoch millis of the next end-of-window strictly after [now]. Works for
     * same-day windows (00:00 → 06:00) and overnight ones (22:00 → 07:00).
     */
    fun nextEndMs(startMin: Int, endMin: Int, now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, (endMin / 60) % 24)
            set(Calendar.MINUTE, endMin % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    /**
     * Epoch millis of the most recent start of the window at or before [now].
     * For same-day windows (00:00 → 06:00) that's today at [startMin]; for
     * overnight windows (22:00 → 07:00) an early-morning "now" (before the end
     * time) anchors to *yesterday's* start, so a session created mid-window
     * credits the sleep already elapsed.
     */
    fun currentWindowStartMs(startMin: Int, endMin: Int, now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            val nowMin = get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE)
            // Overnight window and "now" is in the early-morning part (before the
            // end time): the window began yesterday at startMin.
            if (startMin > endMin && nowMin < endMin) add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, (startMin / 60) % 24)
            set(Calendar.MINUTE, startMin % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /** "12:00 AM", "6:30 PM" — matches the 12-hour dial in the picker. */
    fun format(minuteOfDay: Int): String {
        val m    = ((minuteOfDay % 1440) + 1440) % 1440
        val h24  = m / 60
        val h12  = if (h24 % 12 == 0) 12 else h24 % 12
        val amPm = if (h24 < 12) "AM" else "PM"
        return "$h12:${(m % 60).toString().padStart(2, '0')} $amPm"
    }

    /** "6 h", "7 h 30 m" — used when reporting a window that's too short. */
    fun formatLength(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "$h h $m m"
            h > 0          -> "$h h"
            else           -> "$m m"
        }
    }
}
