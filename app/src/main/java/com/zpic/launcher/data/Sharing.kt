package com.zpic.launcher.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/*
 * Sharing a layout splits Settings in two: the look, which travels, and what is this person's own, which never
 * does. Which side a setting is on is declared where the setting is, with @Personal, so a new setting can't be
 * forgotten in a list somewhere else. The home grid is the one setting with both sides in it.
 */

/** The names Settings' personal fields are stored under. */
@OptIn(ExperimentalSerializationApi::class)
private val personalKeys: Set<String> = Settings.serializer().descriptor.let { d ->
    (0 until d.elementsCount).filter { i -> d.getElementAnnotations(i).any { it is Personal } }.map(d::getElementName).toSet()
}

private fun Settings.json(): JsonObject = SettingsJson.encodeToJsonElement(Settings.serializer(), this).jsonObject
private fun JsonObject.settings(): Settings = SettingsJson.decodeFromJsonElement(Settings.serializer(), this)

// Zpic's own widgets are placed by hand too, so a shared layout keeps mine rather than bring its own.
private val placedByHand = setOf(HomeKind.App, HomeKind.Folder, HomeKind.Widget, HomeKind.Media, HomeKind.Battery, HomeKind.Calendar)

/** A layout others can import: the look and arrangement, nothing personal and no widgets bound to this phone. */
fun shareable(s: Settings): Settings =
    JsonObject(s.json().filterKeys { it !in personalKeys }).settings()
        // Only the items that travel: apps, folders and widgets are dropped on import anyway, and left in the file they
        // listed the apps on this home and the folders' names.
        .copy(sharedLayout = true, grid = s.grid?.filter { it.kind !in placedByHand })

/**
 * Applies a shared layout over someone's own setup: their look, my everything else. On home, their clock and
 * text items take the place of mine, while my apps, folders and widgets stay where I put them.
 */
fun applyShared(mine: Settings, shared: Settings): Settings {
    val merged = JsonObject(shared.json().filterKeys { it !in personalKeys } + mine.json().filterKeys { it in personalKeys }).settings()
    // A shared layout still on the default arrangement has no saved grid, so its clock and pins come from the default.
    val theirs = (shared.grid ?: defaultGrid(shared.copy(widgetId = -1))).filter { it.kind !in placedByHand }
    // My items move onto their grid at the same place and size on screen.
    val kept = regrid(gridOf(mine).filter { it.kind in placedByHand }, mine.homeColumns, mine.homeRows, merged.homeColumns, merged.homeRows)
    // My custom page places move to their grid, keeping each app's row and column.
    val slots = reslot(mine.customSlots, mine.columns, mine.customRows, merged.columns, merged.customRows)
    return merged.copy(sharedLayout = false, onboarded = true, gridScaled = true, grid = theirs + kept, customSlots = slots)
}
