package com.zpic.launcher.system

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.Update
import com.zpic.launcher.data.Updates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** Where an update stands, for the screen to show. */
sealed interface UpdateState {
    /** Nothing checked yet. */
    data object Idle : UpdateState
    data object Checking : UpdateState
    /** Nothing newer, as of [at] (wall clock, ms). */
    data class UpToDate(val at: Long) : UpdateState
    /** Found; [note] says why an earlier attempt to install it stopped, if it did. */
    data class Available(val update: Update, val note: String? = null) : UpdateState
    data class Downloading(val update: Update, val progress: Float) : UpdateState
    /** Downloaded; Android needs the person to let Zpic install apps first. */
    data class NeedsPermission(val update: Update) : UpdateState
    /** Handed to Android's installer; [confirm] is its "Update this app?" screen, waiting to be shown. */
    data class Installing(val update: Update, val confirm: Intent? = null) : UpdateState
    /** Signed with another key than this copy of Zpic, so Android won't install it over it. */
    data class SignedDifferently(val update: Update) : UpdateState
    data class Failed(val message: String, val update: Update?) : UpdateState
}

/**
 * Checks GitHub for a newer Zpic, downloads it, checks it, and asks Android to install it. The update itself is
 * installed by Android's own installer, which shows what's changing and asks first.
 */
