package com.zpic.launcher.data

import java.util.Calendar

/** What tapping an app does: open it now, or ask for a breath first. */
sealed interface Gate {
    data object Open : Gate
    /** Show the pause; [opensToday] is how many times the app has been opened today. */
    data class Pause(val opensToday: Int) : Gate
}

/**
 * Whether an app opens straight away, and what a launch records. An app marked distracting always gets the
 * pause; any app gets it once it's been opened as often today as the daily limit allows. Days are counted
 * with the year in them, so a count from the same date last year never carries over.
 */
object LaunchGate {
    /** Today, as the day number counts are kept under. */
    fun day(at: Calendar = Calendar.getInstance()): Int = at.get(Calendar.YEAR) * 1000 + at.get(Calendar.DAY_OF_YEAR)

    /** Opens of [key] so far on [day]. */
    fun opensToday(s: Settings, key: String, day: Int): Int = if (s.countsDay == day) s.openCounts[key] ?: 0 else 0

    fun decide(s: Settings, key: String, day: Int): Gate {
        val opens = opensToday(s, key, day)
        val overLimit = s.openNudge > 0 && opens >= s.openNudge
        return if (key in s.distracting || overLimit) Gate.Pause(opens) else Gate.Open
    }

    /** The settings after [key] was launched at [now]: counted for today and in all, and first in recents. */
    fun record(s: Settings, key: String, day: Int, now: Long): Settings = countOpen(s, key, day).copy(
        launchCounts = s.launchCounts + (key to ((s.launchCounts[key] ?: 0) + 1)),
        // Each app once, at its latest use: repeats of a few apps used to fill every place.
        recents = (listOf(RecentUse(key, now)) + s.recents.filter { it.key != key }).take(80),
    )
}
