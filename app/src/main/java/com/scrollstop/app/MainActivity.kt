package com.scrollstop.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.scrollstop.app.ui.MainViewModel
import com.scrollstop.app.ui.ScrollStopRoot
import com.scrollstop.app.ui.theme.ScrollStopTheme
import com.scrollstop.app.util.LocaleHelper

/** Single activity. AppCompatActivity is used only for per-app language (Urdu / English). */
class MainActivity : AppCompatActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        LocaleHelper.ensureDefault()
        vm.syncLanguage(LocaleHelper.currentAppLanguage())

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) = vm.refreshSystemState()
            override fun onStop(owner: LifecycleOwner) {
                // Leaving the app re-locks PIN-protected settings (not on rotation / language change).
                if (!isChangingConfigurations) vm.lock()
            }
        })

        handleIntent(intent)

        setContent {
            val urdu = LocalConfiguration.current.locales[0].language == LocaleHelper.URDU
            ScrollStopTheme(urdu = urdu) {
                ScrollStopRoot(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_TAMPER, false) == true) {
            intent.removeExtra(EXTRA_TAMPER)
            vm.onTamperAttempt()
        }
    }

    companion object {
        const val EXTRA_TAMPER = "com.scrollstop.app.extra.TAMPER"
    }
}
