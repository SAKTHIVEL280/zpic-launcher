package com.zpic.launcher.data

import kotlinx.serialization.Serializable

enum class AppGroup(val title: String) {
    Social("Social"), Chat("Messages"), Media("Watch & listen"), Games("Games"), Photos("Photos"),
    Shopping("Shopping"), Food("Food"), Finance("Money"), Travel("Travel"), Work("Work"),
    Learn("Learning"), Web("Browsers"), Tools("Tools"), Health("Health"), News("News"), Other("Other"),
}

/** A group someone made themselves. Its apps are the ones moved into it. */
@Serializable
data class CustomGroup(val id: String, val name: String)

/** How a group orders its apps. */
enum class GroupSort(val title: String) { Name("Name"), MostUsed("Most used"), Recent("Recently used"), Custom("My order") }

/*
 * Words that place an app, checked in this order. A word matches a whole word of the app's name or the start of
 * one ("shop" finds "Shopping" but not "Photoshop", "ola" finds "Ola" but not "Motorola"). A phrase with a space
 * matches those words side by side. Package names are matched the same way, segment by segment.
 */
private val keywords: List<Pair<AppGroup, List<String>>> = listOf(
    AppGroup.Finance to listOf("bank", "money", "hdfc", "icici", "sbi", "axis", "kotak", "paytm", "phonepe", "gpay", "google pay", "paisa", "wallet", "upi", "bhim", "groww", "zerodha", "kite", "crypto", "bitcoin", "coin", "binance", "invest", "gold", "aura", "finance", "credit", "loan", "cred", "revolut", "paypal", "venmo", "profit", "stocks", "trading", "insurance", "tax"),
    AppGroup.Food to listOf("domino", "pizza", "swiggy", "zomato", "uber eats", "ubereats", "doordash", "grubhub", "mcdonald", "kfc", "starbucks", "burger", "restaurant", "food", "recipe", "eats"),
    AppGroup.Shopping to listOf("zepto", "blinkit", "instamart", "bigbasket", "amazon shopping", "flipkart", "myntra", "meesho", "ajio", "ebay", "shop", "nykaa", "aliexpress", "temu", "shein", "walmart", "target", "ikea", "lenskart", "play store"),
    AppGroup.Learn to listOf("classroom", "duolingo", "coursera", "udemy", "khan", "byju", "unacademy", "edu", "school", "learn", "study", "kindle", "dictionary", "translate", "quizlet", "books"),
    AppGroup.Work to listOf("company portal", "companyportal", "windowsintune", "outlook", "teams", "slack", "zoom", "office", "word", "excel", "powerpoint", "onedrive", "sharepoint", "notion", "jira", "trello", "asana", "drive", "docs", "sheets", "slides", "keep", "calendar", "linkedin", "github", "authenticator", "todoist", "meet", "webex", "dropbox"),
    AppGroup.Chat to listOf("whatsapp", "telegram", "signal", "messenger", "messaging", "messages", "discord", "viber", "wechat", "contacts", "dialer", "phone", "gmail", "email", "mail", "skype", "sms"),
    AppGroup.Social to listOf("instagram", "facebook", "twitter", "threads", "snapchat", "reddit", "pinterest", "tiktok", "bluesky", "mastodon", "tumblr", "quora"),
    AppGroup.Games to listOf("game", "games", "pubg", "minecraft", "roblox", "chess", "ludo", "candy crush", "clash", "puzzle", "solitaire", "sudoku"),
    AppGroup.Media to listOf("youtube", "netflix", "spotify", "primevideo", "prime video", "hotstar", "jiocinema", "music", "podcast", "twitch", "vlc", "player", "gaana", "wynk", "torrent", "bittorrent", "audible", "radio", "tv"),
    AppGroup.Photos to listOf("photo", "photos", "gallery", "camera", "lightroom", "snapseed", "canva", "picsart", "capcut", "photoshop", "video editor"),
    AppGroup.Travel to listOf("maps", "uber", "ola", "rapido", "irctc", "makemytrip", "goibibo", "booking", "airbnb", "airline", "indigo", "redbus", "waze", "trip", "flights"),
    AppGroup.Health to listOf("health", "fit", "fitness", "strava", "wear", "galaxy watch", "sleep", "yoga", "headspace", "calm", "pharmeasy", "1mg", "period", "meditation", "steps"),
    AppGroup.News to listOf("news", "inshorts", "weather", "flipboard"),
    AppGroup.Web to listOf("chrome", "firefox", "browser", "opera", "brave", "duckduckgo", "vivaldi", "samsung internet", "microsoft edge"),
    AppGroup.Tools to listOf("settings", "files", "myfiles", "file manager", "clock", "calculator", "vpn", "needle", "recorder", "scanner", "notes", "safety", "support", "samsung", "galaxy", "myjio", "my jio", "jio", "airtel", "vodafone", "launcher", "bluetooth", "voice search", "sim toolkit", "password", "chatgpt", "gemini", "claude", "copilot", "perplexity", "assistant", "torch", "flashlight", "compass", "google"),
)

