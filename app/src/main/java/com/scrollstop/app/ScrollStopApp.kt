package com.scrollstop.app

import android.app.Application
import android.util.Log
import com.scrollstop.app.data.PrefsRepository
import com.scrollstop.app.data.StatsDatabase
import com.scrollstop.app.data.StatsRepository
import com.scrollstop.app.security.PinManager
import com.scrollstop.app.util.LocaleHelper
import com.scrollstop.app.util.Notifier
import com.scrollstop.app.util.ProtectionCheck
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Simple manual dependency injection: one container per process. */
class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val prefsRepository = PrefsRepository(app)
    val statsRepository = StatsRepository(StatsDatabase.create(app).statsDao())
    val pinManager = PinManager(prefsRepository)

    /** True while the accessibility service is connected (same process as the UI). */
    val serviceRunning = MutableStateFlow(false)

    /**
     * After the PIN was entered in the app, system Settings pages about ScrollStop are not
     * guarded until this time (so a parent can deactivate / uninstall on purpose).
     */
    @Volatile
    var settingsUnlockedUntil: Long = 0L
}

fun CoroutineScope.launchSafely(block: suspend CoroutineScope.() -> Unit): Job =
    launch(CoroutineExceptionHandler { _, t -> Log.w("ScrollStop", "background task failed", t) }, block = block)

class ScrollStopApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifier.ensureChannel(this)
        ProtectionCheck.schedule(this)
        // Keep the cached language in step with stored settings (used by service + notifications).
        container.appScope.launchSafely {
            container.prefsRepository.prefs.collect { LocaleHelper.cachedLanguage = it.language }
        }
    }
}
