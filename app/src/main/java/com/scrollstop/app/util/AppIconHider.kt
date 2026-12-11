package com.scrollstop.app.util

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.scrollstop.app.MainActivity

/**
 * Hides / shows the launcher icon (the `.LauncherAlias` activity-alias).
 *
 * Note: on Android 10+ some launchers show a small "app info" placeholder for apps without
 * a launcher icon. On Android 9 and older the icon disappears completely.
 */
object AppIconHider {
    const val SECRET_CODE = "*#*#7867#*#*"

    private fun alias(context: Context) = ComponentName(context.packageName, "com.scrollstop.app.LauncherAlias")

    fun isHidden(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(alias(context)) ==
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    fun setHidden(context: Context, hidden: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            alias(context),
            if (hidden) PackageManager.COMPONENT_ENABLED_STATE_DISABLED else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}

/** Opens ScrollStop when the user dials *#*#7867#*#*. */
class SecretCodeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        runCatching { context.startActivity(open) }
    }
}