/** Lower-case words of a name or a package, split at anything that isn't a letter or digit. */
internal fun words(text: String): List<String> = text.lowercase().split(NotWordChars).filter { it.isNotEmpty() }
private val NotWordChars = Regex("[^\\p{L}\\p{N}]+")

/** Package segments that say nothing about what an app is for. */
private val genericSegments = setOf("com", "org", "net", "in", "co", "io", "app", "apps", "android", "mobile", "client", "lite", "pro")

private fun matches(words: List<String>, keyword: String): Boolean {
    if (' ' in keyword) {
        val phrase = keyword.split(' ')
        return words.windowed(phrase.size).any { w -> w.zip(phrase).all { (a, b) -> if (b == phrase.last()) a.startsWith(b) else a == b } }
    }
    // Long keywords also count inside a single run-together word ("youtubemusic"), others only at its start, and a short
    // one (four letters or fewer) only as the whole word or with a plain ending ("shop" in "Shopping"): "word" took
    // "Wordle" to Work, "tax" a taxi app and "cred" Credential Manager to Finance.
    return words.any { w ->
        (keyword.length >= 6 && keyword in w) ||
            w.startsWith(keyword) && (keyword.length > 4 || w.length == keyword.length || w.substring(keyword.length) in plainEndings)
    }
}

/** Endings a short keyword may carry and still be the same word. */
private val plainEndings = setOf("s", "es", "ing", "ping", "er", "ers", "ed")

private fun byWords(words: List<String>): AppGroup? = keywords.firstOrNull { (_, list) -> list.any { matches(words, it) } }?.first

/**
 * The group an app belongs to by default. capability comes from what the app registers to handle (upi://pay,
 * mailto:, geo:), the most honest metadata an offline launcher has. androidCategory is ApplicationInfo.category,
 * which apps set themselves.
 */
fun classify(packageName: String, label: String, androidCategory: Int, capability: AppGroup? = null): AppGroup {
    byWords(words(label))?.let { return it }
    // What an app can actually do beats the category its developer picked.
    if (capability != null) return capability
    when (androidCategory) {
        0 -> return AppGroup.Games
        1, 2 -> return AppGroup.Media
        3 -> return AppGroup.Photos
        4 -> return AppGroup.Social
        5 -> return AppGroup.News
        6 -> return AppGroup.Travel
        7 -> return AppGroup.Work
        8 -> return AppGroup.Tools
    }
    byWords(words(packageName).filter { it !in genericSegments })?.let { return it }
    return AppGroup.Other
}

/** Group ids: a built-in group's name, or "custom:" and the id of one someone made. */
fun customGroupId(g: CustomGroup) = "custom:${g.id}"

/** One app as the groups page sees it. */
data class GroupApp(val key: String, val label: String, val auto: AppGroup, val launches: Int = 0, val lastUsed: Long = 0L)

/** One group as shown: its id, title, whether someone made it, its apps in order, and how they're ordered. */
data class GroupView(val id: String, val title: String, val custom: Boolean, val keys: List<String>, val sort: GroupSort)

/** The title for a group id, or null if no such group exists. */
fun groupTitle(s: Settings, id: String): String? =
    s.customGroups.firstOrNull { customGroupId(it) == id }?.name ?: AppGroup.entries.firstOrNull { it.name == id }?.title

/** The group an app is in: where it was put by hand if that group still exists, otherwise its own. */
fun groupOf(s: Settings, key: String, auto: AppGroup): String =
    s.groupOverrides[key]?.takeIf { groupTitle(s, it) != null } ?: auto.name

/**
 * The groups worth showing. Their order is fixed so muscle memory holds: groups made by hand first, then the
 * built-in ones, unless they've been rearranged. A built-in group with only one app is noise, so that app goes
 * to Other, unless it was put there by hand. Groups made by hand show even while empty.
 */
fun groupsFor(apps: List<GroupApp>, s: Settings): List<GroupView> {
    val custom = s.customGroups.map(::customGroupId)
    val placed = apps.groupBy { groupOf(s, it.key, it.auto) }
    val byHand = apps.filter { s.groupOverrides[it.key] == groupOf(s, it.key, it.auto) }.map { groupOf(s, it.key, it.auto) }.toSet()
    val strays = placed.filter { (id, list) -> id !in custom && id != AppGroup.Other.name && list.size < 2 && id !in byHand }.keys
    val members = placed.filterKeys { it !in strays } + (AppGroup.Other.name to (placed[AppGroup.Other.name].orEmpty() + strays.flatMap { placed[it].orEmpty() }))
    val all = custom + AppGroup.entries.map { it.name }
    val ordered = s.groupOrder.filter { it in all } + all.filter { it !in s.groupOrder }
    return ordered.mapNotNull { id ->
        val list = members[id].orEmpty()
        if (list.isEmpty() && id !in custom) return@mapNotNull null
        val sort = s.groupSort[id] ?: GroupSort.Name
        GroupView(id, groupTitle(s, id) ?: id, id in custom, sorted(list, sort, s.groupAppOrder[id].orEmpty()).map { it.key }, sort)
    }
}