class Updater(
    private val context: Context, private val scope: CoroutineScope, private val settings: () -> Settings,
    /** Saves a choice of betas, for one only implied so far by having a beta installed. */
    private val keepBetas: () -> Unit = {},
) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val info: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)

    /** The version running now, such as "1.8.0-beta.5". */
    val installed: String = info.versionName ?: "0"
    private val installedCode = info.longVersionCode

    private val _state = MutableStateFlow(restore())
    val state: StateFlow<UpdateState> = _state
    private var job: Job? = null

    /** Whether test versions are offered: as chosen, else what's installed now (a beta keeps getting betas). */
    fun betas(s: Settings = settings()) = s.betaUpdates ?: Updates.isBeta(installed)

    /** Looks for a newer version now. A [manual] check reports a failure; an automatic one stays quiet about it. */
    fun check(manual: Boolean = true) {
        if (job?.isActive == true) return
        // Mid-install (waiting for "allow installs" or Android's confirm screen) a check would orphan the downloaded file.
        if (_state.value is UpdateState.NeedsPermission || _state.value is UpdateState.Installing) return
        val before = _state.value
        if (manual) _state.value = UpdateState.Checking
        job = scope.launch {
            val found = runCatching { withContext(Dispatchers.IO) { Updates.pick(Updates.fetchReleases(), installed, betas()) } }
            found.onSuccess { update ->
                val now = System.currentTimeMillis()
                prefs.edit {
                    putLong(CHECKED, now)
                    if (update == null) remove(FOUND) else putString(FOUND, json.encodeToString(Update.serializer(), update))
                }
                _state.value = if (update == null) UpdateState.UpToDate(now) else UpdateState.Available(update)
            }.onFailure {
                _state.value = if (manual) UpdateState.Failed("Couldn't reach GitHub. Check your connection and try again.", null) else before
            }
        }
    }

    /** Checks once a day, if allowed, when nothing else is under way. */
    fun checkIfDue() {
        if (!settings().autoUpdateCheck) return
        val s = _state.value
        if (s !is UpdateState.Idle && s !is UpdateState.UpToDate && s !is UpdateState.Available) return
        if (System.currentTimeMillis() - prefs.getLong(CHECKED, 0) < DAY_MS) return
        check(manual = false)
    }

    /** Downloads [update] (unless already here), checks it, and hands it to Android's installer. */
    fun install(update: Update) {
        if (job?.isActive == true) return
        // Someone on a beta who never touched the switch gets betas because of what's installed. Moving to a stable
        // version would quietly end that, so the choice is kept as it stands.
        if (settings().betaUpdates == null && betas()) keepBetas()
        job = scope.launch {
            val file = fileFor(update)
            if (!file.exists()) {
                _state.value = UpdateState.Downloading(update, 0f)
                val ctx = coroutineContext
                val got = runCatching {
                    withContext(Dispatchers.IO) {
                        file.parentFile?.mkdirs()
                        Updates.download(update, file) { p -> ctx.ensureActive(); _state.value = UpdateState.Downloading(update, p) }
                    }
                }
                got.exceptionOrNull()?.let { e ->
                    if (e is kotlinx.coroutines.CancellationException) { _state.value = UpdateState.Available(update); throw e }
                    _state.value = UpdateState.Failed(
                        if (e is Updates.BadDownload) "${e.message}. Nothing was installed; try again." else "The download stopped. Check your connection and try again.",
                        update,
                    )
                    return@launch
                }
            }
            when (val problem = withContext(Dispatchers.IO) { inspect(file) }) {
                null -> {}
                SIGNED_DIFFERENTLY -> { _state.value = UpdateState.SignedDifferently(update); return@launch }
                else -> { file.delete(); _state.value = UpdateState.Failed(problem, update); return@launch }
            }
            if (!context.packageManager.canRequestPackageInstalls()) { _state.value = UpdateState.NeedsPermission(update); return@launch }
            _state.value = UpdateState.Installing(update)
            runCatching { withContext(Dispatchers.IO) { commit(file) } }.onFailure {
                _state.value = UpdateState.Failed("Android couldn't start the update. Try again, or install it from the release page.", update)
            }
        }
    }

    /** Stops a download under way. */
    fun cancel() { job?.cancel() }

    /** Back on the screen: carries on once the person has allowed Zpic to install apps. */
    fun resumed() {
        val s = _state.value
        if (s is UpdateState.NeedsPermission && context.packageManager.canRequestPackageInstalls()) install(s.update)
        else checkIfDue()
    }

    /** The installer's last confirmation screen, kept so it can be opened again if it was left without an answer. */
    private var lastConfirm: Intent? = null

    /** The installer's confirmation screen was shown; it answers through [UpdateReceiver]. */
    fun confirmShown() {
        val s = _state.value
        if (s is UpdateState.Installing) { lastConfirm = s.confirm ?: lastConfirm; _state.value = s.copy(confirm = null) }
    }

    /**
     * Opens Android's confirmation again. Left with Home rather than answered, it never reports back, and the update
     * would wait for good.
     */
    fun reopenConfirm() {
        val s = _state.value as? UpdateState.Installing ?: return
        lastConfirm?.let { _state.value = s.copy(confirm = it) }
    }

    /** Gives up an install that was never confirmed: its session is abandoned and the update is on offer again. */
    fun giveUp() {
        val s = _state.value as? UpdateState.Installing ?: return
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        lastConfirm = null
        _state.value = UpdateState.Available(s.update)
    }

    /** What Android's installer said. */
    internal fun onStatus(status: Int, message: String?, confirm: Intent?) {
        val update = (_state.value as? UpdateState.Installing)?.update ?: found() ?: return
        _state.value = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> UpdateState.Installing(update, confirm)
            PackageInstaller.STATUS_SUCCESS -> { forget(); UpdateState.UpToDate(System.currentTimeMillis()) }
            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateState.Available(update, "Update cancelled. It's downloaded, so installing it now is quick.")
            PackageInstaller.STATUS_FAILURE_STORAGE -> UpdateState.Failed("Not enough storage to install the update. Free some space and try again.", update)
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                if (message?.contains("signature", ignoreCase = true) == true || status == PackageInstaller.STATUS_FAILURE_CONFLICT) UpdateState.SignedDifferently(update)
                else UpdateState.Failed("This phone can't run that version.", update)
            else -> UpdateState.Failed("Android couldn't install the update${message?.let { " ($it)" } ?: ""}.", update)
        }
    }

    private fun fileFor(update: Update) = File(File(context.cacheDir, "updates"), "zpic-${update.version.filter { it.isLetterOrDigit() || it in ".-" }}.apk")

    private fun found(): Update? = prefs.getString(FOUND, null)?.let { runCatching { json.decodeFromString(Update.serializer(), it) }.getOrNull() }

    private fun forget() = prefs.edit { remove(FOUND) }

    private fun restore(): UpdateState {
        // Downloads for versions no longer ahead of this one (installed since, or older) aren't needed.
        File(context.cacheDir, "updates").listFiles()?.forEach { f ->
            val v = f.name.removePrefix("zpic-").removeSuffix(".apk").removeSuffix(".part")
            if (Updates.compare(v, installed) <= 0) f.delete()
        }
        val update = found()?.takeIf { Updates.compare(it.version, installed) > 0 }
        if (update != null) return UpdateState.Available(update)
        forget()
        val at = prefs.getLong(CHECKED, 0)
        return if (at > 0) UpdateState.UpToDate(at) else UpdateState.Idle
    }

    /** Null when [file] is a newer Zpic that installs over this one; otherwise what's wrong with it. */
    private fun inspect(file: File): String? {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val apk = (if (Build.VERSION.SDK_INT >= 33) pm.getPackageArchiveInfo(file.path, PackageManager.PackageInfoFlags.of(flags.toLong()))
        else @Suppress("DEPRECATION") pm.getPackageArchiveInfo(file.path, flags))
            ?: return "The download isn't an app Android can read."
        if (apk.packageName != context.packageName) return "The download isn't Zpic."
        if (apk.longVersionCode <= installedCode) return "The download isn't newer than the version you have."
        val signing = apk.signingInfo ?: return null
        val certs = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        // Android checks this too; finding out here explains it instead of failing with a code.
        if (certs.isNullOrEmpty()) return null
        val same = certs.any { pm.hasSigningCertificate(context.packageName, it.toByteArray(), PackageManager.CERT_INPUT_RAW_X509) }
        return if (same) null else SIGNED_DIFFERENTLY
    }

    private fun commit(file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            // Where Android allows it (Zpic installed itself last time), the update needs no extra tap.
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("zpic.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, UpdateReceiver::class.java).setPackage(context.packageName)
            // Mutable: the installer adds its status and confirmation screen to this intent.
            val pending = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            session.commit(pending.intentSender)
        }
    }

    private companion object {
        const val CHECKED = "checkedAt"
        const val FOUND = "found"
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val SIGNED_DIFFERENTLY = "signed differently"
    }
}

/** Hears back from Android's installer. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
        (context.applicationContext as ZpicApp).updater.onStatus(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE), confirm)
    }
}
