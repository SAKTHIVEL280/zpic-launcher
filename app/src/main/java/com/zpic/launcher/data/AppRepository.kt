package com.zpic.launcher.data

import androidx.core.net.toUri
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.Collator

data class AppEntry(
    val key: String,
    val systemLabel: String,
    val component: ComponentName,
    val user: UserHandle,
    val isWork: Boolean,
    val info: LauncherActivityInfo,
    val category: Int,
    val capability: AppGroup?,
) {
    val packageName: String get() = component.packageName

    /**
     * What the screens show of this app. The system's activity info is a new object on every read; the install
     * path changes with each update, which is what brings an updated icon through.
     */
    internal val signature get() = listOf(key, systemLabel, category, capability, isWork, installPath)

    /**
     * The group this app would be in on its own, worked out once per app: a few hundred keyword checks each, and the
     * smart groups and long-press menu asked for every app on every draw.
     */
    val autoGroup: AppGroup by lazy { classify(packageName, systemLabel, category, capability) }

    /** Which app this is for notification dots: a work profile's copy of an app has its own. */
    val dotKey: String get() = if (!isWork) packageName else "$packageName@${user.hashCode()}"

    /** Where this version of the app is installed; a new path on every update. */
    val installPath: String get() = info.applicationInfo.sourceDir.orEmpty()
}

class AppRepository(private val context: Context, private val scope: CoroutineScope) {
    val launcher = context.getSystemService(LauncherApps::class.java)!!
    private val users = context.getSystemService(UserManager::class.java)!!
    private val self = android.os.Process.myUserHandle()
    private val state = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = state
    private var job: Job? = null
    /**
     * Refreshes run one at a time. Reading the app list has no suspension point, so cancelling an older refresh
     * can't stop it: without this, one that started earlier could finish later and put back a stale list.
     */
    private val serial = Dispatchers.IO.limitedParallelism(1)

    /** Told when an app is uninstalled for good (not updated or paused): its package and the profile's serial number. */
    var onUninstalled: ((pkg: String, serial: Long) -> Unit)? = null
    /** A package installed or updated: an icon pack's new icons are read again (see IconEngine.packChanged). */
    var onUpdated: ((pkg: String) -> Unit)? = null

    /** Told each new list of apps, on a background thread. */
    var onListed: ((List<AppEntry>) -> Unit)? = null

    /**
     * True only when the app behind [key] is gone for good: its profile was deleted, or the package isn't installed
     * there. An app in a locked or paused profile, or one that's only disabled, isn't gone: it comes back.
     */
    fun isGone(key: String): Boolean {
        val serial = key.substringAfterLast('#', "").toLongOrNull() ?: return false
        val user = users.getUserForSerialNumber(serial) ?: return true
        if (!users.isUserUnlocked(user) || users.isQuietModeEnabled(user)) return false
        return runCatching { launcher.getApplicationInfo(key.substringBefore('/'), 0, user); false }
            .getOrElse { it is android.content.pm.PackageManager.NameNotFoundException }
    }

