package com.zpic.launcher.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zpic.launcher.ZpicApp
import com.zpic.launcher.data.AppEntry
import com.zpic.launcher.data.DrawerFolder
import com.zpic.launcher.data.hideApps
import com.zpic.launcher.data.newId
import com.zpic.launcher.data.IconOverride
import com.zpic.launcher.data.AppGroup
import com.zpic.launcher.data.createGroup
import com.zpic.launcher.data.customGroupId
import com.zpic.launcher.data.groupId
import com.zpic.launcher.data.groupTitle
import com.zpic.launcher.data.GroupApp
import com.zpic.launcher.data.shownGroup
import com.zpic.launcher.data.shownOn
import com.zpic.launcher.data.moveToGroup
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.SettingsRepo
import com.zpic.launcher.data.label
import com.zpic.launcher.system.SystemActions

private fun IconOverride.title() = when (this) {
    IconOverride.Auto -> "Automatic"
    IconOverride.Glyph -> "Logo in theme colour"
    IconOverride.Monogram -> "Letter"
    IconOverride.Original -> "Original colours"
    IconOverride.Custom -> "Picture from gallery"
}

private fun shortcuts(context: Context, app: AppEntry): List<ShortcutInfo> {
    val launcher = context.getSystemService(LauncherApps::class.java)
    if (!launcher.hasShortcutHostPermission()) return emptyList()
    val query = LauncherApps.ShortcutQuery().setPackage(app.packageName).setQueryFlags(
        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
    )
    return runCatching { launcher.getShortcuts(query, app.user).orEmpty().filter { it.isEnabled }.take(4) }.getOrDefault(emptyList())
}

