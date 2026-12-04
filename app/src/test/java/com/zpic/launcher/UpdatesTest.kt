package com.zpic.launcher

import com.zpic.launcher.data.Update
import com.zpic.launcher.data.Updates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class UpdatesTest {
    @get:Rule val tmp = TemporaryFolder()

    /** GitHub's real answer for Zpic's releases (bodies shortened), saved while beta 4 was the newest. */
    private val github = javaClass.classLoader!!.getResource("github-releases.json")!!.readText()

    private fun newer(a: String, b: String) = Updates.compare(a, b) > 0

    @Test fun versionsCompareTheWayPeopleRead() {
        assertTrue(newer("1.8.0-beta.5", "1.8.0-beta.4"))
        assertTrue(newer("1.8.0-beta.10", "1.8.0-beta.9"))
        assertTrue(newer("1.8.0", "1.8.0-beta.9"))
        assertTrue(newer("1.8.0-beta.1", "1.7.1"))
        assertTrue(newer("1.10.0", "1.9.3"))
        assertTrue(newer("1.8.0-beta.1", "1.8.0-alpha.7"))
        assertTrue(newer("1.8.0-rc.1", "1.8.0-beta.12"))
        assertTrue(newer("1.8.0-beta.1.1", "1.8.0-beta.1"))
        assertEquals(0, Updates.compare("v1.8.0-beta.4", "1.8.0-beta.4"))
        assertEquals(0, Updates.compare("1.8", "1.8.0"))
        assertFalse(newer("1.7.1", "1.8.0-beta.4"))
    }

    @Test fun aBetaFindsTheNextBeta() {
        val u = Updates.pick(github, current = "1.8.0-beta.3", betas = true)!!
        assertEquals("1.8.0-beta.4", u.version)
        assertTrue(u.beta)
        assertEquals("https://github.com/SAKTHIVEL280/zpic-launcher/releases/download/v1.8.0-beta.4/zpic-launcher-1.8.0-beta.4.apk", u.apkUrl)
        assertEquals(3915498L, u.size)
        assertEquals("0e10bb016e6b918b1084a1b11539698a9e7ead9ab4727a95d4429dfc938ba74e", u.sha256)
        assertEquals("https://github.com/SAKTHIVEL280/zpic-launcher/releases/tag/v1.8.0-beta.4", u.page)
        assertTrue(u.notes.isNotBlank())
    }

    @Test fun theNewestVersionFindsNothing() {
        assertNull(Updates.pick(github, current = "1.8.0-beta.4", betas = true))
    }

    @Test fun stableOnlySkipsBetas() {
        assertEquals("1.7.1", Updates.pick(github, current = "1.7.0", betas = false)?.version)
        assertNull(Updates.pick(github, current = "1.7.1", betas = false))
        assertEquals("1.8.0-beta.4", Updates.pick(github, current = "1.7.1", betas = true)?.version)
    }

    @Test fun draftsUnsafeLinksAndReleasesWithoutAnApkAreSkipped() {
        val json = """[
            {"tag_name":"v9.0.0","draft":true,"prerelease":false,"html_url":"h","assets":[{"name":"a.apk","browser_download_url":"https://x/a.apk","size":1}]},
            {"tag_name":"v8.0.0","draft":false,"prerelease":false,"html_url":"h","assets":[{"name":"a.apk","browser_download_url":"http://x/a.apk","size":1}]},
            {"tag_name":"v7.0.0","draft":false,"prerelease":false,"html_url":"h","assets":[{"name":"notes.txt","browser_download_url":"https://x/n.txt","size":1}]},
            {"tag_name":"v2.0.0","draft":false,"prerelease":false,"html_url":"h","body":"Fixes","assets":[{"name":"Zpic.APK","browser_download_url":"https://x/z.apk","size":5}]}
        ]"""
        val u = Updates.pick(json, current = "1.0.0", betas = true)!!
        assertEquals("2.0.0", u.version)
        assertNull(u.sha256)
        assertEquals("Fixes", u.notes)
    }

    @Test fun aBrokenAnswerFindsNothing() {
        assertNull(Updates.pick("<html>Forbidden</html>", current = "1.0.0", betas = true))
        assertNull(Updates.pick("", current = "1.0.0", betas = true))
        assertNull(Updates.pick("""{"message":"API rate limit exceeded"}""", current = "1.0.0", betas = true))
    }

    @Test fun onlyTestVersionsCountAsBetas() {
        assertTrue(Updates.isBeta("1.8.0-beta.5"))
        assertFalse(Updates.isBeta("1.8.0"))
        assertFalse(Updates.isBeta("1.8.0+build.7"))
    }

    // Downloading: a file:// link stands in for GitHub.

    private fun published(bytes: ByteArray, sha: String? = sha256(bytes), size: Long = bytes.size.toLong()): Update {
        val f = tmp.newFile().apply { writeBytes(bytes) }
        return Update("2.0.0", "", "page", f.toURI().toString(), size, sha, beta = false)
    }

    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    @Test fun aDownloadKeepsTheExactPublishedFile() {
        val bytes = ByteArray(300_000) { (it * 31).toByte() }
        val to = File(tmp.root, "zpic-2.0.0.apk")
        var last = 0f
        Updates.download(published(bytes), to) { last = it }
        assertTrue(bytes.contentEquals(to.readBytes()))
        assertEquals(1f, last)
        assertFalse(File(to.path + ".part").exists())
    }

    @Test fun aChangedFileIsRefusedAndRemoved() {
        val bytes = ByteArray(1000) { 7 }
        val to = File(tmp.root, "zpic-2.0.0.apk")
        expectBadDownload { Updates.download(published(bytes, sha = "0".repeat(64)), to) }
        assertFalse(to.exists())
        assertFalse(File(to.path + ".part").exists())
    }

    @Test fun aShortDownloadIsRefused() {
        val bytes = ByteArray(1000) { 7 }
        val to = File(tmp.root, "zpic-2.0.0.apk")
        expectBadDownload { Updates.download(published(bytes, sha = null, size = 2000), to) }
        assertFalse(to.exists())
    }

    @Test fun stoppingADownloadLeavesNothing() {
        val bytes = ByteArray(400_000) { 1 }
        val to = File(tmp.root, "zpic-2.0.0.apk")
        try {
            Updates.download(published(bytes), to) { if (it > .2f) throw java.util.concurrent.CancellationException("stop") }
            fail("should have stopped")
        } catch (_: java.util.concurrent.CancellationException) {}
        assertFalse(to.exists())
        assertFalse(File(to.path + ".part").exists())
    }

    private fun expectBadDownload(block: () -> Unit) {
        try { block(); fail("expected the download to be refused") } catch (_: Updates.BadDownload) {}
    }
}