    init {
        launcher.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(p: String?, u: UserHandle?) {
                if (p != null && u != null) onUninstalled?.invoke(p, users.getSerialNumberForUser(u))
                refresh(soon = true)
            }
            override fun onPackageAdded(p: String?, u: UserHandle?) { p?.let { onUpdated?.invoke(it) }; refresh(soon = true) }
            override fun onPackageChanged(p: String?, u: UserHandle?) { p?.let { onUpdated?.invoke(it) }; refresh(soon = true) }
            override fun onPackagesAvailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = refresh(soon = true)
            override fun onPackagesUnavailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = refresh(soon = true)
        }, Handler(Looper.getMainLooper()))
        // A work profile added, removed, paused or resumed changes the list without any package callback.
        val profiles = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED); addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE); addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
        }
        androidx.core.content.ContextCompat.registerReceiver(context, object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) = refresh(soon = true)
        }, profiles, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh()
    }

    private fun readCapabilities(): Map<String, AppGroup> {
        val pm = context.packageManager
        val out = HashMap<String, AppGroup>()
        fun scheme(uri: String, group: AppGroup) = runCatching {
            pm.queryIntentActivities(Intent(Intent.ACTION_VIEW, uri.toUri()), PackageManager.MATCH_ALL).forEach { out.putIfAbsent(it.activityInfo.packageName, group) }
        }
        fun role(category: String, group: AppGroup) = runCatching {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), PackageManager.MATCH_ALL).forEach { out.putIfAbsent(it.activityInfo.packageName, group) }
        }
        scheme("upi://pay", AppGroup.Finance)
        role(Intent.CATEGORY_APP_EMAIL, AppGroup.Chat)
        role(Intent.CATEGORY_APP_MESSAGING, AppGroup.Chat)
        role(Intent.CATEGORY_APP_CONTACTS, AppGroup.Chat)
        role(Intent.CATEGORY_APP_MUSIC, AppGroup.Media)
        role(Intent.CATEGORY_APP_GALLERY, AppGroup.Photos)
        role(Intent.CATEGORY_APP_MAPS, AppGroup.Travel)
        role(Intent.CATEGORY_APP_MARKET, AppGroup.Shopping)
        role(Intent.CATEGORY_APP_CALENDAR, AppGroup.Work)
        role(Intent.CATEGORY_APP_CALCULATOR, AppGroup.Tools)
        role(Intent.CATEGORY_APP_FILES, AppGroup.Tools)
        // These two roles only exist from Android 13.
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            role(Intent.CATEGORY_APP_FITNESS, AppGroup.Health)
            role(Intent.CATEGORY_APP_WEATHER, AppGroup.News)
        }
        scheme("geo:0,0", AppGroup.Travel)
        return out
    }

    /** The language the list was last read in: labels come in it, so a new one means reading again. */
    @Volatile private var loadedFor: java.util.Locale? = null

    /**
     * Reads the list again only if it could be out of date: installs, removals and updates already arrive
     * through the system's callbacks, so coming back to home normally costs nothing.
     */
    fun refreshIfStale() {
        if (loadedFor != context.resources.configuration.locales[0]) refresh()
    }

    /**
     * [soon]: from a system callback. Those come in bursts (the store updating twenty apps, a profile coming back
     * with all its apps), and each used to read the whole list again and redraw home; a short wait first lets the
     * burst end, and only the last one reads.
     */
    fun refresh(soon: Boolean = false) {
        job?.cancel()
        job = scope.launch(serial) {
            if (soon) kotlinx.coroutines.delay(300)
            val collator = Collator.getInstance()
            val capabilities = readCapabilities()
            ensureActive()
            val list = launcher.profiles.flatMap { user ->
                val serial = users.getSerialNumberForUser(user)
                launcher.getActivityList(null, user).map { info ->
                    AppEntry(
                        key = "${info.componentName.flattenToShortString()}#$serial",
                        systemLabel = info.label.toString(),
                        component = info.componentName,
                        user = user,
                        isWork = user != self,
                        info = info,
                        category = info.applicationInfo.category,
                        capability = capabilities[info.componentName.packageName],
                    )
                }
            }.sortedWith(compareBy(collator) { it.systemLabel })
            // A newer refresh has been asked for: its list is the one that counts.
            ensureActive()
            loadedFor = context.resources.configuration.locales[0]
            // Unchanged, it isn't published: a new list redraws home and the app pages for nothing.
            if (list.map(AppEntry::signature) != state.value.map(AppEntry::signature)) { state.value = list; onListed?.invoke(list) }
        }
    }
}

/** An app as this user sees it: with their rename applied. */
fun AppEntry.label(s: Settings) = s.renamed[key] ?: systemLabel


/** The id of the group this app is in, by hand or on its own. */
fun AppEntry.groupId(s: Settings): String = groupOf(s, key, autoGroup)
