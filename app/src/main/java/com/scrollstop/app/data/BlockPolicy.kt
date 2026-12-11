package com.scrollstop.app.data

import com.scrollstop.app.detection.AppId

enum class Decision {
    /** Do nothing. */
    ALLOW,

    /** Allowed for now, but the watching time counts towards the daily limit. */
    ALLOW_COUNTING,

    /** Leave the short-video screen. */
    BLOCK,
}

/** Pure decision logic: "a short-video screen of [app] is on screen; what now?" */
object BlockPolicy {

    fun decide(
        prefs: Prefs,
        app: AppId,
        nowMs: Long,
        minuteOfDay: Int,
        usedSecondsToday: Long,
    ): Decision {
        if (!prefs.isProtectionActive(nowMs)) return Decision.ALLOW
        val setting = prefs.setting(app)
        if (setting.mode == BlockMode.OFF) return Decision.ALLOW
        // During a schedule (night / study time) daily limits do not apply.
        if (prefs.isScheduleActive(minuteOfDay)) return Decision.BLOCK
        return when (setting.mode) {
            BlockMode.ALWAYS -> Decision.BLOCK
            BlockMode.DAILY_LIMIT ->
                if (usedSecondsToday < remainingBase(setting)) Decision.ALLOW_COUNTING else Decision.BLOCK
            BlockMode.INTERVAL -> if (IntervalCycle.of(setting, minuteOfDay).open) Decision.ALLOW else Decision.BLOCK
            BlockMode.OFF -> Decision.ALLOW
        }
    }

    private fun remainingBase(setting: AppSetting): Long = setting.limitMinutes * 60L

    fun remainingSeconds(setting: AppSetting, usedSecondsToday: Long): Long =
        (setting.limitMinutes * 60L - usedSecondsToday).coerceAtLeast(0)
}

/**
 * Where we are in an "X minutes on, Y minutes off" cycle. The cycle starts at midnight,
 * so 15/15 means Shorts work at :00-:15 and :30-:45 and are blocked at :15-:30 and :45-:00.
 */
data class IntervalCycle(val open: Boolean, val minutesLeft: Int) {
    companion object {
        fun of(setting: AppSetting, minuteOfDay: Int): IntervalCycle {
            val on = setting.onMinutes.coerceAtLeast(1)
            val off = setting.offMinutes.coerceAtLeast(1)
            val pos = Math.floorMod(minuteOfDay, on + off)
            return if (pos < on) IntervalCycle(true, on - pos) else IntervalCycle(false, on + off - pos)
        }
    }
}

/**
 * Turns a stream of "short video is still on screen" moments into watched time.
 * Gaps longer than [maxGapMs] (user left, phone locked) are not counted.
 */
class UsageAccumulator(private val maxGapMs: Long = 15_000L) {
    private val lastSeen = HashMap<AppId, Long>()

    /** Returns the milliseconds to add for [app] at [nowMs]. */
    fun onSeen(app: AppId, nowMs: Long): Long {
        val prev = lastSeen.put(app, nowMs) ?: return 0L
        val gap = nowMs - prev
        return if (gap in 0..maxGapMs) gap else 0L
    }

    fun stop(app: AppId) {
        lastSeen.remove(app)
    }

    fun stopAll() = lastSeen.clear()
}
