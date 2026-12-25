package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.ui.feedback.FeedbackInfo
import com.safemode.safekeepingforxc2.ui.feedback.IssueKind
import com.safemode.safekeepingforxc2.ui.feedback.device
import com.safemode.safekeepingforxc2.ui.feedback.githubIssueUrl
import com.safemode.safekeepingforxc2.ui.feedback.mailtoUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackLinksTest {

    private val info = FeedbackInfo("1.0.0", 1, false, null, "16", 36, "google", "Pixel 8")

    @Test
    fun `the mail link names this app and encodes spaces`() {
        val uri = info.mailtoUri()
        assertTrue(uri, uri.startsWith("mailto:") && "Safekeeping%20for%20XC2" in uri)
        assertFalse(uri, '+' in uri)
    }

    @Test
    fun `an issue link carries the version and device`() {
        val url = info.githubIssueUrl("https://example.test/repo", IssueKind.Bug)
        assertTrue(url, url.startsWith("https://example.test/repo/issues/new?template=bug_report.yml"))
        assertTrue(url, "device=Google%20Pixel%208" in url)
        assertEquals("Google Pixel 8", info.device)
    }
}
