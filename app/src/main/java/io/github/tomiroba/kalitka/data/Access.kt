package io.github.tomiroba.kalitka.data

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.os.Process
import android.provider.Settings
import io.github.tomiroba.kalitka.guard.GuardService

/** What the user has allowed so far. */
data class Access(val usage: Boolean, val guard: Boolean, val install: Boolean) {
    val ready get() = usage && guard

    companion object {
        fun of(c: Context): Access {
            val ops = c.getSystemService(AppOpsManager::class.java)
            val usage = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
            val me = ComponentName(c, GuardService::class.java)
            val enabled = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty().split(':').mapNotNull(ComponentName::unflattenFromString)
            return Access(usage == AppOpsManager.MODE_ALLOWED, me in enabled, c.packageManager.canRequestPackageInstalls())
        }
    }
}
