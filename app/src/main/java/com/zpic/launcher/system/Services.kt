package com.zpic.launcher.system

import android.accessibilityservice.AccessibilityService
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Exists only to reach Android's global actions: locking (the one lock API that keeps fingerprint unlock working),
 * recent apps and a screenshot, each only when a gesture you chose asks for it.
 */
class LockService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: android.content.Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        private var instance: LockService? = null
        fun lock(): Boolean = act(GLOBAL_ACTION_LOCK_SCREEN)
        /** Any of Android's own global actions, as the gesture asked: recent apps, a screenshot. */
        fun act(action: Int): Boolean = instance?.performGlobalAction(action) == true
    }
}

/** One notification, kept so the shelf can show it without opening the notification panel. */
data class ShelfNote(
    val key: String, val title: String, val text: String, val time: Long, val action: android.app.PendingIntent?, val autoCancel: Boolean,
)

data class WaitingApp(val packageName: String, val count: Int, val latest: Long, val notes: List<ShelfNote> = emptyList(), val user: Int = android.os.Process.myUserHandle().hashCode()) {
    /** Which app this is for dots and the shelf: a work profile's copy of an app is a different app. */
    val dotKey: String get() = if (user == android.os.Process.myUserHandle().hashCode()) packageName else "$packageName@$user"
}

class DotsService : NotificationListenerService() {
    override fun onListenerConnected() { instance = this; publish() }
    override fun onNotificationPosted(sbn: StatusBarNotification?) = publish()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = publish()
    override fun onListenerDisconnected() { instance = null; state.value = emptyList() }

    private fun publish() {
        state.value = runCatching { activeNotifications.orEmpty() }.getOrDefault(emptyArray())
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
        return ShelfNote(sbn.key, title, text, sbn.postTime, sbn.notification.contentIntent, sbn.notification.flags and android.app.Notification.FLAG_AUTO_CANCEL != 0)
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
    }
}
