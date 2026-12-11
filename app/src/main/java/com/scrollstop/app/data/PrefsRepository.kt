package com.scrollstop.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scrollstop.app.detection.AppId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "scrollstop_prefs")

/** All settings, stored locally with Jetpack DataStore. */
class PrefsRepository(context: Context) {

    private val store = context.applicationContext.dataStore

    private object K {
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val DISCLOSURE = booleanPreferencesKey("disclosure_accepted")
        val LANGUAGE = stringPreferencesKey("language")
        val PROTECTION = booleanPreferencesKey("protection_on")
        val NIGHT_ON = booleanPreferencesKey("night_on")
        val NIGHT_START = intPreferencesKey("night_start")
        val NIGHT_END = intPreferencesKey("night_end")
        val STUDY_ON = booleanPreferencesKey("study_on")
        val STUDY_START = intPreferencesKey("study_start")
        val STUDY_END = intPreferencesKey("study_end")
        val SELF_CONTROL = booleanPreferencesKey("self_control")
        val PENDING_OFF = longPreferencesKey("pending_off_at")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_LEN = intPreferencesKey("pin_length")
        val QUESTION = intPreferencesKey("security_question")
        val ANSWER_HASH = stringPreferencesKey("answer_hash")
        val ANSWER_SALT = stringPreferencesKey("answer_salt")
        val PIN_FAILS = intPreferencesKey("pin_fail_count")
        val PIN_LOCKED_UNTIL = longPreferencesKey("pin_locked_until")
        val UNINSTALL = booleanPreferencesKey("uninstall_protection")
        val STREAK_START = longPreferencesKey("streak_start_day")
        val HIDE_FEEDS = booleanPreferencesKey("hide_shorts_in_feeds")
        val SILENT = booleanPreferencesKey("silent_mode")

        fun mode(app: AppId) = stringPreferencesKey("mode_${app.name}")
        fun limit(app: AppId) = intPreferencesKey("limit_${app.name}")
        fun intervalOn(app: AppId) = intPreferencesKey("interval_on_${app.name}")
        fun intervalOff(app: AppId) = intPreferencesKey("interval_off_${app.name}")
    }

    val prefs: Flow<Prefs> = store.data.map { it.toPrefs() }

    suspend fun current(): Prefs = prefs.first()

    private fun Preferences.toPrefs(): Prefs {
        val d = Prefs()
        val apps = AppId.entries.associateWith { app ->
            val def = d.setting(app)
            AppSetting(
                mode = this[K.mode(app)]?.let { runCatching { BlockMode.valueOf(it) }.getOrNull() } ?: def.mode,
                limitMinutes = this[K.limit(app)] ?: def.limitMinutes,
                onMinutes = this[K.intervalOn(app)] ?: def.onMinutes,
                offMinutes = this[K.intervalOff(app)] ?: def.offMinutes,
            )
        }
        return Prefs(
            onboardingDone = this[K.ONBOARDING] ?: d.onboardingDone,
            disclosureAccepted = this[K.DISCLOSURE] ?: d.disclosureAccepted,
            language = this[K.LANGUAGE] ?: d.language,
            protectionOn = this[K.PROTECTION] ?: d.protectionOn,
            apps = apps,
            nightSchedule = TimeWindow(
                this[K.NIGHT_ON] ?: d.nightSchedule.enabled,
                this[K.NIGHT_START] ?: d.nightSchedule.startMinute,
                this[K.NIGHT_END] ?: d.nightSchedule.endMinute,
            ),
            studySchedule = TimeWindow(
                this[K.STUDY_ON] ?: d.studySchedule.enabled,
                this[K.STUDY_START] ?: d.studySchedule.startMinute,
                this[K.STUDY_END] ?: d.studySchedule.endMinute,
            ),
            selfControl = this[K.SELF_CONTROL] ?: d.selfControl,
            pendingOffAt = this[K.PENDING_OFF] ?: d.pendingOffAt,
            pinHash = this[K.PIN_HASH],
            pinSalt = this[K.PIN_SALT],
            // PINs saved before the length was stored were always 4 digits.
            pinLength = this[K.PIN_LEN] ?: if (this[K.PIN_HASH] != null) 4 else 6,
            securityQuestion = this[K.QUESTION] ?: 0,
            answerHash = this[K.ANSWER_HASH],
            answerSalt = this[K.ANSWER_SALT],
            pinFailCount = this[K.PIN_FAILS] ?: 0,
            pinLockedUntil = this[K.PIN_LOCKED_UNTIL] ?: 0L,
            uninstallProtection = this[K.UNINSTALL] ?: d.uninstallProtection,
            streakStartDay = this[K.STREAK_START] ?: 0L,
            hideShortsInFeeds = this[K.HIDE_FEEDS] ?: d.hideShortsInFeeds,
            silentMode = this[K.SILENT] ?: d.silentMode,
        )
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit { block(it) }
    }

