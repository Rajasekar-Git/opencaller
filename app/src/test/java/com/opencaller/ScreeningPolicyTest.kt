package com.opencaller

import com.opencaller.data.CallerEntry
import com.opencaller.data.Categories
import com.opencaller.screening.Notice
import com.opencaller.screening.ScreeningInput
import com.opencaller.screening.ScreeningPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreeningPolicyTest {
    private val n = "+910000000101"
    private val spam = CallerEntry(n, "x", Categories.LOAN_SCAM, 5, "example", 1)
    private val biz = CallerEntry(n, "Example Bank", Categories.BUSINESS, 0, "example", 1)

    private fun input(
        entry: CallerEntry? = null, number: String = n, allowed: Boolean = false, blocked: Boolean = false,
        cats: Set<String> = emptySet(), callerId: Boolean = true, spamBlock: Boolean = true,
        silence: Boolean = false, known: Boolean = false,
    ) = ScreeningInput(number, entry, allowed, blocked, cats, callerId, spamBlock, silence, known)

    @Test fun unknownNumberDoesNothing() = assertEquals(ScreeningPolicy.decide(input()).notice, Notice.NONE)

    @Test fun spamShowsNotificationButIsNotRejected() {
        val d = ScreeningPolicy.decide(input(spam))
        assertEquals(Notice.SPAM, d.notice)
        assertFalse(d.reject)
        assertNull(d.logReason)
    }

    @Test fun businessShowsVerified() = assertEquals(Notice.TRUSTED, ScreeningPolicy.decide(input(biz)).notice)

    @Test fun callerIdOffShowsNothing() {
        assertEquals(Notice.NONE, ScreeningPolicy.decide(input(spam, callerId = false)).notice)
        assertEquals(Notice.NONE, ScreeningPolicy.decide(input(biz, callerId = false)).notice)
    }

    @Test fun blockedNumberRejectedAndLogged() {
        val d = ScreeningPolicy.decide(input(blocked = true))
        assertTrue(d.reject)
        assertEquals(ScreeningPolicy.REASON_NUMBER, d.logReason)
    }

    @Test fun blockedCategoryRejected() {
        val d = ScreeningPolicy.decide(input(spam, cats = setOf(Categories.LOAN_SCAM)))
        assertTrue(d.reject)
        assertEquals("category:loan_scam", d.logReason)
    }

    @Test fun spamBlockingOffDoesNotReject() =
        assertFalse(ScreeningPolicy.decide(input(spam, blocked = true, cats = setOf(Categories.LOAN_SCAM), spamBlock = false)).reject)

    @Test fun allowedBeatsBlock() {
        val d = ScreeningPolicy.decide(input(spam, allowed = true, blocked = true, silence = true))
        assertFalse(d.reject); assertFalse(d.silence); assertEquals(Notice.NONE, d.notice)
    }

    @Test fun silenceUnknownSilencesButNeverRejects() {
        val d = ScreeningPolicy.decide(input(silence = true))
        assertTrue(d.silence); assertFalse(d.reject)
        assertEquals(ScreeningPolicy.REASON_SILENCED, d.logReason)
    }

    @Test fun silenceSkipsPeopleFromCallLogAndBusinesses() {
        assertFalse(ScreeningPolicy.decide(input(silence = true, known = true)).silence)
        assertFalse(ScreeningPolicy.decide(input(biz, silence = true)).silence)
    }

    @Test fun silenceAlsoAppliesToSpam() {
        val d = ScreeningPolicy.decide(input(spam, silence = true))
        assertTrue(d.silence); assertEquals(Notice.SPAM, d.notice)
    }

    @Test fun privateNumber() {
        assertFalse(ScreeningPolicy.decide(input(number = "")).silence)
        assertTrue(ScreeningPolicy.decide(input(number = "", silence = true)).silence)
    }
}
