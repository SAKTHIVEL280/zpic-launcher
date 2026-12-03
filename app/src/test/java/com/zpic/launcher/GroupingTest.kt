package com.zpic.launcher

import com.zpic.launcher.data.AppGroup
import com.zpic.launcher.data.GroupApp
import com.zpic.launcher.data.GroupSort
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.classify
import com.zpic.launcher.data.createGroup
import com.zpic.launcher.data.deleteGroup
import com.zpic.launcher.data.groupsFor
import com.zpic.launcher.data.moveApp
import com.zpic.launcher.data.moveGroup
import com.zpic.launcher.data.moveToGroup
import com.zpic.launcher.data.placeApps
import com.zpic.launcher.data.setGroupAppOrder
import com.zpic.launcher.data.setGroupSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupingTest {
    @Test fun appsFromTheBugReportLandSensibly() {
        assertEquals(AppGroup.Finance, classify("in.aura.gold", "Aura", -1))
        assertEquals(AppGroup.Finance, classify("com.snapwork.hdfc", "HDFC Bank", -1))
        assertEquals(AppGroup.Food, classify("com.Dominos", "Domino's", -1))
        assertEquals(AppGroup.Shopping, classify("com.zeptoconsumerapp", "Zepto", -1))
        assertEquals(AppGroup.Learn, classify("com.google.android.apps.classroom", "Classroom", -1))
        assertEquals(AppGroup.Work, classify("com.microsoft.windowsintune.companyportal", "Company Portal", -1))
        assertEquals(AppGroup.Media, classify("com.bittorrent.client", "BitTorrent", -1))
    }

    @Test fun wordsMatchWholeWordsNotPiecesOfThem() {
        // Each used to match a keyword hidden inside a longer word.
        assertEquals(AppGroup.Photos, classify("com.motorola.camera3", "Motorola Camera", -1)) // "ola"
        assertEquals(AppGroup.Photos, classify("com.adobe.psmobile", "Photoshop Express", -1)) // "shop"
        assertEquals(AppGroup.Tools, classify("com.agilebits.onepassword", "1Password", -1)) // "word"
        assertEquals(AppGroup.Food, classify("com.ubercab.eats", "Uber Eats", -1)) // "uber"
        assertEquals(AppGroup.Web, classify("com.android.chrome", "Chrome", -1))
        assertEquals(AppGroup.Media, classify("com.google.android.apps.youtube.music", "YouTube Music", -1))
    }

    @Test fun thePackageNameHelpsWhenTheNameSaysNothing() {
        assertEquals(AppGroup.Chat, classify("org.telegram.messenger", "Blorp", -1))
        assertEquals(AppGroup.Other, classify("com.foo.bar", "Blorp", -1))
    }

    @Test fun declaredCategoryIsUsedWhenNameSaysNothing() {
        assertEquals(AppGroup.Games, classify("com.foo.bar", "Blorp", 0))
        assertEquals(AppGroup.Other, classify("com.foo.bar", "Blorp", -1))
    }

    private fun app(key: String, group: AppGroup, launches: Int = 0, used: Long = 0L) = GroupApp(key, key, group, launches, used)

    @Test fun groupsStayInOneFixedOrderAndLoneAppsGoToOther() {
        val apps = listOf(app("c", AppGroup.Work), app("d", AppGroup.Work), app("a", AppGroup.Food), app("b", AppGroup.Food), app("e", AppGroup.News))
        val out = groupsFor(apps, Settings())
        assertEquals(listOf("Food", "Work", "Other"), out.map { it.id })
        assertEquals(listOf("c", "d"), out[1].keys)
        assertEquals(listOf("e"), out[2].keys)
    }

    @Test fun aLoneAppPutInAGroupByHandStaysThere() {
        val s = moveToGroup(Settings(), listOf("e"), AppGroup.News.name)
        val out = groupsFor(listOf(app("e", AppGroup.Tools), app("x", AppGroup.Other)), s)
        assertEquals(listOf("e"), out.first { it.id == "News" }.keys)
    }

    @Test fun madeGroupsComeFirstShowEmptyAndGoAwayCleanly() {
        val (s, id) = createGroup(Settings(), "Daily")
        val empty = groupsFor(listOf(app("a", AppGroup.Food), app("b", AppGroup.Food)), s)
        assertEquals(id, empty.first().id); assertTrue(empty.first().keys.isEmpty()); assertTrue(empty.first().custom)
        val filled = moveToGroup(s, listOf("a"), id)
        assertEquals(listOf("a"), groupsFor(listOf(app("a", AppGroup.Food), app("b", AppGroup.Food)), filled).first().keys)
        // Deleted, its app goes back where it would be on its own.
        val gone = deleteGroup(filled, id)
        assertTrue(gone.groupOverrides.isEmpty())
        assertTrue(groupsFor(listOf(app("a", AppGroup.Food), app("b", AppGroup.Food)), gone).none { it.id == id })
    }

    @Test fun eachGroupSortsItsOwnApps() {
        val apps = listOf(app("b", AppGroup.Work, launches = 1, used = 30), app("a", AppGroup.Work, launches = 5, used = 10), app("c", AppGroup.Work, launches = 3, used = 20))
        fun order(s: Settings) = groupsFor(apps, s).first { it.id == "Work" }.keys
        assertEquals(listOf("a", "b", "c"), order(Settings()))
        assertEquals(listOf("a", "c", "b"), order(setGroupSort(Settings(), "Work", GroupSort.MostUsed)))
        assertEquals(listOf("b", "c", "a"), order(setGroupSort(Settings(), "Work", GroupSort.Recent)))
        val mine = setGroupAppOrder(Settings(), "Work", listOf("c", "a"))
        assertEquals(GroupSort.Custom, mine.groupSort["Work"])
        assertEquals(listOf("c", "a", "b"), order(mine))
    }

    @Test fun groupsCanBeRearranged() {
        val apps = listOf(app("a", AppGroup.Food), app("b", AppGroup.Food), app("c", AppGroup.Work), app("d", AppGroup.Work))
        val shown = groupsFor(apps, Settings()).map { it.id }
        val moved = moveGroup(Settings(), "Work", -1, shown)
        assertEquals(listOf("Work", "Food"), groupsFor(apps, moved).map { it.id })
    }

    @Test fun placementKeepsGapsAndSwaps() {
        val s = placeApps(listOf("a", "b", "c"), mapOf("a" to 7))
        assertEquals(7, s["a"]); assertEquals(0, s["b"]); assertEquals(1, s["c"])
        val m = moveApp(s, "b", 7)
        assertEquals(7, m["b"]); assertEquals(0, m["a"])
        assertEquals(30, moveApp(s, "b", 30)["b"])
    }
}

class CapabilityTest {
    @Test fun paymentAppsAreFoundByWhatTheyDo() {
        assertEquals(AppGroup.Finance, classify("com.foo.super", "Super Money", 7))
        assertEquals(AppGroup.Finance, classify("com.foo.bar", "Blorp", 7, AppGroup.Finance))
        assertEquals(AppGroup.Food, classify("com.Dominos", "Domino's", 0, AppGroup.Finance))
    }
}