    suspend fun setOnboardingDone(done: Boolean) = edit { it[K.ONBOARDING] = done }
    suspend fun setDisclosureAccepted(v: Boolean) = edit { it[K.DISCLOSURE] = v }
    suspend fun setLanguage(lang: String) = edit { it[K.LANGUAGE] = lang }

    /**
     * Turns protection on/off and keeps the streak in step:
     * on -> streak starts today (if not running), off -> streak is lost.
     */
    suspend fun setProtection(on: Boolean, todayEpochDay: Long) = edit {
        it[K.PROTECTION] = on
        it[K.PENDING_OFF] = 0L
        if (on) {
            if ((it[K.STREAK_START] ?: 0L) == 0L) it[K.STREAK_START] = todayEpochDay
        } else {
            it[K.STREAK_START] = 0L
        }
    }

    suspend fun setPendingOff(atMs: Long) = edit { it[K.PENDING_OFF] = atMs }

    /** Watching Shorts (inside a daily limit) today means the streak restarts tomorrow. */
    suspend fun breakStreak(todayEpochDay: Long) = edit {
        if ((it[K.PROTECTION] ?: true)) it[K.STREAK_START] = todayEpochDay + 1
    }

    suspend fun setAppMode(app: AppId, mode: BlockMode) = edit { it[K.mode(app)] = mode.name }
    suspend fun setAppLimit(app: AppId, minutes: Int) = edit { it[K.limit(app)] = minutes }
    suspend fun setAppInterval(app: AppId, onMinutes: Int, offMinutes: Int) = edit {
        it[K.intervalOn(app)] = onMinutes
        it[K.intervalOff(app)] = offMinutes
    }

    suspend fun setNightSchedule(w: TimeWindow) = edit {
        it[K.NIGHT_ON] = w.enabled; it[K.NIGHT_START] = w.startMinute; it[K.NIGHT_END] = w.endMinute
    }

    suspend fun setStudySchedule(w: TimeWindow) = edit {
        it[K.STUDY_ON] = w.enabled; it[K.STUDY_START] = w.startMinute; it[K.STUDY_END] = w.endMinute
    }

    suspend fun setSelfControl(v: Boolean) = edit { it[K.SELF_CONTROL] = v }
    suspend fun setUninstallProtection(v: Boolean) = edit { it[K.UNINSTALL] = v }
    suspend fun setHideShortsInFeeds(v: Boolean) = edit { it[K.HIDE_FEEDS] = v }
    suspend fun setSilentMode(v: Boolean) = edit { it[K.SILENT] = v }

    suspend fun savePin(pinHash: String, pinSalt: String, question: Int, answerHash: String, answerSalt: String) =
        edit {
            it[K.PIN_HASH] = pinHash
            it[K.PIN_SALT] = pinSalt
            it[K.PIN_LEN] = 6
            it[K.QUESTION] = question
            it[K.ANSWER_HASH] = answerHash
            it[K.ANSWER_SALT] = answerSalt
            it[K.PIN_FAILS] = 0
            it[K.PIN_LOCKED_UNTIL] = 0L
        }

    suspend fun clearPin() = edit {
        it.remove(K.PIN_HASH); it.remove(K.PIN_SALT); it.remove(K.PIN_LEN); it.remove(K.ANSWER_HASH); it.remove(K.ANSWER_SALT)
        it[K.PIN_FAILS] = 0
        it[K.PIN_LOCKED_UNTIL] = 0L
        it[K.UNINSTALL] = false
    }

    suspend fun setPinFailures(count: Int, lockedUntil: Long) = edit {
        it[K.PIN_FAILS] = count
        it[K.PIN_LOCKED_UNTIL] = lockedUntil
    }
}
