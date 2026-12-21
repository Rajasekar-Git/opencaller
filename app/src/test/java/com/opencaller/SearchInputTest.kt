package com.opencaller

import com.opencaller.util.PhoneNumbers
import com.opencaller.util.WebSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What users paste into Search, and the "Search on the web" link. */
class SearchInputTest {
    private val canonical = "+919876543210"

    @Test fun pastedFormsAllNormalize() {
        listOf(
            "+91 98765 43210",
            "+91-98765-43210",
            "+91 (98765) 43210",
            "098765-43210",
            "98765 43210",
            "  +91 98765 43210  ",
            "+91\u00A098765\u00A043210",   // non-breaking spaces (copied from chat apps)
            "+91\u201198765\u201343210",   // unicode hyphen / en dash
            "tel:+919876543210",
            "tel:09876543210",
            "0091 98765 43210",
        ).forEach { assertEquals("input: '$it'", canonical, PhoneNumbers.searchKey(it)) }
    }

    @Test fun tooShortOrEmptyIsNull() {
        assertNull(PhoneNumbers.searchKey(""))
        assertNull(PhoneNumbers.searchKey("   "))
        assertNull(PhoneNumbers.searchKey("12"))
        assertNull(PhoneNumbers.searchKey("hello"))
    }

    @Test fun shortCodesStillSearchable() = assertEquals("1909", PhoneNumbers.searchKey("1909"))

    @Test fun searchQueryRoundTripsThroughPrettyForm() =
        assertEquals(canonical, PhoneNumbers.searchKey(PhoneNumbers.pretty(canonical)))

    @Test fun googleUrlEncodesPrettyNumber() {
        val url = WebSearch.googleUrl(canonical)
        assertEquals("https://www.google.com/search?q=%2B91+98765+43210", url)
        assertTrue(url.startsWith("https://www.google.com/"))
    }
}
