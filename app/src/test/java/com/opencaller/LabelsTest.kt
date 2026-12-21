package com.opencaller

import com.opencaller.data.CallerEntry
import com.opencaller.data.Categories
import com.opencaller.screening.SpamNotifier
import com.opencaller.util.Labels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelsTest {
    private fun e(category: String, source: String, reports: Int = 3) =
        CallerEntry("+910000000101", "Name", category, reports, source, 1)

    @Test fun originSaysWhoReportedIt() {
        assertEquals("Reported by you", Labels.origin("user"))
        assertEquals("Reported by community", Labels.origin("community"))
        assertEquals("From a list you imported", Labels.origin("import"))
        assertEquals("Example data (fictional)", Labels.origin("example"))
    }

    @Test fun disclaimerWording() =
        assertEquals("Labels can be wrong. Never threaten or harass a caller.", Labels.DISCLAIMER)

    @Test fun spamNotificationDetailHasOriginAndDisclaimer() {
        val text = SpamNotifier.spamDetail(e(Categories.KYC_SCAM, "community"))
        assertTrue(text.contains("Reported by community"))
        assertTrue(text.contains(Labels.DISCLAIMER))
        assertTrue(SpamNotifier.spamDetail(e(Categories.KYC_SCAM, "user")).contains("Reported by you"))
    }

    @Test fun spamTitle() {
        assertEquals("Suspected Spam - KYC scam - 1 report", Labels.spamTitle(e(Categories.KYC_SCAM, "user", 1)))
        assertEquals("Suspected Spam - Loan scam - 14 reports", Labels.spamTitle(e(Categories.LOAN_SCAM, "community", 14)))
    }

    @Test fun importedFileCannotMakeANumberLookVerified() {
        assertEquals("Verified Business", Labels.trustedLabel(e(Categories.BUSINESS, "community")))
        assertEquals("Verified Government", Labels.trustedLabel(e(Categories.GOVERNMENT, "example")))
        assertEquals("Government (not verified)", Labels.trustedLabel(e(Categories.GOVERNMENT, "import")))
        assertEquals("Business (not verified)", Labels.trustedLabel(e(Categories.BUSINESS, "user")))
    }
}
