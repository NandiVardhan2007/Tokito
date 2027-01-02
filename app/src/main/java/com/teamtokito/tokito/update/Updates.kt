package com.teamtokito.tokito.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import com.teamtokito.tokito.BuildConfig
import com.teamtokito.tokito.R
import com.teamtokito.tokito.models.DownloadWorker
import com.teamtokito.tokito.models.RemoteFile
import com.teamtokito.tokito.models.Refused
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A newer Tokito: its version, what changed, and the APK. */
data class Release(val version: String, val changes: List<String>, val apk: RemoteFile)

sealed interface UpdateState {
    data object Unknown : UpdateState
    data object Checking : UpdateState
    data object Latest : UpdateState
    data class Available(val release: Release, @StringRes val problem: Int? = null) : UpdateState
    data class Loading(val release: Release, val share: Float) : UpdateState
    data class Ready(val release: Release, @StringRes val problem: Int? = null) : UpdateState
    data object Unreachable : UpdateState

    /** The update on offer, in whatever stage. */
    val offer: Release? get() = when (this) {
        is Available -> release
        is Loading -> release
        is Ready -> release
        else -> null
    }
}

/**
 * Updates from the project's GitHub releases. Looks once a day when the app opens; downloads only when asked, checks the file
 * against the SHA-256 GitHub gives for it, and hands it to Android, which asks the person and refuses any other signing key.
 */