@Composable
fun AppMenu(app: AppEntry, settings: Settings, repo: SettingsRepo, onPlace: ((AppEntry) -> Unit)? = null, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var renaming by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf(false) }
    var foldering by remember { mutableStateOf(false) }
    var doubling by remember { mutableStateOf(false) }
    val allApps by (context.applicationContext as ZpicApp).apps.apps.collectAsState()
    // A system call per app, so it's read off the main thread and the menu opens at once.
    // The group as the groups page shows it, so a lone app folded into Other is named Other here too.
    // From the apps the pages show (as the pages count them), so the menu names the group the app is under there.
    val shownGroupId = remember(allApps, settings.groupOverrides, settings.customGroups, settings.renamed, settings.hidden, settings.modes, settings.manualMode) {
        val visible = allApps.shownOn(com.zpic.launcher.data.AppVisibility.now(settings), com.zpic.launcher.data.Surface.AppPages) { it.key }
        shownGroup(visible.map { GroupApp(it.key, it.label(settings), it.autoGroup) }, settings, app.key) ?: app.groupId(settings)
    }
    val shortcutList by produceState(emptyList<ShortcutInfo>(), app) { value = withContext(Dispatchers.IO) { shortcuts(context, app) } }
    val done = onDismiss
    val colors = rememberIconColors(MaterialTheme.colorScheme.onSurface, settings)
    val engine = (context.applicationContext as ZpicApp).icons
    val scope = rememberCoroutineScope()
    val look = settings.iconOverrides[app.key] ?: IconOverride.Auto
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (engine.saveCustom(app.key, uri)) repo.update { it.copy(iconOverrides = it.iconOverrides + (app.key to IconOverride.Custom)) }
            else SystemActions.toast(context, "Couldn't use that picture")
        }
        styling = false; done()
    }
    ModalBottomSheet(onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app, settings, 40, colors)
                Text(app.label(settings), Modifier.padding(start = 16.dp), style = MaterialTheme.typography.titleLarge)
            }
            // A shortcut opens the app straight away, so an app that pauses before opening, or is past today's
            // limit, offers none: they would slip past the pause.
            val gated = com.zpic.launcher.data.LaunchGate.decide(settings, app.key, com.zpic.launcher.data.LaunchGate.day()) is com.zpic.launcher.data.Gate.Pause
            if (!gated) shortcutList.forEach { s ->
                Item(Icons.Outlined.ArrowOutward, (s.shortLabel ?: s.longLabel ?: "").toString()) {
                    runCatching { context.getSystemService(LauncherApps::class.java).startShortcut(s, null, null) }
                    done()
                }
            }
            if (shortcutList.isNotEmpty() && !gated) HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            val pinned = app.key in settings.favorites
            Item(Icons.Outlined.PushPin, if (pinned) "Remove from pinned list" else "Add to pinned list") {
                repo.update { it.copy(favorites = if (pinned) it.favorites - app.key else it.favorites + app.key) }
                done()
            }
            onPlace?.let { place -> Item(Icons.Outlined.Home, "Add to home screen") { place(app); done() } }
            // The saved dock is kept while the dock is switched off, so adding to it turns it back on with its apps.
            val docked = app.key in settings.dock
            if (docked || settings.dock.size < DOCK_MAX) Item(Icons.Outlined.ViewWeek, if (docked) "Remove from dock" else "Add to dock") {
                repo.update {
                    if (docked) it.copy(dock = it.dock - app.key, showDock = it.showDock && it.dock.size > 1)
                    else it.copy(dock = (it.dock - app.key + app.key).take(DOCK_MAX), showDock = true)
                }
                done()
            }
            Item(Icons.Outlined.DriveFileRenameOutline, "Rename") { renaming = true }
            // Custom pages show every app in its own place and no folder row, so there an app page folder would do nothing.
            if (settings.drawerMode != com.zpic.launcher.data.DrawerMode.Custom) Item(Icons.Outlined.CreateNewFolder, "Add to app page folder") { foldering = true }
            val second = settings.appDouble[app.key]?.let { k -> allApps.firstOrNull { it.key == k } }
            Item(Icons.Outlined.TouchApp, if (second != null) "Double-tap opens ${second.label(settings)}" else "Double-tap on home opens…") { doubling = true }
            Item(Icons.Outlined.AutoFixHigh, "Icon: ${look.title()}") { styling = true }
            val flagged = app.key in settings.distracting
            Item(Icons.Outlined.SelfImprovement, if (flagged) "Remove pause" else "Pause before opening") {
                repo.update { it.copy(distracting = if (flagged) it.distracting - app.key else it.distracting + app.key) }
                done()
            }
            Item(Icons.Outlined.FolderOpen, "Group: ${groupTitle(settings, shownGroupId) ?: "Other"}") { moving = true }
            Item(Icons.Outlined.VisibilityOff, "Hide") {
                repo.update { hideApps(it, setOf(app.key)) }
                // It disappears at once, from the dock and pinned list too, so say where it went and how to get it back.
                SystemActions.toast(context, "${app.label(settings)} hidden. Bring it back in Settings, Focus, Hidden apps")
                done()
            }
            Item(Icons.Outlined.Info, "App info") {
                // Refused for a paused work profile or an app that's just been removed; that mustn't crash the launcher.
                runCatching { context.getSystemService(LauncherApps::class.java).startAppDetailsActivity(app.component, app.user, null, null) }
                    .onFailure { SystemActions.toast(context, "Couldn't open app info") }
                done()
            }
            Item(Icons.Outlined.Delete, "Uninstall") { SystemActions.uninstall(context, app); done() }
        }
    }
    if (doubling) AppPickerSheet(
        "Double-tap ${app.label(settings)} opens", allApps, settings, { doubling = false },
        selected = settings.appDouble[app.key], exclude = app.key,
        noneLabel = "Nothing, just this app", onNone = { repo.update { it.copy(appDouble = it.appDouble - app.key) }; doubling = false; done() },
    ) { a -> repo.update { it.copy(appDouble = it.appDouble + (app.key to a.key)) }; doubling = false; done() }
    if (foldering) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { foldering = false },
            title = { Text("App page folder") },
            text = {
                Column {
                    settings.drawerFolders.forEach { f ->
                        Text(f.title, Modifier.fillMaxWidth().clickable {
                            repo.update { s -> s.copy(drawerFolders = s.drawerFolders.map { if (it.id == f.id) it.copy(apps = (it.apps + app.key).distinct()) else it.copy(apps = it.apps - app.key) }.filter { it.apps.isNotEmpty() }) }
                            foldering = false; done()
                        }.padding(vertical = 12.dp))
                    }
                    OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("New folder") })
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val t = name.trim()
                    if (t.isNotEmpty()) repo.update { s -> s.copy(drawerFolders = s.drawerFolders.map { it.copy(apps = it.apps - app.key) }.filter { it.apps.isNotEmpty() } + DrawerFolder(newId("d"), t, listOf(app.key))) }
                    foldering = false; done()
                }) { Text("Create") }
            },
            dismissButton = { TextButton({ foldering = false }) { Text("Cancel") } },
        )
    }
    if (styling) AlertDialog(
        onDismissRequest = { styling = false },
        title = { Text("This app's icon") },
        confirmButton = { TextButton({ styling = false }) { Text("Cancel") } },
        text = {
            Column {
                IconOverride.entries.forEach { o ->
                    Text(o.title() + if (o == IconOverride.Custom && look == IconOverride.Custom) " (change)" else "", Modifier.fillMaxWidth().clickable {
                        if (o == IconOverride.Custom) { pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)); return@clickable }
                        if (look == IconOverride.Custom) engine.deleteCustom(app.key)
                        repo.update { it.copy(iconOverrides = if (o == IconOverride.Auto) it.iconOverrides - app.key else it.iconOverrides + (app.key to o)) }
                        styling = false; done()
                    }.padding(vertical = 12.dp))
                }
            }
        },
    )
    if (moving) {
        var newName by remember { mutableStateOf("") }
        val current = shownGroupId
        val byHand = settings.groupOverrides[app.key] != null
        // Groups made by hand first, then the built-in ones; the one it's in now is marked.
        val choices = settings.customGroups.map { customGroupId(it) to it.name } + AppGroup.entries.map { it.name to it.title }
        AlertDialog(
            onDismissRequest = { moving = false },
            title = { Text("Move to group") },
            confirmButton = {
                TextButton({
                    val name = newName.trim()
                    if (name.isNotEmpty()) repo.update { s -> createGroup(s, name).let { (next, id) -> moveToGroup(next, listOf(app.key), id) } }
                    moving = false; done()
                }, enabled = newName.isNotBlank()) { Text("Create") }
            },
            dismissButton = { TextButton({ moving = false }) { Text("Cancel") } },
            text = {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                    if (byHand) GroupChoice("Automatic (${app.autoGroup.title})", false) {
                        repo.update { moveToGroup(it, listOf(app.key), null) }; moving = false; done()
                    }
                    choices.forEach { (id, title) ->
                        GroupChoice(title, id == current) { repo.update { moveToGroup(it, listOf(app.key), id) }; moving = false; done() }
                    }
                    OutlinedTextField(newName, { newName = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, label = { Text("Or make a new group") })
                }
            },
        )
    }
    if (renaming) {
        var text by remember { mutableStateOf(app.label(settings)) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton({
                    val name = text.trim()
                    repo.update { it.copy(renamed = if (name.isEmpty() || name == app.systemLabel) it.renamed - app.key else it.renamed + (app.key to name)) }
                    renaming = false; done()
                }) { Text("Save") }
            },
            dismissButton = { TextButton({ renaming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun GroupChoice(title: String, current: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        if (current) Icon(Icons.Outlined.Check, "Current group", tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Item(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}
