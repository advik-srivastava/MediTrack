package com.meditrack.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.meditrack.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A published GitHub release that carries an APK. */
data class AppRelease(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState
    data class ReadyToInstall(val release: AppRelease, val file: File) : UpdateState
    data class Failed(val message: String, val release: AppRelease? = null) : UpdateState
}

/**
 * Checks the GitHub repo's latest release, downloads its APK and hands it to the system installer.
 * Android always asks the user to confirm the install, and only accepts it if it's signed with the same key.
 */
class UpdateManager(private val context: Context, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _sheetVisible = MutableStateFlow(false)
    /** Whether the update sheet is on screen; the root composable draws it above every tab. */
    val sheetVisible: StateFlow<Boolean> = _sheetVisible.asStateFlow()
    fun showSheet() { _sheetVisible.value = true }
    fun hideSheet() { _sheetVisible.value = false }

    /** Version the user tapped "Later" on during this launch; the automatic prompt stays quiet for it. */
    var dismissedVersion: String? = null
    private var checkedThisLaunch = false
    private var download: Job? = null

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    /** Automatic check on launch: at most once per process. */
    fun checkOnLaunch() {
        if (checkedThisLaunch) return
        checkedThisLaunch = true
        scope.launch {
            check()
            val s = _state.value
            if (s is UpdateState.Available && s.release.version != dismissedVersion) showSheet()
        }
    }

    /** From a "Check for updates" tap: reopen an update in progress, or check now and show the sheet if one exists. */
    fun checkNowAndShow() {
        when (val s = _state.value) {
            is UpdateState.Available, is UpdateState.Downloading, is UpdateState.ReadyToInstall -> showSheet()
            is UpdateState.Failed -> if (s.release != null) showSheet() else recheck()
            else -> recheck()
        }
    }

    private fun recheck() {
        scope.launch {
            check()
            if (_state.value is UpdateState.Available) showSheet()
        }
    }

    suspend fun check() {
        val s = _state.value
        if (s is UpdateState.Checking || s is UpdateState.Downloading || s is UpdateState.ReadyToInstall) return
        _state.value = UpdateState.Checking
        _state.value = try {
            val latest = fetchLatest()
            if (latest != null && isNewer(latest.version, currentVersion)) UpdateState.Available(latest)
            else UpdateState.UpToDate
        } catch (e: Exception) {
            UpdateState.Failed("Couldn't reach GitHub. Check your connection and try again.")
        }
    }

    fun download(release: AppRelease) {
        if (download?.isActive == true) return
        download = scope.launch {
            _state.value = UpdateState.Downloading(release, 0f)
            _state.value = try {
                UpdateState.ReadyToInstall(release, fetchApk(release))
            } catch (e: Exception) {
                UpdateState.Failed("The download didn't finish. Try again.", release)
            }
        }
    }

    /**
     * Opens the system installer. On Android 8+, if MediTrack isn't yet allowed to install apps,
     * opens that setting instead and returns false; the user comes back and taps Install again.
     */
    fun install(activity: Context, file: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            activity.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return false
        }
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        } else {
            Uri.fromFile(file)
        }
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(intent)
        return true
    }

    private suspend fun fetchLatest(): AppRelease? = withContext(Dispatchers.IO) {
        val conn = open("https://api.github.com/repos/$REPO/releases/latest")
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (conn.responseCode == 404) return@withContext null // no releases yet
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets") ?: return@withContext null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                    return@withContext AppRelease(
                        version = json.optString("tag_name").removePrefix("v").removePrefix("V"),
                        notes = json.optString("body").trim(),
                        apkUrl = a.getString("browser_download_url"),
                        sizeBytes = a.optLong("size"),
                    )
                }
            }
            null
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun fetchApk(release: AppRelease): File = withContext(Dispatchers.IO) {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // only ever keep the newest download
        val target = File(dir, "MediTrack-${release.version}.apk")
        val part = File(dir, target.name + ".part")
        val conn = open(release.apkUrl)
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong().takeIf { it > 0 } ?: release.sizeBytes
            var read = 0L
            var lastReported = -1
            conn.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (isActive) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        read += n
                        if (total > 0) {
                            val pct = (read * 100 / total).toInt()
                            if (pct != lastReported) {
                                lastReported = pct
                                _state.value = UpdateState.Downloading(release, pct / 100f)
                            }
                        }
                    }
                }
            }
            if (release.sizeBytes > 0 && part.length() != release.sizeBytes) error("Incomplete download")
            if (!part.renameTo(target)) error("Couldn't save the update")
            target
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "MediTrack-Android/${BuildConfig.VERSION_NAME}")
        }

    private fun HttpURLConnection.contentLengthLong(): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) contentLengthLong else contentLength.toLong()

    companion object {
        const val REPO = "advik-srivastava/MediTrack"
        const val RELEASES_URL = "https://github.com/$REPO/releases"

        /** True when [candidate] is a higher dotted version than [current] ("1.10.0" > "1.9.2"). */
        fun isNewer(candidate: String, current: String): Boolean {
            fun parts(v: String) = v.trim().removePrefix("v").split('.', '-').map { it.toIntOrNull() ?: 0 }
            val a = parts(candidate)
            val b = parts(current)
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }
    }
}
