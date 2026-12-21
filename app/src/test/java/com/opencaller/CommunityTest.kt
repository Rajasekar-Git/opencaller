package com.opencaller

import com.opencaller.util.Community
import com.opencaller.util.OWNER_GITHUB
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunityTest {
    @Test fun titleAndBody() {
        assertEquals("Suggest number: +91 00000 00101 (Loan scam)", Community.issueTitle("+910000000101", "loan_scam"))
        val body = Community.issueBody("+910000000101", "loan_scam", 4)
        assertTrue(body.contains("`loan_scam`"))
        assertTrue(body.contains("Reports on my phone:** 4"))
    }

    @Test fun ownerIsSet() = assertEquals("Rajasekar-Git", OWNER_GITHUB)
}
