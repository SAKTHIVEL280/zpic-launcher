package com.zpic.launcher.system

import android.accessibilityservice.AccessibilityService
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Exists to reach Android's global actions: locking (the one lock API that keeps fingerprint unlock working), recent
 * apps and a screenshot, each only when a gesture you chose asks for it; and, when it's switched on, to draw the
 * dynamic island over other apps (see IslandHost). It subscribes to no events and reads nothing on screen.
 */
class LockService : AccessibilityService() {
    private var islandHost: IslandHost? = null
    override fun onServiceConnected() { instance = this; islandHost = IslandHost(this).also { it.start() } }
    override fun onUnbind(intent: android.content.Intent?): Boolean { islandHost?.stop(); islandHost = null; instance = null; return super.onUnbind(intent) }
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) { super.onConfigurationChanged(newConfig); islandHost?.configChanged() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Only ever asked for while the island is on: which windows are showing, for the island to step aside.
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) islandHost?.windowsChanged(runCatching { windows }.getOrNull().orEmpty())
    }

    /** Hears about windows coming and going only while the island needs it; otherwise the service hears nothing. */
    internal fun watchWindows(on: Boolean) {
        val info = serviceInfo ?: return
        info.eventTypes = if (on) AccessibilityEvent.TYPE_WINDOWS_CHANGED else 0
        info.flags = if (on) info.flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            else info.flags and android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS.inv()
        runCatching { serviceInfo = info }
        if (on) islandHost?.windowsChanged(runCatching { windows }.getOrNull().orEmpty())
    }
    override fun onInterrupt() = Unit

    companion object {
        private var instance: LockService? = null
        fun lock(): Boolean = act(GLOBAL_ACTION_LOCK_SCREEN)
        /** Any of Android's own global actions, as the gesture asked: recent apps, a screenshot. */
        fun act(action: Int): Boolean = instance?.performGlobalAction(action) == true
        /** Whether the service is running, so the island can draw. */
        val running: Boolean get() = instance != null
        /** Shows a sample on the island ([kind]: note, music, timer or charge), to try it. False when the service isn't running. */
        fun islandDemo(kind: String = "note"): Boolean = instance?.islandHost?.let { it.demo(kind); true } ?: false
    }
}

/** One notification, kept so the shelf can show it without opening the notification panel. */
data class ShelfNote(
    val key: String, val title: String, val text: String, val time: Long, val action: android.app.PendingIntent?, val autoCancel: Boolean,
    /** Made to be heard: a quiet (silent or minimised) notification doesn't pop up on the island. */
    val loud: Boolean = true,
)

/**
 * Something going on that an app keeps up to date in an ongoing notification: a call, a timer or stopwatch, directions,
 * a download. The island shows it live, as the system's own status chips do.
 */
data class LiveNote(
    val key: String, val pkg: String, val kind: Kind, val title: String, val text: String,
    /** The chronometer's base (wall-clock ms): counting up from it, or down to it when [countDown]. */
    val clock: Long? = null, val countDown: Boolean = false,
    val progress: Int = 0, val max: Int = 0, val indeterminate: Boolean = false,
    val action: android.app.PendingIntent? = null,
) {
    enum class Kind { Call, Timer, Navigation, Progress }
}

data class WaitingApp(val packageName: String, val count: Int, val latest: Long, val notes: List<ShelfNote> = emptyList(), val user: Int = android.os.Process.myUserHandle().hashCode()) {
    /** Which app this is for dots and the shelf: a work profile's copy of an app is a different app. */
    val dotKey: String get() = if (user == android.os.Process.myUserHandle().hashCode()) packageName else "$packageName@$user"
}

class DotsService : NotificationListenerService() {
    override fun onListenerConnected() { instance = this; publish(); linked.value = true }
    // Coalesced: a chat flood or a download posting many times a second rebuilt every notification each time, on the main
    // thread. Now a burst becomes one update a moment after it.
    override fun onNotificationPosted(sbn: StatusBarNotification?) = soon()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = soon()
    // A channel made silent (or loud) shows on the island's next notification, not only once that app posts again.
    override fun onNotificationRankingUpdate(rankingMap: NotificationListenerService.RankingMap?) = soon()

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val publishSoon = Runnable { publish() }
    private fun soon() { handler.removeCallbacks(publishSoon); handler.postDelayed(publishSoon, 120) }
    // Live activities go too: a call or timer left on the island after notification access was taken away kept showing.
    override fun onListenerDisconnected() { handler.removeCallbacks(publishSoon); linked.value = false; instance = null; state.value = emptyList(); live.value = emptyList() }

    private fun publish() {
        val all = runCatching { activeNotifications.orEmpty() }.getOrDefault(emptyArray())
        live.value = all.mapNotNull(::liveOf).sortedBy { it.kind.ordinal }
        state.value = all
            .filter { it.isClearable && !it.isOngoing && it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY == 0 }
            .groupBy { it.packageName to it.user.hashCode() }
            .map { (k, list) -> WaitingApp(k.first, list.size, list.maxOf { it.postTime }, list.sortedByDescending { it.postTime }.map(::note), k.second) }
            .sortedByDescending { it.latest }
    }

