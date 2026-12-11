package com.scrollstop.app.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scrollstop.app.R
import com.scrollstop.app.ScrollStopApp
import com.scrollstop.app.data.BlockMode
import com.scrollstop.app.data.DailyStat
import com.scrollstop.app.data.Prefs
import com.scrollstop.app.data.TimeWindow
import com.scrollstop.app.data.WeekDay
import com.scrollstop.app.detection.AppId
import com.scrollstop.app.security.PinHasher
import com.scrollstop.app.security.PinResult
import com.scrollstop.app.security.ScrollStopDeviceAdminReceiver
import com.scrollstop.app.util.AppIconHider
import com.scrollstop.app.util.DateUtil
import com.scrollstop.app.util.LocaleHelper
import com.scrollstop.app.util.Notifier
import com.scrollstop.app.util.ProtectionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StatsState(
    val today: Map<AppId, DailyStat> = emptyMap(),
    val week: List<WeekDay> = emptyList(),
    val allTimeBlocks: Int = 0,
) {
    val todayBlocks: Int get() = today.values.sumOf { it.blocks }
}

data class UiState(
    val loaded: Boolean = false,
    val prefs: Prefs = Prefs(),
    val serviceEnabled: Boolean = false,
    val adminActive: Boolean = false,
    val iconHidden: Boolean = false,
    val batteryOk: Boolean = true,
    val unlocked: Boolean = false,
    val now: Long = System.currentTimeMillis(),
    val stats: StatsState = StatsState(),
) {
    val protectionActive: Boolean get() = prefs.isProtectionActive(now)
    val countdownRunning: Boolean get() = prefs.protectionOn && prefs.pendingOffAt > now
    val needsUnlock: Boolean get() = prefs.hasPin && !unlocked
}

enum class PinPurpose { UNLOCK, TAMPER }

sealed interface AppDialog {
    data class PinEntry(val purpose: PinPurpose = PinPurpose.UNLOCK) : AppDialog
    data object ForgotPin : AppDialog
    data object SelfControlConfirm : AppDialog
    data object SelfControlBlocked : AppDialog
    data object UninstallInfo : AppDialog
    data object HideIconInfo : AppDialog
}

