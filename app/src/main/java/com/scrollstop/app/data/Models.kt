package com.scrollstop.app.data

import com.scrollstop.app.detection.AppId

/** Per-app blocking mode chosen by the user. */
enum class BlockMode {
    /** Short videos are always blocked (default). */
    ALWAYS,

    /** Allowed for [AppSetting.limitMinutes] per day, then blocked until midnight. */
    DAILY_LIMIT,

    /**
     * "Slowly reduce the habit": allowed for [AppSetting.onMinutes], then blocked for
     * [AppSetting.offMinutes], repeating all day (cycle follows the clock from midnight).
     */
    INTERVAL,

    /** Not blocked at all. */
    OFF;

    /** Higher = stricter. Used to tell "loosening" changes from "tightening" ones. */
    val strictness: Int
        get() = when (this) {
            ALWAYS -> 3
            DAILY_LIMIT -> 2
            INTERVAL -> 1
            OFF -> 0
        }
}

data class AppSetting(
    val mode: BlockMode,
    val limitMinutes: Int = 15,
    /** INTERVAL mode: minutes Shorts are allowed in each cycle. */
    val onMinutes: Int = 15,
    /** INTERVAL mode: minutes Shorts are blocked in each cycle. */
    val offMinutes: Int = 15,
)

/** A daily time window, e.g. 21:00-07:00. Minutes since midnight; may wrap past midnight. */
data class TimeWindow(
    val enabled: Boolean,
    val startMinute: Int,
    val endMinute: Int,
) {
    fun contains(minuteOfDay: Int): Boolean {
        if (!enabled || startMinute == endMinute) return false
        return if (startMinute < endMinute) {
            minuteOfDay in startMinute until endMinute
        } else {
            minuteOfDay >= startMinute || minuteOfDay < endMinute
        }
    }
}

data class Prefs(
    val onboardingDone: Boolean = false,
    val disclosureAccepted: Boolean = false,
    val language: String = "en",
    val protectionOn: Boolean = true,
    val apps: Map<AppId, AppSetting> = DEFAULT_APPS,
    val nightSchedule: TimeWindow = TimeWindow(false, 21 * 60, 7 * 60),
    val studySchedule: TimeWindow = TimeWindow(false, 8 * 60, 14 * 60),
    val selfControl: Boolean = false,
    /** When self-control is on, protection turns off at this time (0 = nothing pending). */
    val pendingOffAt: Long = 0L,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    /** Digits in the saved PIN: 6, or 4 for PINs made by older versions. */
    val pinLength: Int = 6,
    val securityQuestion: Int = 0,
    val answerHash: String? = null,
    val answerSalt: String? = null,
    val pinFailCount: Int = 0,
    val pinLockedUntil: Long = 0L,
    val uninstallProtection: Boolean = false,
    /** Cover Shorts shelves / thumbnails / tabs so they are not even seen. */
    val hideShortsInFeeds: Boolean = false,
    /** Block quietly: no "Shorts blocked" message, covers look like empty app background. */
    val silentMode: Boolean = true,
    /** Epoch day the current "Shorts-free" streak started (0 = no streak). */
    val streakStartDay: Long = 0L,
) {
    val hasPin: Boolean get() = pinHash != null && pinSalt != null

    fun setting(app: AppId): AppSetting = apps[app] ?: DEFAULT_APPS.getValue(app)

    /** Protection counts as active unless switched off or a self-control timer has finished. */
    fun isProtectionActive(nowMs: Long): Boolean =
        protectionOn && !(pendingOffAt > 0 && nowMs >= pendingOffAt)

    fun isScheduleActive(minuteOfDay: Int): Boolean =
        nightSchedule.contains(minuteOfDay) || studySchedule.contains(minuteOfDay)

    companion object {
        val DEFAULT_APPS: Map<AppId, AppSetting> = mapOf(
            AppId.YOUTUBE to AppSetting(BlockMode.ALWAYS),
            AppId.INSTAGRAM to AppSetting(BlockMode.ALWAYS),
            AppId.FACEBOOK to AppSetting(BlockMode.ALWAYS),
            AppId.TIKTOK to AppSetting(BlockMode.ALWAYS),
            AppId.SNAPCHAT to AppSetting(BlockMode.OFF),
            AppId.BROWSER to AppSetting(BlockMode.ALWAYS),
        )

        val LIMIT_CHOICES = listOf(5, 15, 30, 60)
        val INTERVAL_ON_CHOICES = listOf(5, 10, 15, 30)
        val INTERVAL_OFF_CHOICES = listOf(15, 30, 45, 60)

        /** Main apps shown as big cards on the home screen. */
        val MAIN_APPS = listOf(AppId.YOUTUBE, AppId.INSTAGRAM, AppId.FACEBOOK, AppId.TIKTOK)
        val EXTRA_APPS = listOf(AppId.SNAPCHAT, AppId.BROWSER)
    }
}
