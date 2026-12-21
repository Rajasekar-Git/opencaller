package com.opencaller

import com.opencaller.data.CallerEntry
import com.opencaller.data.Categories
import com.opencaller.data.ReportLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportLogicTest {
    private val n = "+910000000999"

    @Test fun firstReportCreatesUserEntry() {
        val e = ReportLogic.applyReport(null, n, Categories.KYC_SCAM, 100)
        assertEquals(1, e.reportsCount)
        assertEquals("user", e.source)
        assertEquals(Categories.KYC_SCAM, e.category)
        assertEquals(100L, e.lastUpdated)
    }

    @Test fun reportIncrementsAndKeepsSpamCategory() {
        val existing = CallerEntry(n, "Loan", Categories.LOAN_SCAM, 2, "example", 1)
        val e = ReportLogic.applyReport(existing, n, Categories.TELEMARKETING, 200)
        assertEquals(3, e.reportsCount)
        assertEquals(Categories.LOAN_SCAM, e.category)
        assertEquals("Loan", e.name)
        assertEquals("example", e.source)
        assertEquals(200L, e.lastUpdated)
    }

    @Test fun reportingABusinessRelabelsIt() {
        val existing = CallerEntry(n, "Example Bank", Categories.BUSINESS, 0, "example", 1)
        val e = ReportLogic.applyReport(existing, n, Categories.KYC_SCAM, 2)
        assertEquals(Categories.KYC_SCAM, e.category)
        assertEquals(1, e.reportsCount)
    }

    @Test fun autoBlockOfferedOnlyAboveThree() {
        var e: CallerEntry? = null
        val offers = (1..5).map {
            e = ReportLogic.applyReport(e, n, Categories.LOAN_SCAM, it.toLong())
            ReportLogic.shouldOfferAutoBlock(e, alreadyBlocked = false)
        }
        assertEquals(listOf(false, false, false, true, true), offers)
    }

    @Test fun noAutoBlockOfferWhenAlreadyBlocked() {
        val e = CallerEntry(n, "x", Categories.LOAN_SCAM, 10, "user", 1)
        assertFalse(ReportLogic.shouldOfferAutoBlock(e, alreadyBlocked = true))
        assertTrue(ReportLogic.shouldOfferAutoBlock(e, alreadyBlocked = false))
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyNumberRejected() { ReportLogic.applyReport(null, "", Categories.LOAN_SCAM, 1) }
}