sealed interface UiEvent {
    data class Message(@StringRes val res: Int) : UiEvent
    data object OpenPinSetup : UiEvent
    data object OpenPermission : UiEvent
    data object RequestDeviceAdmin : UiEvent
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as ScrollStopApp).container
    private val repo = container.prefsRepository
    private val stats = container.statsRepository
    private val pins = container.pinManager

    private val local = MutableStateFlow(LocalState())

    private data class LocalState(
        val serviceEnabled: Boolean = false,
        val adminActive: Boolean = false,
        val iconHidden: Boolean = false,
        val batteryOk: Boolean = true,
        val unlocked: Boolean = false,
        val now: Long = System.currentTimeMillis(),
        val loaded: Boolean = false,
    )

    private val statsFlow: StateFlow<StatsState> = combine(
        stats.observeDay(DateUtil.today()),
        stats.observeWeek(DateUtil.today()),
        stats.observeAllTimeBlocks(),
    ) { today, week, total -> StatsState(today, week, total) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StatsState())

    val state: StateFlow<UiState> = combine(repo.prefs, local, statsFlow, container.serviceRunning) { p, l, s, running ->
        UiState(
            loaded = true,
            prefs = p,
            serviceEnabled = l.serviceEnabled || running,
            adminActive = l.adminActive,
            iconHidden = l.iconHidden,
            batteryOk = l.batteryOk,
            unlocked = l.unlocked,
            now = l.now,
            stats = s,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState())

    private val _dialog = MutableStateFlow<AppDialog?>(null)
    val dialog: StateFlow<AppDialog?> = _dialog.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    /** Runs after the PIN was entered correctly. */
    private var afterPin: (() -> Unit)? = null

    init {
        refreshSystemState()
        // Clock for the self-control countdown; commits "off" when the timer ends.
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                local.update { it.copy(now = now) }
                val p = state.value.prefs
                if (p.protectionOn && p.pendingOffAt in 1..now) {
                    repo.setProtection(false, DateUtil.todayEpochDay())
                }
                delay(if (p.pendingOffAt > 0) 1_000L else 15_000L)
            }
        }
    }

    // ------------------------------------------------------------------ System state

    fun refreshSystemState() {
        val ctx = getApplication<Application>()
        val enabled = ProtectionStatus.isServiceEnabled(ctx)
        local.update {
            it.copy(
                serviceEnabled = enabled,
                adminActive = ScrollStopDeviceAdminReceiver.isActive(ctx),
                iconHidden = AppIconHider.isHidden(ctx),
                batteryOk = ProtectionStatus.isIgnoringBatteryOptimizations(ctx),
                now = System.currentTimeMillis(),
            )
        }
        if (enabled) Notifier.cancelProtectionOff(ctx)
        // Admin was removed outside the app: keep the setting honest.
        viewModelScope.launch {
            val p = repo.current()
            if (p.uninstallProtection && !ScrollStopDeviceAdminReceiver.isActive(ctx)) repo.setUninstallProtection(false)
        }
    }

    /** Called when the app goes to the background: the PIN is needed again next time. */
    fun lock() = local.update { it.copy(unlocked = false) }

    // ------------------------------------------------------------------ Onboarding

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            repo.setLanguage(lang)
            LocaleHelper.apply(lang)
        }
    }

    /** The language can also be changed from Android's own per-app language settings. */
    fun syncLanguage(lang: String) {
        viewModelScope.launch { if (repo.current().language != lang) repo.setLanguage(lang) }
    }

    fun acceptDisclosure() = viewModelScope.launch { repo.setDisclosureAccepted(true) }

    fun finishOnboarding() = viewModelScope.launch {
        repo.setOnboardingDone(true)
        if (repo.current().protectionOn) repo.setProtection(true, DateUtil.todayEpochDay())
    }

    // ------------------------------------------------------------------ Guards

    private fun withPin(action: () -> Unit) {
        if (state.value.needsUnlock) {
            afterPin = action
            _dialog.value = AppDialog.PinEntry()
        } else {
            action()
        }
    }

    /**
     * Every change that makes blocking weaker goes through here:
     * self-control (protection must be off first) and then the PIN.
     */
    private fun guardLoosening(action: () -> Unit) {
        val s = state.value
        if (s.prefs.selfControl && s.protectionActive) {
            _dialog.value = AppDialog.SelfControlBlocked
            return
        }
        withPin(action)
    }

    fun requestUnlock() = withPin { }

    fun dismissDialog() {
        _dialog.value = null
        afterPin = null
    }

    // ------------------------------------------------------------------ Main switch

    fun onMainSwitch() {
        val s = state.value
        when {
            s.countdownRunning -> cancelCountdown()
            s.protectionActive -> withPin {
                if (state.value.prefs.selfControl) {
                    _dialog.value = AppDialog.SelfControlConfirm
                } else {
                    viewModelScope.launch { repo.setProtection(false, DateUtil.todayEpochDay()) }
                }
            }
            else -> viewModelScope.launch {
                repo.setProtection(true, DateUtil.todayEpochDay())
                if (!state.value.serviceEnabled) _events.emit(UiEvent.OpenPermission)
            }
        }
    }

    fun startSelfControlTimer() {
        _dialog.value = null
        viewModelScope.launch { repo.setPendingOff(System.currentTimeMillis() + SELF_CONTROL_MS) }
    }

    fun cancelCountdown() = viewModelScope.launch { repo.setPendingOff(0L) }

    // ------------------------------------------------------------------ Apps

    fun setAppEnabled(app: AppId, enabled: Boolean) {
        if (enabled) {
            viewModelScope.launch { repo.setAppMode(app, BlockMode.ALWAYS) }
        } else {
            guardLoosening { viewModelScope.launch { repo.setAppMode(app, BlockMode.OFF) } }
        }
    }

    fun setAppMode(app: AppId, mode: BlockMode) {
        val current = state.value.prefs.setting(app).mode
        if (mode == current) return
        val apply = { viewModelScope.launch { repo.setAppMode(app, mode) }; Unit }
        if (mode.strictness < current.strictness) guardLoosening(apply) else apply()
    }

    fun setAppLimit(app: AppId, minutes: Int) {
        val current = state.value.prefs.setting(app).limitMinutes
        if (minutes == current) return
        val apply = { viewModelScope.launch { repo.setAppLimit(app, minutes) }; Unit }
        if (minutes > current) guardLoosening(apply) else apply()
    }

    fun setAppInterval(app: AppId, onMinutes: Int, offMinutes: Int) {
        val cur = state.value.prefs.setting(app)
        if (onMinutes == cur.onMinutes && offMinutes == cur.offMinutes) return
        val apply = { viewModelScope.launch { repo.setAppInterval(app, onMinutes, offMinutes) }; Unit }
        // More watching time or a shorter break is a loosening change.
        if (onMinutes > cur.onMinutes || offMinutes < cur.offMinutes) guardLoosening(apply) else apply()
    }

    // ------------------------------------------------------------------ Settings

    fun setNightSchedule(w: TimeWindow) = setSchedule(state.value.prefs.nightSchedule, w) { repo.setNightSchedule(it) }
    fun setStudySchedule(w: TimeWindow) = setSchedule(state.value.prefs.studySchedule, w) { repo.setStudySchedule(it) }

    private fun setSchedule(old: TimeWindow, new: TimeWindow, save: suspend (TimeWindow) -> Unit) {
        val apply = { viewModelScope.launch { save(new) }; Unit }
        // Switching a schedule on is always allowed; anything else could shorten it.
        if (!old.enabled && new.enabled && old.startMinute == new.startMinute && old.endMinute == new.endMinute) {
            apply()
        } else {
            guardLoosening(apply)
        }
    }

    fun setSelfControl(on: Boolean) {
        if (on) viewModelScope.launch { repo.setSelfControl(true) }
        else guardLoosening { viewModelScope.launch { repo.setSelfControl(false) } }
    }

    fun onUninstallToggle(on: Boolean) {
        if (on) {
            if (!state.value.prefs.hasPin) {
                _events.tryEmit(UiEvent.Message(R.string.settings_need_pin))
                return
            }
            _dialog.value = AppDialog.UninstallInfo
        } else {
            guardLoosening {
                ScrollStopDeviceAdminReceiver.deactivate(getApplication())
                viewModelScope.launch { repo.setUninstallProtection(false) }
                local.update { it.copy(adminActive = false) }
            }
        }
    }

    fun setHideShortsInFeeds(on: Boolean) {
        if (on) viewModelScope.launch { repo.setHideShortsInFeeds(true) }
        else guardLoosening { viewModelScope.launch { repo.setHideShortsInFeeds(false) } }
    }

    fun setSilentMode(on: Boolean) {
        viewModelScope.launch { repo.setSilentMode(on) }
    }

    fun onHideIconToggle(hide: Boolean) {
        if (hide) {
            if (!state.value.prefs.hasPin) {
                _events.tryEmit(UiEvent.Message(R.string.settings_need_pin))
                return
            }
            _dialog.value = AppDialog.HideIconInfo
        } else {
            withPin {
                AppIconHider.setHidden(getApplication(), false)
                local.update { it.copy(iconHidden = false) }
            }
        }
    }

    fun confirmHideIcon() {
        _dialog.value = null
        AppIconHider.setHidden(getApplication(), true)
        local.update { it.copy(iconHidden = true) }
    }

    fun confirmUninstallProtection() {
        _dialog.value = null
        viewModelScope.launch {
            repo.setUninstallProtection(true)
            _events.emit(UiEvent.RequestDeviceAdmin)
        }
    }

    fun onDeviceAdminResult() {
        refreshSystemState()
        viewModelScope.launch {
            val active = ScrollStopDeviceAdminReceiver.isActive(getApplication())
            repo.setUninstallProtection(active)
        }
    }

    // ------------------------------------------------------------------ PIN

    fun savePin(pin: String, question: Int, answer: String) {
        viewModelScope.launch {
            pins.setPin(pin, question, answer)
            local.update { it.copy(unlocked = true) }
            _events.emit(UiEvent.Message(R.string.pin_saved))
        }
    }

    fun removePin() = guardLoosening {
        viewModelScope.launch {
            ScrollStopDeviceAdminReceiver.deactivate(getApplication())
            AppIconHider.setHidden(getApplication(), false)
            pins.clearPin()
            local.update { it.copy(adminActive = false, iconHidden = false) }
            _events.emit(UiEvent.Message(R.string.pin_removed))
        }
    }

    /** Opens PIN setup; changing an existing PIN needs the old one (or the security answer). */
    fun openPinSetup() = withPin { _events.tryEmit(UiEvent.OpenPinSetup) }

    suspend fun submitPin(pin: String): PinResult {
        val result = pins.verifyPin(pin)
        if (result is PinResult.Ok) {
            val purpose = (_dialog.value as? AppDialog.PinEntry)?.purpose
            local.update { it.copy(unlocked = true) }
            if (purpose == PinPurpose.TAMPER) {
                container.settingsUnlockedUntil = System.currentTimeMillis() + SETTINGS_UNLOCK_MS
            }
            _dialog.value = null
            val action = afterPin
            afterPin = null
            action?.invoke()
        }
        return result
    }

    fun forgotPin() {
        afterPin = null
        _dialog.value = AppDialog.ForgotPin
    }

    suspend fun submitSecurityAnswer(answer: String): PinResult {
        val result = pins.verifyAnswer(answer)
        if (result is PinResult.Ok) {
            local.update { it.copy(unlocked = true) }
            _dialog.value = null
            _events.emit(UiEvent.OpenPinSetup)
        }
        return result
    }

    fun securityQuestionIndex(): Int = state.value.prefs.securityQuestion

    /** System Settings tried to remove/disable ScrollStop: ask for the PIN. */
    fun onTamperAttempt() {
        viewModelScope.launch {
            if (!repo.current().hasPin) return@launch
            afterPin = null
            _dialog.value = AppDialog.PinEntry(PinPurpose.TAMPER)
        }
    }

    companion object {
        const val SELF_CONTROL_MS = 10 * 60 * 1000L
        const val SETTINGS_UNLOCK_MS = 2 * 60 * 1000L

        fun isValidPin(pin: String) = PinHasher.isValidPin(pin)
    }
}
