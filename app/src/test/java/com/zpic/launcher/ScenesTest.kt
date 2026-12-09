package com.zpic.launcher

import com.zpic.launcher.system.Ease
import com.zpic.launcher.system.Scenes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenesTest {
    @Test fun easingStartsAndEndsInPlaceAndNeverOvershoots() {
        val e = Ease()
        assertEquals(0f, e(0f), 0f)
        assertEquals(1f, e(1f), 0f)
        var last = 0f
        for (i in 1..100) {
            val v = e(i / 100f)
            assertTrue("went back at $i", v >= last - 1e-4f)
            assertTrue("overshot at $i", v <= 1f + 1e-4f)
            last = v
        }
    }

    @Test fun everySceneIsComplete() {
        val ids = Scenes.all.map { it.id }
        assertEquals("ids repeat", ids.size, ids.toSet().size)
        for (s in Scenes.all) {
            assertEquals("${s.id} colour sets", 3, s.tones.size)
            // Each colour set gives the scene the same number of colours, so any of them can be swapped in.
            assertEquals("${s.id} colour counts", 1, s.tones.map { it.c.size }.toSet().size)
            assertTrue("${s.id} swatch", s.swatch.size == 3 && s.swatch.all { it in s.tones[0].c.indices })
        }
        assertEquals(Scenes.default, Scenes.byId("gone"))
        assertEquals(Scenes.all[2], Scenes.byId(Scenes.all[2].id))
    }

    @Test fun auraThenTwentyMovingAndSixtyStill() {
        val kinds = Scenes.all.groupingBy { it.kind }.eachCount()
        assertEquals("aura", Scenes.all.first().id)
        assertEquals(1, kinds[com.zpic.launcher.system.SceneKind.Unlock])
        assertEquals(20, kinds[com.zpic.launcher.system.SceneKind.Animated])
        assertEquals(60, kinds[com.zpic.launcher.system.SceneKind.Still])
        // Each animated scene can be drawn for a frame; each still one is a picture.
        assertTrue(Scenes.all.filter { it.kind == com.zpic.launcher.system.SceneKind.Animated }.all { it.live != null && it.lit == null })
        assertTrue(Scenes.all.filter { it.kind == com.zpic.launcher.system.SceneKind.Still }.all { it.lit != null && it.live == null })
        // Named for what they show, and never twice.
        val names = Scenes.all.map { it.name }
        assertEquals("names repeat", names.size, names.toSet().size)
        // The scenes taken out fall back to Aura for anyone who had one set.
        for (gone in listOf("dunes", "daybreak", "horizon", "fold", "forms", "eclipse", "signal")) assertEquals(Scenes.default, Scenes.byId(gone))
    }
}