private fun sorted(apps: List<GroupApp>, sort: GroupSort, order: List<String>): List<GroupApp> {
    val byName = compareBy<GroupApp> { it.label.lowercase() }
    return when (sort) {
        GroupSort.Name -> apps.sortedWith(byName)
        GroupSort.MostUsed -> apps.sortedWith(compareByDescending<GroupApp> { it.launches }.then(byName))
        GroupSort.Recent -> apps.sortedWith(compareByDescending<GroupApp> { it.lastUsed }.then(byName))
        // Apps in the saved order first, anything new after them by name.
        GroupSort.Custom -> apps.sortedWith(compareBy<GroupApp> { order.indexOf(it.key).let { i -> if (i < 0) Int.MAX_VALUE else i } }.then(byName))
    }
}

/** The group an app is shown in, after lone apps are folded into Other; null if it isn't shown at all. */
fun shownGroup(apps: List<GroupApp>, s: Settings, key: String): String? = groupsFor(apps, s).firstOrNull { key in it.keys }?.id

// ---- changing groups

/** Makes a new, empty group and returns the settings with it and its id. */
fun createGroup(s: Settings, name: String): Pair<Settings, String> {
    val g = CustomGroup(newId("g"), name.trim().ifEmpty { "New group" })
    return s.copy(customGroups = s.customGroups + g) to customGroupId(g)
}

fun renameGroup(s: Settings, id: String, name: String): Settings =
    s.copy(customGroups = s.customGroups.map { if (customGroupId(it) == id) it.copy(name = name.trim().ifEmpty { it.name }) else it })

/** Deletes a group someone made. Its apps go back to the groups they'd be in on their own. */
fun deleteGroup(s: Settings, id: String): Settings = s.copy(
    customGroups = s.customGroups.filter { customGroupId(it) != id },
    groupOverrides = s.groupOverrides.filterValues { it != id },
    groupOrder = s.groupOrder - id, groupSort = s.groupSort - id, groupAppOrder = s.groupAppOrder - id,
)

/** Puts apps in a group by hand; a null group puts them back where they'd be on their own. */
fun moveToGroup(s: Settings, keys: Collection<String>, id: String?): Settings =
    s.copy(groupOverrides = if (id == null) s.groupOverrides - keys.toSet() else s.groupOverrides + keys.associateWith { id })

fun setGroupSort(s: Settings, id: String, sort: GroupSort): Settings = s.copy(groupSort = s.groupSort + (id to sort))

/** Orders a group's apps by hand, which also makes it use that order. */
fun setGroupAppOrder(s: Settings, id: String, keys: List<String>): Settings =
    s.copy(groupAppOrder = s.groupAppOrder + (id to keys), groupSort = s.groupSort + (id to GroupSort.Custom))

/** Moves a group up (-1) or down (1) among the groups as shown, [shown] being their current order. */
fun moveGroup(s: Settings, id: String, delta: Int, shown: List<String>): Settings {
    val i = shown.indexOf(id); val j = i + delta
    if (i < 0 || j !in shown.indices) return s
    val next = shown.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
    return s.copy(groupOrder = next)
}

/** Saved slots stand; anything new takes the first free one. Result: key to slot. */
fun placeApps(keys: List<String>, saved: Map<String, Int>): Map<String, Int> {
    val out = HashMap<String, Int>()
    val taken = HashSet<Int>()
    for (k in keys) saved[k]?.let { if (taken.add(it)) out[k] = it }
    var next = 0
    for (k in keys) if (k !in out) {
        while (next in taken) next++
        taken += next
        out[k] = next
    }
    return out
}

/** Moves an app to a slot; if another app is there they trade places. */
fun moveApp(slots: Map<String, Int>, key: String, to: Int): Map<String, Int> {
    val from = slots[key] ?: return slots
    val other = slots.entries.firstOrNull { it.value == to && it.key != key }?.key
    return slots + (key to to) + (if (other != null) mapOf(other to from) else emptyMap())
}

/**
 * Custom page places moved to a grid of another size, each app keeping its page, row and column. Places that no
 * longer exist are dropped, and those apps take the first free places, as new apps do.
 */
fun reslot(slots: Map<String, Int>, fromCols: Int, fromRows: Int, toCols: Int, toRows: Int): Map<String, Int> {
    if (fromCols == toCols && fromRows == toRows) return slots
    val from = (fromCols * fromRows).coerceAtLeast(1); val to = toCols * toRows
    return slots.mapNotNull { (k, i) ->
        val page = i / from; val local = i % from
        val r = local / fromCols.coerceAtLeast(1); val c = local % fromCols.coerceAtLeast(1)
        if (r < toRows && c < toCols) k to page * to + r * toCols + c else null
    }.toMap()
}
