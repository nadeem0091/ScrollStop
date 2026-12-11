package com.scrollstop.app.util

import java.time.LocalDate
import java.time.LocalTime

object DateUtil {
    fun today(): LocalDate = LocalDate.now()
    fun todayEpochDay(): Long = today().toEpochDay()
    fun minuteOfDay(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

    /** Days in the current streak (0 when no streak or it starts in the future). */
    fun streakDays(streakStartDay: Long, todayEpochDay: Long = todayEpochDay()): Int =
        if (streakStartDay <= 0L || streakStartDay > todayEpochDay) 0
        else (todayEpochDay - streakStartDay + 1).toInt()

    fun formatMinuteOfDay(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)
}
