package io.github.tomiroba.kalitka.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import io.github.tomiroba.kalitka.core.ThemeId

/** The launcher icon has one manifest alias per theme; exactly one of them is enabled. */
object IconSync {
    fun component(context: Context, theme: ThemeId) =
        ComponentName(context.packageName, "io.github.tomiroba.kalitka.Icon_${theme.name}")

    fun apply(context: Context, theme: ThemeId) {
        val pm = context.packageManager
        // The new icon goes first, so the app is never without one.
        for (t in listOf(theme) + (ThemeId.entries - theme)) {
            val name = component(context, t)
            val on = when (pm.getComponentEnabledSetting(name)) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> t == ThemeId.FOREST
                else -> pm.getComponentEnabledSetting(name) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }
            if (on == (t == theme)) continue
            val state = if (t == theme) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            pm.setComponentEnabledSetting(name, state, PackageManager.DONT_KILL_APP)
        }
    }
}
