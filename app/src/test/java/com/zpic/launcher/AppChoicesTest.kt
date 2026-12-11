package com.zpic.launcher

import com.zpic.launcher.data.AppVisibility
import com.zpic.launcher.data.FocusMode
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.aToZ
import com.zpic.launcher.data.bestFirst
import com.zpic.launcher.data.hiddenPackages
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every app list ranks and sorts apps one way (AppChoices). */
class AppChoicesTest {
    /** An app: its key, the name it shows under, its own name, and its package. */
    private data class A(val key: String, val label: String, val own: String = label)

    private fun search(list: List<A>, q: String, counts: Map<String, Int> = emptyMap()) =
        bestFirst(list.sortedWith(aToZ { it.label }), q, counts, { it.key }, { it.label }, { it.own }).map { it.label }

    private val apps = listOf(
        A("com.android.contacts/.Main", "Contacts"), A("com.android.calendar/.Main", "Calendar"),
        A("com.android.camera/.Main", "Camera"), A("com.google.clock/.Main", "Clock"),
    )

    @Test fun neverMatchesPackageNames() {
        // Every package starts "com.": "co" finds only Contacts.
        assertEquals(listOf("Contacts"), search(apps, "co"))
    }

    @Test fun bestMatchFirst() {
        assertEquals(listOf("Clock"), search(apps, "clk"))
        assertEquals(listOf("Calendar", "Camera"), search(apps, "ca"))
    }

    @Test fun aRenamedAppIsFoundByBothNames() {
        val list = listOf(A("k/.a", "Work mail", own = "Gmail"), A("k/.b", "Maps"))
        assertEquals(listOf("Work mail"), search(list, "gma"))
        assertEquals(listOf("Work mail"), search(list, "work"))
    }

    @Test fun equalMatchesGoMostOpenedFirst() {
        assertEquals(listOf("Camera", "Calendar"), search(apps, "ca", mapOf("com.android.camera/.Main" to 9)))
    }

    @Test fun aToZRunsAsTheLettersDo() {
        val names = listOf("zoom", "Éclair", "2048", "apple", "Banana").map { A(it, it) }.sortedWith(aToZ { it.label }).map { it.label }
        assertEquals(listOf("2048", "apple", "Banana", "Éclair", "zoom"), names)
    }

    @Test fun hiddenAndFocusedPackagesAreKeptOut() {
        val s = Settings(hidden = setOf("com.a/.Main#0"), modes = listOf(FocusMode(id = "w", name = "Work", hidden = setOf("com.b/.Main#0"))), manualMode = "w")
        assertEquals(setOf("com.a", "com.b"), hiddenPackages(s, AppVisibility(s, 12)))
    }
}
