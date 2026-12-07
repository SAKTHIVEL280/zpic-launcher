package com.zpic.launcher.system

import androidx.core.net.toUri
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Activity
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import android.widget.Toast
import com.zpic.launcher.data.AppEntry

object SystemActions {
    @SuppressLint("WrongConstant")
    fun expandNotifications(context: Context) {
        runCatching {
            val service = context.getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(service)
        }
    }

    /** Opens the quick settings tiles straight away, not the notifications first. */
    @SuppressLint("WrongConstant")
    fun expandQuickSettings(context: Context) {
        runCatching {
            val service = context.getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager").getMethod("expandSettingsPanel").invoke(service)
        }.onFailure { expandNotifications(context) }
    }

    /** These two go through the same service as locking. False when it hasn't been allowed yet. */
    fun recents(): Boolean = LockService.act(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS)
    fun screenshot(): Boolean = LockService.act(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)

    /** Returns false when the accessibility service hasn't been enabled yet. */
    fun lockScreen(): Boolean = LockService.lock()

    fun isDefaultHome(context: Context) =
        context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    /** When Android's "Set as default" question was last shown; checked when the screen comes back. */
    private var homeAskedAt = 0L

    /**
     * Asks Android to make Zpic the home app. Where Android won't show that question (the phone's maker blocks it, or
     * it was refused with "Don't ask again"), its own default-apps page is opened instead, so the tap never does nothing.
     */
    fun requestDefaultHome(activity: Activity) {
        val roles = activity.getSystemService(RoleManager::class.java)
        val asked = roles.isRoleAvailable(RoleManager.ROLE_HOME) &&
            runCatching { activity.startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), 1) }.isSuccess
        if (asked) homeAskedAt = android.os.SystemClock.uptimeMillis() else openHomeSettings(activity)
    }

    /** Back on screen after asking: an answer faster than anyone can tap means no question was shown. */
    fun afterHomeRequest(activity: Activity) {
        val at = homeAskedAt
        homeAskedAt = 0L
        if (at != 0L && android.os.SystemClock.uptimeMillis() - at < 700 && !isDefaultHome(activity)) openHomeSettings(activity)
    }

    private fun openHomeSettings(context: Context) {
        if (!start(context, Intent(Settings.ACTION_HOME_SETTINGS))) start(context, Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    }

    fun isLockServiceOn(context: Context): Boolean =
        isListed(context, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, ComponentName(context, LockService::class.java))

    fun isDotsOn(context: Context): Boolean =
        isListed(context, "enabled_notification_listeners", ComponentName(context, DotsService::class.java))

    /**
     * Whether a component is in one of the system's colon-separated service lists. Entries may be written in
     * full or short form (pkg/.Class), so each is parsed and compared as a component, never as raw text.
     */
    private fun isListed(context: Context, key: String, component: ComponentName): Boolean =
        Settings.Secure.getString(context.contentResolver, key).orEmpty().split(':')
            .any { ComponentName.unflattenFromString(it.trim()) == component }

    fun openClock(context: Context) = start(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))

    fun openCalendar(context: Context) = start(
        context,
        Intent(Intent.ACTION_VIEW, "content://com.android.calendar/time/${System.currentTimeMillis()}".toUri()),
    )

    fun webSearch(context: Context, query: String) = start(
        context, Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", query),
    ) || start(context, Intent(Intent.ACTION_VIEW, ("https://www.google.com/search?q=" + Uri.encode(query)).toUri()))

    fun nextAlarm(context: Context): Long? =
        context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime

    fun uninstall(context: Context, app: AppEntry) = start(
        context,
        Intent(Intent.ACTION_DELETE, "package:${app.packageName}".toUri())
            .putExtra(Intent.EXTRA_USER, app.user),
    )

    fun start(context: Context, intent: Intent): Boolean = runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}
