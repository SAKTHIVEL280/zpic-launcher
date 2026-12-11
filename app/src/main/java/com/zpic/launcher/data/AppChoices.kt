package com.zpic.launcher.data

/*
 * Which apps a list offers and in what order, for every list of apps a person picks from or searches: the app pages,
 * their search, and the pickers (gestures, double-tap, hidden apps, focus modes, adding to home, the dock). Written
 * once, so a picker can't rank or sort apps differently from the app pages: a picker that also matched package names
 * found every app for "co" ("com."), and the fix then had to be made in each picker on its own.
 */

/** An app as a list offers it, under the name it goes by here (its own, or the one it was renamed to). */
data class AppChoice(val app: AppEntry, val label: String)

/**
 * The apps [on] shows, A to Z. With a [query], only those matching it, best match first (see [matching]).
 */
fun appChoices(apps: List<AppEntry>, s: Settings, visibility: AppVisibility, on: Surface, query: String = ""): List<AppChoice> {
    val listed = apps.shownOn(visibility, on) { it.key }.map { AppChoice(it, it.label(s)) }.sortedWith(aToZ { it.label })
    return if (query.isBlank()) listed else matching(listed, query, s.launchCounts)
}

/**
 * Those of [listed] (A to Z) that match [query], best first: by its name, or by the name it came with if it was
 * renamed. Equally good matches go most opened first ([launchCounts]), then A to Z. Never by package name.
 */
fun matching(listed: List<AppChoice>, query: String, launchCounts: Map<String, Int> = emptyMap()): List<AppChoice> =
    bestFirst(listed, query, launchCounts, { it.app.key }, { it.label }, { it.app.systemLabel })

/** A to Z as the app pages' letters run: '#' (digits, symbols) first, accents folded into their letter, then by name. */
internal fun <T> aToZ(label: (T) -> String): Comparator<T> =
    compareBy<T> { sectionOf(label(it)).let { c -> if (c == '#') Char(0) else c } }.thenBy { label(it).lowercase() }

/** [matching]'s rule over anything with a [key], the [label] it shows under and its [own] name. */
internal fun <T> bestFirst(listed: List<T>, query: String, launchCounts: Map<String, Int>, key: (T) -> String, label: (T) -> String, own: (T) -> String): List<T> =
    listed.mapNotNull { c -> maxOf(rank(query, label(c)), if (label(c) != own(c)) rank(query, own(c)) else 0).takeIf { it > 0 }?.let { c to it } }
        .sortedWith(compareByDescending<Pair<T, Int>> { it.second }.thenByDescending { launchCounts[key(it.first)] ?: 0 })
        .map { it.first }

/** The packages of apps [s] keeps out of lists: hidden, or in the focus mode on now. For lists of packages, not apps. */
fun hiddenPackages(s: Settings, visibility: AppVisibility): Set<String> =
    (s.hidden + visibility.mode?.hidden.orEmpty()).mapTo(HashSet()) { it.substringBefore('/') }
