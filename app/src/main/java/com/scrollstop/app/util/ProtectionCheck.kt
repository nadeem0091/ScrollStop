package com.scrollstop.app.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.scrollstop.app.ScrollStopApp
import com.scrollstop.app.launchSafely
import java.util.concurrent.TimeUnit

/**
 * Shows the "Protection is off" notification if the user wants protection but the
 * accessibility service is not running. Runs after boot, after app updates and every 15 min.
 */
object ProtectionCheck {
    private const val WORK_NAME = "protection_check"

    suspend fun run(context: Context) {
        val app = context.applicationContext as ScrollStopApp
        val prefs = app.container.prefsRepository.current()
        LocaleHelper.cachedLanguage = prefs.language
        val wantsProtection = prefs.onboardingDone && prefs.isProtectionActive(System.currentTimeMillis())
        if (wantsProtection && !ProtectionStatus.isServiceEnabled(context)) {
            Notifier.showProtectionOff(context)
        } else {
            Notifier.cancelProtectionOff(context)
        }
    }

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<ProtectionCheckWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}

class ProtectionCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { ProtectionCheck.run(applicationContext) }
        return Result.success()
    }
}

/** Re-checks protection after a reboot or after ScrollStop itself is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val app = context.applicationContext as ScrollStopApp
        app.container.appScope.launchSafely {
            try {
                ProtectionCheck.schedule(context)
                ProtectionCheck.run(context)
            } finally {
                pending.finish()
            }
        }
    }
}
