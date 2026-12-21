package com.zpic.launcher.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.rank
import com.zpic.launcher.data.searchSettings
import com.zpic.launcher.system.SystemActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun granted(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

private fun allShortcuts(context: Context): List<ShortcutInfo> = runCatching {
    val launcher = context.getSystemService(LauncherApps::class.java)
    if (!launcher.hasShortcutHostPermission()) return emptyList()
    val q = LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST)
    // Each profile on its own: a locked work profile throws, and must not hide the personal profile's shortcuts.
    launcher.profiles.flatMap { p -> runCatching { launcher.getShortcuts(q, p).orEmpty() }.getOrDefault(emptyList()) }.filter { it.isEnabled }
}.getOrDefault(emptyList())

private data class Contact(val name: String, val uri: Uri)

private fun contacts(context: Context, query: String): List<Contact> {
    if (!granted(context, Manifest.permission.READ_CONTACTS)) return emptyList()
    val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(query))
    return runCatching {
        context.contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { c ->
            buildList {
                while (c.moveToNext() && size < 3) add(Contact(c.getString(1).orEmpty(), Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, c.getLong(0).toString())))
            }
        }.orEmpty()
    }.getOrDefault(emptyList())
}

/** The next calendar event in the coming day, for the line under the clock. */
fun nextEvent(context: Context): String? {
    if (!granted(context, Manifest.permission.READ_CALENDAR)) return null
    val now = System.currentTimeMillis()
    val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
        android.content.ContentUris.appendId(it, now); android.content.ContentUris.appendId(it, now + 86_400_000L)
    }.build()
    return runCatching {
        context.contentResolver.query(uri, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN), "${CalendarContract.Instances.ALL_DAY}=0", null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
            if (!c.moveToFirst()) null
            // The phone's time format, so a 24-hour phone doesn't get "3:00 PM".
            else "${c.getString(0)} · ${android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(c.getLong(1)))}"
        }
    }.getOrNull()
}

@Composable
private fun ExtraRow(icon: ImageVector, title: String, hint: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = scheme.primary)
        Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(hint, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
    }
}

/**
 * Beyond apps: contacts if allowed, app shortcuts if chosen, and pages of the phone's Settings. Shortcuts are off
 * unless switched on (asked for on GitHub): they crowded the apps being searched for.
 */
/** Tells home something was opened from search that isn't an app, so coming back finds the app pages. */
val LocalOpenedFromSearch = androidx.compose.runtime.staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun SearchExtras(query: String, s: Settings) {
    val context = LocalContext.current
    val opened = LocalOpenedFromSearch.current
    val launcher = remember { context.getSystemService(LauncherApps::class.java) }
    // Read only once they're wanted: a query of every app's shortcuts is wasted work otherwise.
    val shortcuts by produceState(emptyList<ShortcutInfo>(), s.searchShortcuts) {
        value = if (s.searchShortcuts) withContext(Dispatchers.IO) { allShortcuts(context) } else emptyList()
    }
    val people by produceState(emptyList<Contact>(), query, s.searchContacts) {
        // The last results stay while the next are looked up: cleared on every keystroke, the rows blinked and the list jumped.
        if (!(s.searchContacts && query.length >= 2)) { value = emptyList(); return@produceState }
        delay(120); value = withContext(Dispatchers.IO) { contacts(context, query) }
    }
    people.forEach { p -> ExtraRow(Icons.Outlined.Person, p.name, "Contact") { if (runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, p.uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) opened() else SystemActions.start(context, Intent(Intent.ACTION_VIEW, p.uri)) } }
    // A shortcut opens its app straight away, so none for apps that are hidden, in a focus mode that's on, or that
    // pause before opening (by hand or past today's limit): those would slip past the hiding and the pause.
    val blocked = remember(s) {
        val v = com.zpic.launcher.data.AppVisibility.now(s)
        val day = com.zpic.launcher.data.LaunchGate.day()
        val overLimit = if (s.openNudge > 0) s.openCounts.keys.filter { com.zpic.launcher.data.LaunchGate.decide(s, it, day) is com.zpic.launcher.data.Gate.Pause } else emptyList()
        val keys = s.hidden + s.distracting + v.mode?.hidden.orEmpty() + overLimit
        keys.mapTo(HashSet()) { it.substringBefore('/') }
    }
    val matched = remember(shortcuts, query, blocked) { shortcuts.filter { it.`package` !in blocked && rank(query, (it.shortLabel ?: "").toString()) > 0 }.take(3) }
    matched.forEach { sc ->
        ExtraRow(Icons.Outlined.ArrowOutward, (sc.shortLabel ?: "").toString(), "Shortcut") { if (runCatching { launcher.startShortcut(sc, null, null) }.isSuccess) opened() }
    }
    // Zpic's own settings, opened at the very row, which flashes: every option is a search away.
    val mine = remember(query, s.searchZpicSettings) { if (s.searchZpicSettings && query.trim().length >= 3) com.zpic.launcher.ui.settings.searchSettings(query).take(3) else emptyList() }
    mine.forEach { e ->
        ExtraRow(Icons.Outlined.Tune, e.title, "Zpic · ${e.page}") {
            SystemActions.start(context, Intent(context, com.zpic.launcher.ui.settings.SettingsActivity::class.java)
                .putExtra(com.zpic.launcher.ui.settings.SettingsActivity.ROUTE, e.page).putExtra(com.zpic.launcher.ui.settings.SettingsActivity.ROW, e.row))
        }
    }
    // Not every phone has every settings page: say so, rather than a tap that does nothing.
    searchSettings(query).forEach { l -> ExtraRow(Icons.Outlined.Settings, l.title, "Settings") { if (SystemActions.start(context, Intent(l.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) opened() else SystemActions.toast(context, "That page isn't on this phone") } }
}
