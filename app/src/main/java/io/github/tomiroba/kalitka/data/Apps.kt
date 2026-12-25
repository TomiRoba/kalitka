package io.github.tomiroba.kalitka.data

import android.content.Context
import android.content.Intent
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.ConcurrentHashMap

data class AppInfo(val pkg: String, val label: String)

class Apps(private val context: Context) {
    private val pm = context.packageManager
    private val labels = ConcurrentHashMap<String, String>()
    private val icons = ConcurrentHashMap<String, ImageBitmap>()

    fun installed(): List<AppInfo> =
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.distinct()
            .filter { it != context.packageName && it !in homes() }
            .map { AppInfo(it, label(it)) }
            .sortedBy { it.label.lowercase() }

    fun homes(): Set<String> =
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }
            // Settings registers a fallback home screen, yet it is an ordinary app.
            .filter { it != "com.android.settings" }.toSet()

    fun keyboards(): Set<String> =
        context.getSystemService(InputMethodManager::class.java).inputMethodList.map { it.packageName }.toSet()

    fun launchable(pkg: String) = pm.getLaunchIntentForPackage(pkg) != null

    /** Leaves only what the user opened by hand: no home screen, system windows or Kalitka itself. */
    fun opened(usage: Map<String, Long>): Map<String, Long> {
        val homes = homes()
        return usage.filterKeys { it != context.packageName && it !in homes && launchable(it) }
    }

    fun label(pkg: String): String = labels.getOrPut(pkg) {
        runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
    }

    fun icon(pkg: String): ImageBitmap? = icons[pkg]
        ?: runCatching { pm.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()?.also { icons[pkg] = it }
}