    private fun note(sbn: StatusBarNotification): ShelfNote {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
        // The whole of it, for the shelf to unfold: a chat's recent messages, an inbox's lines, or the long text, before
        // the one-line summary the panel shows folded.
        val chat = runCatching { androidx.core.app.NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(sbn.notification) }.getOrNull()
        val messages = chat?.messages?.takeLast(12)?.mapNotNull { m ->
            val body = m.text?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            // Who said it, only where several people talk: in a one-to-one chat the title already says.
            val who = m.person?.name?.toString()?.takeIf { chat.isGroupConversation && it.isNotBlank() }
            if (who != null) "$who: $body" else body
        }?.takeIf { it.isNotEmpty() }?.joinToString("\n")
        val lines = extras.getCharSequenceArray(android.app.Notification.EXTRA_TEXT_LINES)?.map { it.toString() }?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }?.joinToString("\n")
        val text = messages ?: lines ?: (extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(android.app.Notification.EXTRA_TEXT))?.toString().orEmpty()
        val ranking = android.service.notification.NotificationListenerService.Ranking()
        val loud = runCatching { currentRanking.getRanking(sbn.key, ranking) && ranking.importance >= android.app.NotificationManager.IMPORTANCE_DEFAULT }.getOrDefault(true)
        return ShelfNote(sbn.key, title, text, sbn.postTime, sbn.notification.contentIntent, sbn.notification.flags and android.app.Notification.FLAG_AUTO_CANCEL != 0, loud)
    }

    /** An ongoing notification worth showing live: a call, a running clock, directions or something in progress. Media is the music's. */
    private fun liveOf(sbn: StatusBarNotification): LiveNote? {
        val n = sbn.notification
        if (!sbn.isOngoing || n.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0) return null
        val extras = n.extras
        if (extras.getString(android.app.Notification.EXTRA_TEMPLATE)?.contains("MediaStyle") == true) return null
        val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty()
        val chrono = extras.getBoolean(android.app.Notification.EXTRA_SHOW_CHRONOMETER)
        val down = extras.getBoolean(android.app.Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        val max = extras.getInt(android.app.Notification.EXTRA_PROGRESS_MAX)
        val indeterminate = extras.getBoolean(android.app.Notification.EXTRA_PROGRESS_INDETERMINATE)
        val kind = when {
            n.category == android.app.Notification.CATEGORY_CALL -> LiveNote.Kind.Call
            chrono || n.category == android.app.Notification.CATEGORY_STOPWATCH || n.category == "stopwatch" -> LiveNote.Kind.Timer
            n.category == android.app.Notification.CATEGORY_NAVIGATION -> LiveNote.Kind.Navigation
            max > 0 || indeterminate -> LiveNote.Kind.Progress
            else -> return null
        }
        return LiveNote(
            sbn.key, sbn.packageName, kind, title, text, clock = if (chrono || kind == LiveNote.Kind.Call) n.`when`.takeIf { it > 0 } else null, countDown = down,
            progress = extras.getInt(android.app.Notification.EXTRA_PROGRESS), max = max, indeterminate = indeterminate, action = n.contentIntent,
        )
    }

    companion object {
        private var instance: DotsService? = null

        /** Opens a notification the way tapping it in the panel would. Returns false if there was nothing to open. */
        fun open(context: android.content.Context, note: ShelfNote): Boolean {
            val action = note.action ?: return false
            val sent = runCatching {
                val options = android.app.ActivityOptions.makeBasic()
                // The shelf is on screen when tapped, so the app may start its activity with our foreground standing.
                if (android.os.Build.VERSION.SDK_INT >= 36) options.setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS)
                else if (android.os.Build.VERSION.SDK_INT >= 34) @Suppress("DEPRECATION") options.setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                action.send(context, 0, null, null, null, null, options.toBundle())
            }.isSuccess
            if (sent && note.autoCancel) dismiss(note.key)
            return sent
        }

        /** Clears one notification, as swiping it away in the panel would. */
        fun dismiss(key: String) { runCatching { instance?.cancelNotification(key) } }

        private val state = MutableStateFlow<List<WaitingApp>>(emptyList())
        val waiting: StateFlow<List<WaitingApp>> = state
        private val linked = MutableStateFlow(false)
        /**
         * Connected to the system's notifications, with [waiting] holding everything already there. Turns true only after
         * that first full list, so a reconnect's list isn't mistaken for a pile of new notifications.
         */
        val connected: StateFlow<Boolean> = linked
        private val live = MutableStateFlow<List<LiveNote>>(emptyList())
        /** What's going on live, most pressing first: calls, then clocks, directions, progress. */
        val ongoing: StateFlow<List<LiveNote>> = live
    }
}
