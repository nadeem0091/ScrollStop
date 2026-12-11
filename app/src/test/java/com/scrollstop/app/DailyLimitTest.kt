package com.scrollstop.app

import com.scrollstop.app.data.AppSetting
import com.scrollstop.app.data.BlockMode
import com.scrollstop.app.data.BlockPolicy
import com.scrollstop.app.data.Decision
import com.scrollstop.app.data.IntervalCycle
import com.scrollstop.app.data.Prefs
import com.scrollstop.app.data.TimeWindow
import com.scrollstop.app.data.UsageAccumulator
import com.scrollstop.app.detection.AppId
import com.scrollstop.app.util.DateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyLimitTest {

    private val now = 1_700_000_000_000L
    private val noon = 12 * 60

    private fun prefsWith(app: AppId, setting: AppSetting, block: Prefs.() -> Prefs = { this }) =
        Prefs(apps = Prefs.DEFAULT_APPS + (app to setting)).block()

    @Test
    fun always_blocks() {
        val p = Prefs()
        assertEquals(Decision.BLOCK, BlockPolicy.decide(p, AppId.YOUTUBE, now, noon, 0))
    }

    @Test
    fun off_allows() {
        val p = prefsWith(AppId.YOUTUBE, AppSetting(BlockMode.OFF))
        assertEquals(Decision.ALLOW, BlockPolicy.decide(p, AppId.YOUTUBE, now, noon, 0))
    }

    @Test
    fun protectionOff_allowsEverything() {
        val p = Prefs(protectionOn = false)
        assertEquals(Decision.ALLOW, BlockPolicy.decide(p, AppId.YOUTUBE, now, noon, 0))
    }

    @Test
    fun dailyLimit_allowsUntilLimitThenBlocks() {
        val p = prefsWith(AppId.INSTAGRAM, AppSetting(BlockMode.DAILY_LIMIT, 15))
        assertEquals(Decision.ALLOW_COUNTING, BlockPolicy.decide(p, AppId.INSTAGRAM, now, noon, 0))
        assertEquals(Decision.ALLOW_COUNTING, BlockPolicy.decide(p, AppId.INSTAGRAM, now, noon, 15 * 60 - 1))
        assertEquals(Decision.BLOCK, BlockPolicy.decide(p, AppId.INSTAGRAM, now, noon, 15 * 60))
        assertEquals(Decision.BLOCK, BlockPolicy.decide(p, AppId.INSTAGRAM, now, noon, 99_999))
    }

    @Test
    fun remainingSeconds_neverNegative() {
        val s = AppSetting(BlockMode.DAILY_LIMIT, 5)
        assertEquals(300, BlockPolicy.remainingSeconds(s, 0))
        assertEquals(0, BlockPolicy.remainingSeconds(s, 10_000))
    }

    @Test
    fun schedule_overridesDailyLimit_butNotOff() {
        val night = TimeWindow(true, 21 * 60, 7 * 60)
        val limited = prefsWith(AppId.YOUTUBE, AppSetting(BlockMode.DAILY_LIMIT, 60)) { copy(nightSchedule = night) }
        assertEquals(Decision.BLOCK, BlockPolicy.decide(limited, AppId.YOUTUBE, now, 23 * 60, 0))
        assertEquals(Decision.ALLOW_COUNTING, BlockPolicy.decide(limited, AppId.YOUTUBE, now, noon, 0))
        val off = prefsWith(AppId.YOUTUBE, AppSetting(BlockMode.OFF)) { copy(nightSchedule = night) }
        assertEquals(Decision.ALLOW, BlockPolicy.decide(off, AppId.YOUTUBE, now, 23 * 60, 0))
    }

    @Test
    fun timeWindow_wrapsPastMidnight() {
        val w = TimeWindow(true, 21 * 60, 7 * 60)
        assertTrue(w.contains(21 * 60))
        assertTrue(w.contains(23 * 60 + 59))
        assertTrue(w.contains(0))
        assertTrue(w.contains(6 * 60 + 59))
        assertFalse(w.contains(7 * 60))
        assertFalse(w.contains(noon))
        assertFalse(w.copy(enabled = false).contains(22 * 60))
    }

    @Test
    fun timeWindow_sameDay() {
        val w = TimeWindow(true, 8 * 60, 14 * 60)
        assertTrue(w.contains(8 * 60))
        assertTrue(w.contains(13 * 60 + 59))
        assertFalse(w.contains(14 * 60))
        assertFalse(w.contains(7 * 60))
    }

    @Test
    fun selfControlTimer_endsProtection() {
        val p = Prefs(protectionOn = true, pendingOffAt = now + 10 * 60_000)
        assertTrue(p.isProtectionActive(now))
        assertEquals(Decision.BLOCK, BlockPolicy.decide(p, AppId.YOUTUBE, now, noon, 0))
        val later = now + 10 * 60_000
        assertFalse(p.isProtectionActive(later))
        assertEquals(Decision.ALLOW, BlockPolicy.decide(p, AppId.YOUTUBE, later, noon, 0))
    }

    @Test
    fun usageAccumulator_countsOnlyShortGaps() {
        val acc = UsageAccumulator(maxGapMs = 15_000)
        assertEquals(0, acc.onSeen(AppId.YOUTUBE, 0))          // first sighting starts the clock
        assertEquals(5_000, acc.onSeen(AppId.YOUTUBE, 5_000))
        assertEquals(10_000, acc.onSeen(AppId.YOUTUBE, 15_000))
        assertEquals(0, acc.onSeen(AppId.YOUTUBE, 60_000))     // user was away
        assertEquals(1_000, acc.onSeen(AppId.YOUTUBE, 61_000))
        acc.stop(AppId.YOUTUBE)
        assertEquals(0, acc.onSeen(AppId.YOUTUBE, 62_000))
    }

    @Test
    fun usageAccumulator_appsAreIndependent() {
        val acc = UsageAccumulator()
        acc.onSeen(AppId.YOUTUBE, 0)
        assertEquals(0, acc.onSeen(AppId.INSTAGRAM, 1_000))
        assertEquals(2_000, acc.onSeen(AppId.YOUTUBE, 2_000))
    }

    @Test
    fun strictnessOrder() {
        assertTrue(BlockMode.ALWAYS.strictness > BlockMode.DAILY_LIMIT.strictness)
        assertTrue(BlockMode.DAILY_LIMIT.strictness > BlockMode.OFF.strictness)
    }

    @Test
    fun streakDays() {
        assertEquals(0, DateUtil.streakDays(0, 100))
        assertEquals(1, DateUtil.streakDays(100, 100))
        assertEquals(5, DateUtil.streakDays(96, 100))
        assertEquals(0, DateUtil.streakDays(101, 100)) // broken today, restarts tomorrow
    }

    @Test
    fun defaults_snapchatOff_restAlways() {
        val p = Prefs()
        assertEquals(BlockMode.OFF, p.setting(AppId.SNAPCHAT).mode)
        Prefs.MAIN_APPS.forEach { assertEquals(BlockMode.ALWAYS, p.setting(it).mode) }
    }

    @Test
    fun interval_15on15off_followsTheClock() {
        val s = AppSetting(BlockMode.INTERVAL, onMinutes = 15, offMinutes = 15)
        val p = Prefs(apps = Prefs.DEFAULT_APPS + (AppId.YOUTUBE to s))
        fun at(h: Int, m: Int) = BlockPolicy.decide(p, AppId.YOUTUBE, 0L, h * 60 + m, 0L)
        assertEquals(Decision.ALLOW, at(10, 0))
        assertEquals(Decision.ALLOW, at(10, 14))
        assertEquals(Decision.BLOCK, at(10, 15))
        assertEquals(Decision.BLOCK, at(10, 29))
        assertEquals(Decision.ALLOW, at(10, 30))
        assertEquals(Decision.BLOCK, at(10, 45))
    }

    @Test
    fun interval_minutesLeft_andUnevenCycle() {
        val s = AppSetting(BlockMode.INTERVAL, onMinutes = 5, offMinutes = 60)
        assertEquals(IntervalCycle(true, 5), IntervalCycle.of(s, 0))
        assertEquals(IntervalCycle(true, 1), IntervalCycle.of(s, 4))
        assertEquals(IntervalCycle(false, 60), IntervalCycle.of(s, 5))
        assertEquals(IntervalCycle(true, 5), IntervalCycle.of(s, 65))
    }

    @Test
    fun interval_scheduleStillBlocks_andIsLooserThanDailyLimit() {
        val s = AppSetting(BlockMode.INTERVAL)
        val p = Prefs(apps = Prefs.DEFAULT_APPS + (AppId.YOUTUBE to s), nightSchedule = TimeWindow(true, 21 * 60, 7 * 60))
        assertEquals(Decision.BLOCK, BlockPolicy.decide(p, AppId.YOUTUBE, 0L, 22 * 60, 0L))
        assertTrue(BlockMode.INTERVAL.strictness < BlockMode.DAILY_LIMIT.strictness)
        assertTrue(BlockMode.INTERVAL.strictness > BlockMode.OFF.strictness)
    }
}
