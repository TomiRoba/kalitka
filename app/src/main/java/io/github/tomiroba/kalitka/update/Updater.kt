package io.github.tomiroba.kalitka.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import io.github.tomiroba.kalitka.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Downloading(val version: String) : UpdateState
    data class Installing(val version: String) : UpdateState

    /** Android wants the user to confirm this one. */
    data class NeedsConfirm(val confirm: Intent) : UpdateState
    data class Failed(val message: String) : UpdateState
}

data class Release(val version: String, val url: String, val sha256: String?)

/** Takes new versions from GitHub Releases. This is the only place in the app that touches the network. */
class Updater(private val context: Context) {
    val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private val lock = Mutex()

    suspend fun run() {
        if (!lock.tryLock()) return
        try {
            withContext(Dispatchers.IO) {
                state.value = UpdateState.Checking
                val release = latest()
                if (release == null || !isNewer(release.version, BuildConfig.VERSION_NAME)) {
                    state.value = UpdateState.UpToDate
                    return@withContext
                }
                state.value = UpdateState.Downloading(release.version)
                val apk = download(release)
                state.value = UpdateState.Installing(release.version)
                install(apk)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) { state.value = UpdateState.Idle; throw e }
            Log.w("Kalitka", "Update failed", e)
            state.value = UpdateState.Failed(e.message ?: e.javaClass.simpleName)
        } finally {
            lock.unlock()
        }
    }

    private fun latest(): Release? = try {
        parseRelease(get("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest") { it.readBytes().decodeToString() })
    } catch (e: HttpError) {
        // The API allows 60 requests an hour per address, which a VPN or a mobile network shares among many people.
        if (e.code != 403 && e.code != 429) throw e
        releaseFromRedirect(redirect("https://github.com/${BuildConfig.REPO}/releases/latest"))
    }

    private fun redirect(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.instanceFollowRedirects = false
            c.requestMethod = "HEAD"
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "Kalitka")
            if (c.responseCode !in 300..399) throw HttpError(c.responseCode)
            return c.getHeaderField("Location")
        } finally {
            c.disconnect()
        }
    }

    private fun <T> get(url: String, read: (java.io.InputStream) -> T): T {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "Kalitka")
            if (c.responseCode != 200) throw HttpError(c.responseCode)
            return c.inputStream.use(read)
        } finally {
            c.disconnect()
        }
    }

    private fun download(release: Release): File {
        val file = File(context.cacheDir, "update.apk")
        val sha = MessageDigest.getInstance("SHA-256")
        get(release.url) { input ->
            file.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    sha.update(buffer, 0, n)
                    out.write(buffer, 0, n)
                }
            }
        }
        val actual = sha.digest().joinToString("") { "%02x".format(it) }
        if (release.sha256 != null && release.sha256 != actual) {
            file.delete()
            throw IOException("Checksum mismatch")
        }
        return file
    }

    /** Android itself refuses the update unless it is signed with the same key as the installed app. */
    private fun install(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val result = PendingIntent.getBroadcast(context, id, Intent(context, InstallReceiver::class.java), flags)
            session.commit(result.intentSender)
        }
        apk.delete()
    }

    private class HttpError(val code: Int) : IOException("HTTP $code")

    companion object {
        /** The ordinary "latest release" page redirects to the tag. It gives no checksum; the signature check remains. */
        fun releaseFromRedirect(location: String?): Release? {
            val version = location?.substringAfter("/releases/tag/v", "").orEmpty()
            if (!Regex("[0-9]+(\\.[0-9]+)*").matches(version)) return null
            return Release(version, "https://github.com/${BuildConfig.REPO}/releases/download/v$version/kalitka-$version.apk", null)
        }

        fun parseRelease(json: String): Release? {
            val root = Json.parseToJsonElement(json).jsonObject
            val asset = root["assets"]?.jsonArray?.map { it.jsonObject }
                ?.firstOrNull { it["name"]?.jsonPrimitive?.content?.endsWith(".apk") == true } ?: return null
            return Release(
                version = root.getValue("tag_name").jsonPrimitive.content.removePrefix("v"),
                url = asset.getValue("browser_download_url").jsonPrimitive.content,
                sha256 = asset["digest"]?.jsonPrimitive?.content?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
            )
        }

        fun isNewer(candidate: String, current: String): Boolean {
            fun parts(v: String) = v.split('.').map { it.toIntOrNull() ?: 0 }
            val a = parts(candidate)
            val b = parts(current)
            for (i in 0 until maxOf(a.size, b.size)) {
                val d = (a.getOrNull(i) ?: 0) - (b.getOrNull(i) ?: 0)
                if (d != 0) return d > 0
            }
            return false
        }
    }
}
