package com.zpic.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI
import java.net.URLDecoder

class FeedbackTest {
    private val phone = Feedback.Device("1.8.0-beta.6", "16", 36, "Google", "Pixel 9 & Pro")

    private fun query(url: String): Map<String, String> = URI(url).rawQuery.split("&").associate {
        val (k, v) = it.split("=", limit = 2); k to URLDecoder.decode(v, "UTF-8")
    }

    @Test fun aBugReportOpensTheBugFormWithTheDetailsFilledIn() {
        val url = Feedback.url(Feedback.Kind.Bug, phone)
        assertTrue(url.startsWith("https://github.com/SAKTHIVEL280/zpic-launcher/issues/new?"))
        val q = query(url)
        assertEquals("bug_report.yml", q["template"])
        assertEquals("bug", q["labels"])
        assertEquals("1.8.0-beta.6", q["version"])
        // Escaped, so a model name with & or spaces can't break the link.
        assertEquals("Google Pixel 9 & Pro, Android 16 (API 36)", q["device"])
        assertFalse(url.contains(' '))
    }

    @Test fun aFeatureRequestOpensTheIdeaFormAndAsksNothingAboutThePhone() {
        val q = query(Feedback.url(Feedback.Kind.Feature, phone))
        assertEquals("feature_request.yml", q["template"])
        assertEquals("enhancement", q["labels"])
        assertEquals("1.8.0-beta.6", q["version"])
        assertFalse("device" in q)
    }

    @Test fun theFormsTheLinksNameExist() {
        val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { java.io.File(it, ".github").isDirectory }
        for (k in Feedback.Kind.entries) {
            val form = java.io.File(root, ".github/ISSUE_TEMPLATE/${k.template}").readText()
            assertTrue(k.template, form.contains("id: version"))
            if (k == Feedback.Kind.Bug) assertTrue(form.contains("id: device"))
        }
    }
}
