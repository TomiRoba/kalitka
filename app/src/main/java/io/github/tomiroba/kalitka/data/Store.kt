package io.github.tomiroba.kalitka.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import io.github.tomiroba.kalitka.core.AppState
import io.github.tomiroba.kalitka.core.rememberRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors

/** The whole app state in one small JSON file in private storage. */
class Store(context: Context) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val path = File(context.filesDir, "state.json")
    private val file = AtomicFile(path)
    private val writer = Executors.newSingleThreadExecutor()
    private val flow = MutableStateFlow(load())
    val state: StateFlow<AppState> = flow

    @Synchronized
    fun update(change: (AppState) -> AppState) {
        val next = rememberRules(flow.value, change(flow.value), LocalDate.now().toEpochDay())
        if (next == flow.value) return
        flow.value = next
        writer.execute { save(next) }
    }

    private fun load(): AppState = try {
        if (path.exists()) json.decodeFromString(file.readFully().decodeToString()) else AppState()
    } catch (e: Exception) {
        // Keep the unreadable file: it may hold rules worth rescuing.
        Log.e("Kalitka", "Cannot read state", e)
        path.copyTo(File(path.parentFile, "state.broken.json"), overwrite = true)
        AppState()
    }

    private fun save(state: AppState) {
        val out = file.startWrite()
        try {
            out.write(json.encodeToString(state).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            Log.e("Kalitka", "Cannot save state", e)
        }
    }
}
