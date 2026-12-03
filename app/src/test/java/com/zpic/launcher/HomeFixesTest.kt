package com.zpic.launcher

import com.zpic.launcher.data.HomeArrangement
import com.zpic.launcher.data.HomeCell
import com.zpic.launcher.data.HomeKind
import com.zpic.launcher.data.Settings
import com.zpic.launcher.data.evalMath
import com.zpic.launcher.data.isFree
import com.zpic.launcher.data.mergeTarget
import com.zpic.launcher.data.removePage
import com.zpic.launcher.data.reslot
import com.zpic.launcher.data.restored
import com.zpic.launcher.data.sane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFixesTest {
    private fun home(vararg cells: HomeCell, pages: Int = 1, main: Int = 0): Pair<HomeArrangement, MemorySettings> {
        val store = MemorySettings(Settings(gridScaled = true, grid = cells.toList(), homePages = pages, homeMain = main))
        return HomeArrangement(store, RecordingBindings()) to store
    }

    @Test fun deletingAPageKeepsTheReceivingPageAsItWas() {
        val mine = HomeCell("a", HomeKind.App, page = 0, col = 0, row = 0, spanX = 2, spanY = 2, app = "A")
        val theirs = HomeCell("w", HomeKind.Clock, page = 1, col = 0, row = 0, spanX = 4, spanY = 2)
        val out = removePage(listOf(theirs, mine), 1, 10, 12)
        assertEquals(0 to 0, out.first { it.id == "a" }.let { it.col to it.row })
        assertTrue(out.all { isFree(out, it) && it.page == 0 })
    }

    @Test fun deletingTheFirstPageMovesItsItemsOntoTheNext() {
        val first = HomeCell("a", HomeKind.App, page = 0, col = 0, row = 0, spanX = 2, spanY = 2, app = "A")
        val second = HomeCell("b", HomeKind.App, page = 1, col = 0, row = 0, spanX = 2, spanY = 2, app = "B")
        val out = removePage(listOf(first, second), 0, 10, 12)
        assertEquals(0 to 0, out.first { it.id == "b" }.let { it.col to it.row })
        assertTrue(out.all { it.page == 0 && isFree(out, it) })
    }

    @Test fun deletingTheMainPageMakesWhereItsItemsWentTheMainOne() {
        val a = HomeCell("a", HomeKind.App, page = 1, col = 0, row = 0, spanX = 2, spanY = 2, app = "A")
        val (h, store) = home(a, pages = 3, main = 1)
        h.deletePage(1)
        assertEquals(0, store.settings.value.homeMain)
    }

    @Test fun undoAfterAPageDeleteGoesBackWhereThePageWentTo() {
        val a = HomeCell("a", HomeKind.App, page = 2, col = 0, row = 0, spanX = 2, spanY = 2, app = "A")
        val b = HomeCell("b", HomeKind.App, page = 2, col = 4, row = 0, spanX = 2, spanY = 2, app = "B")
        val (h, _) = home(a, b, pages = 3)
        h.remove("a")
        h.deletePage(1)
        h.undo()
        assertEquals(1, h.items.first { it.app == "A" }.page)
    }

    @Test fun aPageThatGotItemsStaysAPage() {
        val (h, store) = home()
        h.addElement(HomeKind.Clock, 10, 12, 0)
        h.addElement(HomeKind.Clock, 10, 12, 0)   // no room on page 1, so it spills to page 2
        assertEquals(2, store.settings.value.homePages)
    }

    @Test fun restylingGrowsAnItemToWhatItsNewStyleNeeds() {
        val player = HomeCell("m", HomeKind.Media, col = 0, row = 0, spanX = 4, spanY = 2)
        val (h, _) = home(player)
        assertTrue(h.restyle(player.copy(style = "Disc"), 4, 4))
        assertEquals(4, h.items.first { it.id == "m" }.spanY)
        val boxed = HomeCell("x", HomeKind.Clock, col = 0, row = 2, spanX = 10, spanY = 10)
        val (h2, _) = home(player, boxed)
        assertFalse(h2.restyle(player.copy(style = "Disc"), 4, 4))
        assertEquals("Disc", h2.items.first { it.id == "m" }.style)
    }

    @Test fun uninstalledAppsLeaveNothingBehind() {
        val app = HomeCell("a", HomeKind.App, col = 0, row = 0, spanX = 2, spanY = 2, app = "com.x/.Main#0")
        val folder = HomeCell("f", HomeKind.Folder, col = 2, row = 0, spanX = 2, spanY = 2, apps = listOf("com.x/.Main#0", "com.y/.Main#0", "com.z/.Main#0"))
        val store = MemorySettings(Settings(gridScaled = true, grid = listOf(app, folder), dock = listOf("com.x/.Main#0", "com.y/.Main#0"), favorites = listOf("com.x/.Main#0")))
        val h = HomeArrangement(store, RecordingBindings())
        h.forgetApps { it.substringBefore('/') == "com.x" && it.endsWith("#0") }
        val s = store.settings.value
        assertTrue(h.items.none { it.app == "com.x/.Main#0" || "com.x/.Main#0" in it.apps })
        assertEquals(listOf("com.y/.Main#0"), s.dock)
        assertTrue(s.favorites.isEmpty())
    }

    @Test fun takingAnAppOutOfAFolderPutsItBesideTheFolder() {
        val folder = HomeCell("f", HomeKind.Folder, col = 6, row = 8, spanX = 2, spanY = 2, apps = listOf("A", "B", "C"))
        val (h, _) = home(folder)
        h.takeOutOfFolder("f", "A")
        val a = h.items.first { it.app == "A" }
        assertTrue(kotlin.math.abs(a.col - 6) + kotlin.math.abs(a.row - 8) <= 4)
    }

    @Test fun dropPreviewKnowsWhenItMakesAFolder() {
        val a = HomeCell("a", HomeKind.App, col = 0, row = 0, spanX = 2, spanY = 2, app = "A")
        val b = HomeCell("b", HomeKind.App, col = 4, row = 0, spanX = 2, spanY = 2, app = "B")
        assertEquals("b", mergeTarget(listOf(a, b), a.copy(col = 4), 10, 12)?.id)
        assertNull(mergeTarget(listOf(a, b), a.copy(col = 7), 10, 12))
    }

    @Test fun importedNonsenseSizesAreBroughtIntoRange() {
        val s = Settings(homeColumns = 0, homeRows = 99, columns = 0, customRows = -3).sane()
        assertEquals(4, s.homeColumns); assertEquals(20, s.homeRows); assertEquals(3, s.columns); assertEquals(4, s.customRows)
    }

    @Test fun restoringKeepsOnlyWidgetsThisPhoneHolds() {
        val held = HomeCell("w1", HomeKind.Widget, col = 0, row = 0, spanX = 10, spanY = 2, widgetId = 1)
        val foreign = HomeCell("w9", HomeKind.Widget, col = 0, row = 4, spanX = 10, spanY = 2, widgetId = 9)
        val mine = Settings(gridScaled = true, grid = listOf(held))
        val out = restored(mine, Settings(gridScaled = true, grid = listOf(held, foreign)))
        assertEquals(listOf("w1"), out.grid!!.map { it.id })
    }

    @Test fun customPagePlacesFollowAGridChange() {
        // On 4 columns by 6 rows, place 30 is page 2, row 2, column 3. On 5 columns that's 30 + 5 + 2.
        val moved = reslot(mapOf("a" to 30, "b" to 3), 4, 6, 5, 6)
        assertEquals(37, moved["a"])
        assertEquals(3, moved["b"])
        // A column that no longer exists gives the app up to the first free place.
        assertNull(reslot(mapOf("c" to 3), 4, 6, 3, 6)["c"])
    }

    @Test fun datesAreNotSums() {
        assertNull(evalMath("2024-05-12"))
        assertNull(evalMath("12/05/2024"))
        assertNotNull(evalMath("12-5"))
        assertEquals(7.0, evalMath("12-5")!!, 0.0)
    }

    @Test fun changingTheGridAndBackLeavesEverythingWhereItWas() {
        val clock = HomeCell("c", HomeKind.Clock, col = 0, row = 0, spanX = 6, spanY = 3)
        val shelf = HomeCell("s", HomeKind.Shelf, col = 8, row = 6, spanX = 2, spanY = 4)
        val (h, store) = home(clock, shelf)
        h.setGrid(cols = 4); h.setGrid(cols = 16); h.setGrid(rows = 6); h.setGrid(cols = 10); h.setGrid(rows = 12)
        assertEquals(listOf(clock, shelf), store.settings.value.grid)
    }
}
