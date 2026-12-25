package io.github.tomiroba.kalitka

import android.app.Application
import android.content.Context
import io.github.tomiroba.kalitka.data.Apps
import io.github.tomiroba.kalitka.data.Store
import io.github.tomiroba.kalitka.data.Usage
import io.github.tomiroba.kalitka.update.UpdateJob
import io.github.tomiroba.kalitka.update.Updater

class App : Application() {
    val store by lazy { Store(this) }
    val usage by lazy { Usage(this) }
    val apps by lazy { Apps(this) }
    val updater by lazy { Updater(this) }

    override fun onCreate() {
        super.onCreate()
        UpdateJob.schedule(this)
    }
}

val Context.app get() = applicationContext as App
