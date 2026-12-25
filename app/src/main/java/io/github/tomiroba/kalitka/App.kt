package io.github.tomiroba.kalitka

import android.app.Application
import android.content.Context
import android.util.Log
import io.github.tomiroba.kalitka.core.ThemeId
import io.github.tomiroba.kalitka.data.Apps
import io.github.tomiroba.kalitka.data.Store
import io.github.tomiroba.kalitka.data.Usage
import io.github.tomiroba.kalitka.ui.Palette
import io.github.tomiroba.kalitka.update.UpdateJob
import io.github.tomiroba.kalitka.update.Updater
import io.github.tomiroba.kalitka.widget.TodayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class App : Application() {
    val store by lazy { Store(this) }
    val usage by lazy { Usage(this) }
    val apps by lazy { Apps(this) }
    val updater by lazy { Updater(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val redraws = Channel<Unit>(Channel.CONFLATED)

    override fun onCreate() {
        super.onCreate()
        Palette.use(store.state.value.theme)
        UpdateJob.schedule(this)
        scope.launch {
            for (request in redraws) {
                // Let Android note that the last app was closed, and fold bursts into one redraw.
                delay(400)
                try { TodayWidget.refresh(this@App) } catch (e: Exception) { Log.w("Kalitka", "Widget not updated", e) }
            }
        }
        scope.launch { store.state.map { Triple(it.theme, it.hero, it.rules) }.distinctUntilChanged().collect { refreshWidgets() } }
    }

    fun setTheme(theme: ThemeId) {
        Palette.use(theme)
        store.update { it.copy(theme = theme) }
    }

    /** Cheap to call often. */
    fun refreshWidgets() { redraws.trySend(Unit) }
}

val Context.app get() = applicationContext as App