object Updates {
    private const val FEED = "https://api.github.com/repos/NandiVardhan2007/Tokito/releases/latest"
    private const val FILES = "https://github.com/NandiVardhan2007/Tokito/releases/download/"
    private const val DAY = 24 * 3_600_000L
    private const val CHECKED_AT = "update_checked_at"
    private const val FOUND = "update_found"
    private const val AUTO = "update_auto"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Unknown)
    val state: StateFlow<UpdateState> = _state
    private var job: Job? = null

    private fun prefs(context: Context) = context.getSharedPreferences("tokito_prefs", Context.MODE_PRIVATE)
    fun isAutomatic(context: Context) = prefs(context).getBoolean(AUTO, true)
    fun setAutomatic(context: Context, on: Boolean) = prefs(context).edit().putBoolean(AUTO, on).apply()

    /** On opening the app: shows what an earlier look found, and looks again after a day. */
    fun onOpen(context: Context) {
        val app = context.applicationContext
        if (_state.value != UpdateState.Unknown && _state.value != UpdateState.Latest) return // the process can live for days
        scope.launch {
            val found = prefs(app).getString(FOUND, null)?.let(::parse)?.takeIf { isNewer(it.version, BuildConfig.VERSION_NAME) }
            if (found != null) offer(app, found) else folder(app).deleteRecursively() // an installed or outdated APK
            if (isAutomatic(app) && System.currentTimeMillis() - prefs(app).getLong(CHECKED_AT, 0) > DAY) look(app, quietly = true)
        }
    }

    fun check(context: Context) {
        if (job?.isActive == true) return
        job = scope.launch { look(context.applicationContext, quietly = false) }
    }

    private fun look(app: Context, quietly: Boolean) {
        val before = _state.value
        if (!quietly) _state.value = UpdateState.Checking
        try {
            val connection = URL(FEED).openConnection() as HttpURLConnection
            val body = try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 15_000
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                if (connection.responseCode != 200) throw IOException("GitHub answered ${connection.responseCode}")
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally { connection.disconnect() }
            val release = parse(body) ?: throw IOException("unexpected release data")
            val newer = isNewer(release.version, BuildConfig.VERSION_NAME)
            prefs(app).edit().putLong(CHECKED_AT, System.currentTimeMillis()).putString(FOUND, if (newer) body else null).apply()
            if (newer) offer(app, release) else _state.value = UpdateState.Latest
        } catch (e: Exception) {
            Log.w("Updates", "Could not look for updates: ${e.message}")
            _state.value = if (quietly || before.offer != null) before else UpdateState.Unreachable
        }
    }

    private fun offer(app: Context, release: Release) {
        _state.value = if (file(app, release).length() == release.apk.bytes) UpdateState.Ready(release) else UpdateState.Available(release)
    }

    /** shortcut: stops when Android ends the app; the next tap continues from the part already here. WorkManager if APKs grow. */
    fun download(context: Context) {
        val app = context.applicationContext
        val release = _state.value.offer ?: return
        if (job?.isActive == true) return
        _state.value = UpdateState.Loading(release, 0f)
        job = scope.launch {
            _state.value = try {
                folder(app).mkdirs()
                folder(app).listFiles { f -> !f.name.startsWith(release.apk.name) }?.forEach { it.delete() }
                DownloadWorker.fetchFile(release.apk, file(app, release), stopped = { !isActive }) { done -> _state.value = UpdateState.Loading(release, done.toFloat() / release.apk.bytes) }
                UpdateState.Ready(release)
            } catch (e: Refused) {
                UpdateState.Available(release, e.reason)
            } catch (e: IOException) {
                UpdateState.Available(release, if (isActive) R.string.up_interrupted else null)
            }
        }
    }

    fun cancel() { job?.cancel() }

    /** Asks Android to install the checked APK. The first time, Android wants the person to allow Tokito to do so. */
    fun install(context: Context) {
        val app = context.applicationContext
        val release = (_state.value as? UpdateState.Ready)?.release ?: return
        if (!app.packageManager.canRequestPackageInstalls()) {
            _state.value = UpdateState.Ready(release, R.string.up_allow)
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        scope.launch {
            try {
                val apk = file(app, release)
                val installer = app.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(app.packageName)
                    setSize(apk.length())
                }
                val id = installer.createSession(params)
                runCatching { installer.openSession(id).use { session ->
                    session.openWrite("tokito", 0, apk.length()).use { out -> apk.inputStream().use { it.copyTo(out, 1 shl 16) }; session.fsync(out) }
                    val answer = PendingIntent.getBroadcast(
                        app, id, Intent(app, UpdateReceiver::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                    )
                    session.commit(answer.intentSender)
                } }.onFailure { runCatching { installer.abandonSession(id) }; throw it }
            } catch (e: Exception) {
                Log.w("Updates", "Could not hand over the update", e)
                failed()
            }
        }
    }

    internal fun failed() { _state.value.offer?.let { _state.value = UpdateState.Ready(it, R.string.up_not_installed) } }

    private fun folder(app: Context) = File(app.cacheDir, "updates")
    private fun file(app: Context, release: Release) = File(folder(app), release.apk.name)

    /** Null unless it is a finished release with an APK from this project and a SHA-256 to check it by. */
    internal fun parse(json: String): Release? = runCatching {
        val o = JSONObject(json)
        val version = o.getString("tag_name").removePrefix("v")
        if (o.optBoolean("draft") || o.optBoolean("prerelease") || numbers(version) == null) return null
        val assets = o.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.first { it.getString("name") == "tokito-v$version.apk" }
        val url = apk.getString("browser_download_url")
        val sha = Regex("sha256:([0-9a-f]{64})").matchEntire(apk.getString("digest"))!!.groupValues[1]
        val bytes = apk.getLong("size")
        if (!url.startsWith(FILES) || bytes !in 1..500_000_000L) return null
        // The first sentence of each list item in the release notes, without Markdown: the card shares the page with the day's tasks.
        val changes = o.optString("body").lines().map { it.trim() }.filter { it.startsWith("- ") }
            .map { it.drop(2).replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1").replace("**", "").replace("`", "").substringBefore(". ").trimEnd('.') }.take(4)
        Release(version, changes, RemoteFile("tokito-$version.apk", url, bytes, sha))
    }.getOrNull()

    private fun numbers(version: String): List<Int>? = version.split(".").map { it.toIntOrNull() ?: return null }.takeIf { it.size == 3 }

    internal fun isNewer(offered: String, installed: String): Boolean {
        val a = numbers(offered) ?: return false
        val b = numbers(installed.substringBefore('-')) ?: return false
        return a.zip(b).firstOrNull { (x, y) -> x != y }?.let { (x, y) -> x > y } ?: false
    }
}

/** Android's answers while installing: its own question to the person, or that it did not work. After success the app restarts. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val ask = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return Updates.failed()
                runCatching { context.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { Updates.failed() }
            }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> Unit // the person said no: the offer stays
            else -> Updates.failed()
        }
    }
}
