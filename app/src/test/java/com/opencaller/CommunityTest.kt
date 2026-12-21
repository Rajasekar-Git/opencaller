package com.opencaller

import com.opencaller.util.Community
import com.opencaller.util.OWNER_GITHUB
import com.opencaller.util.SafeUrls
import com.opencaller.util.WebSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI
import java.net.URLDecoder

class CommunityTest {
    @Test fun title() {
        assertEquals("Suggest number: +91 00000 00101 (Loan scam)", Community.issueTitle("+910000000101", "loan_scam"))
    }

    @Test fun ownerIsSet() = assertEquals("Rajasekar-Git", OWNER_GITHUB)

    private fun query(url: String): Map<String, String> =
        URI(url).rawQuery.split("&").associate {
            val (k, v) = it.split("=", limit = 2)
            k to URLDecoder.decode(v, "UTF-8")
        }

    @Test fun issueUrlUsesSuggestFormAndEncodesFields() {
        val url = Community.newIssueUrl("+910000000101", "loan_scam", 4)
        assertTrue(url.startsWith("https://github.com/Rajasekar-Git/opencaller/issues/new?"))
        val q = query(url)
        assertEquals("suggest_number.yml", q["template"])
        assertEquals("+91 00000 00101", q["number"])   // "+" and spaces survive encoding
        assertEquals("loan_scam", q["category"])
        assertEquals("4", q["local_reports"])
        assertTrue(SafeUrls.isAllowed(url))
    }

    @Test fun hostileInputCannotEscapeTheQuery() {
        // Numbers are normalized before they get here, but the builders must still encode anything.
        val url = Community.newIssueUrl("+91&template=evil#x", "loan_scam\"><script>", 1)
        val q = query(url)
        assertEquals("suggest_number.yml", q["template"])
        assertFalse(url.contains("<") || url.contains("\"") || url.contains("#"))
        val g = WebSearch.googleUrl("1&q=evil#frag")
        assertEquals("https://www.google.com/search?q=1%26q%3Devil%23frag", g)
        assertTrue(SafeUrls.isAllowed(g))
    }

    @Test fun googleUrlIsHttpsAndEncoded() {
        assertEquals("https://www.google.com/search?q=%2B91+00000+00101", WebSearch.googleUrl("+910000000101"))
    }

    @Test fun safeUrlsAllowOnlyGoogleSearchAndThisRepo() {
        assertTrue(SafeUrls.isAllowed("https://www.google.com/search?q=1"))
        assertTrue(SafeUrls.isAllowed("https://github.com/Rajasekar-Git/opencaller/issues/new?x=1"))
        listOf(
            "http://www.google.com/search?q=1",                       // not https
            "https://www.google.com.evil.example/search?q=1",         // look-alike host
            "https://evil.example/?u=https://www.google.com/search",
            "https://www.google.com/url?q=https://evil.example",      // open redirect path
            "https://github.com/someone-else/opencaller/issues/new",
            "https://user@github.com/Rajasekar-Git/opencaller/issues/new",
            "https://github.com:8443/Rajasekar-Git/opencaller/issues/new",
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "file:///sdcard/x",
            "not a url at all",
            "",
        ).forEach { assertFalse(it, SafeUrls.isAllowed(it)) }
    }
}
