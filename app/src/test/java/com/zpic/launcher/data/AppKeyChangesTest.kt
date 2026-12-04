package com.zpic.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppKeyChangesTest {
    private val never: (String) -> Boolean = { false }

    @Test fun anInstalledAppIsLeftAlone() =
        assertEquals(emptyMap<String, String?>(), appKeyChanges(listOf("com.a/.Main#0"), listOf("com.a/.Main#0", "com.b/.B#0"), never))

    @Test fun anAppThatSwitchedItsLauncherEntryIsFollowed() =
        // Same app, same profile, one new entry: an alternate icon, or a renamed activity after an update.
        assertEquals(mapOf("com.a/.Main#0" to "com.a/.IconAlt#0"), appKeyChanges(listOf("com.a/.Main#0"), listOf("com.a/.IconAlt#0"), never))

    @Test fun theWorkCopyIsNotTakenForThePersonalOne() =
        assertEquals(emptyMap<String, String?>(), appKeyChanges(listOf("com.a/.Main#10"), listOf("com.a/.Other#0"), never))

    @Test fun anAppGoneForGoodIsDropped() =
        assertEquals(mapOf("com.gone/.M#0" to null), appKeyChanges(listOf("com.gone/.M#0"), listOf("com.a/.Main#0")) { it == "com.gone/.M#0" })

    @Test fun anAppThatIsOnlyAwayStays() =
        // A paused work profile lists nothing, but its apps come back: never drop what isn't gone for good.
        assertEquals(emptyMap<String, String?>(), appKeyChanges(listOf("com.w/.M#10"), emptyList(), never))

    @Test fun anAppWithSeveralEntriesIsNotGuessedAt() =
        assertEquals(emptyMap<String, String?>(), appKeyChanges(listOf("com.a/.Old#0"), listOf("com.a/.One#0", "com.a/.Two#0"), never))

    @Test fun anOldKeyWhoseNewOneIsAlreadyOnHomeIsDroppedNotDuplicated() =
        assertEquals(mapOf("com.a/.Old#0" to null), appKeyChanges(listOf("com.a/.Old#0", "com.a/.New#0"), listOf("com.a/.New#0"), never))
}
