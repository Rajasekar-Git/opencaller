package com.opencaller

import com.opencaller.data.AllowedNumber
import com.opencaller.data.BlockRule
import com.opencaller.data.CallerEntry
import com.opencaller.data.Categories
import com.opencaller.data.JsonCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JsonCodecTest {
    private val now = 1_700_000_000_000L

    @Test fun parsesObjectFormAndNormalizes() {
        val json = """{"numbers":[
            {"number":"+91 00000 00101","name":"X","category":"loan_scam","reports_count":4,"source":"example","last_updated":1600000000000},
            {"number":"+91-00000-00102","category":"KYC_SCAM"}
        ]}"""
        val r = JsonCodec.parseEntries(json, "import", now)
        assertEquals(2, r.entries.size)
        assertEquals(0, r.skipped)
        val a = r.entries[0]
        assertEquals("+910000000101", a.number)
        assertEquals(4, a.reportsCount)
        assertEquals("example", a.source)
        assertEquals(1_600_000_000_000L, a.lastUpdated)
        val b = r.entries[1]
        assertEquals("+910000000102", b.number)
        assertEquals("kyc_scam", b.category)
        assertEquals("import", b.source)          // default source
        assertEquals(now, b.lastUpdated)          // default time
        assertEquals("KYC scam", b.name)          // default name = category label
    }

    @Test fun parsesTopLevelArray() {
        val r = JsonCodec.parseEntries("""[{"number":"+910000000401","category":"telemarketing"}]""", "x", now)
        assertEquals(1, r.entries.size)
    }

    @Test fun skipsInvalidRowsAndMergesDuplicates() {
        val json = """[
            {"number":"","category":"loan_scam"},
            {"number":"+910000000101"},
            {"number":"+910000000101","category":"loan_scam","reports_count":2},
            {"number":"+91 00000 00101","category":"loan_scam","reports_count":9},
            {"number":"+910000000103","category":"bad category!"},
            42
        ]"""
        val r = JsonCodec.parseEntries(json, "import", now)
        assertEquals(1, r.entries.size)
        assertEquals(9, r.entries[0].reportsCount)
        assertEquals(5, r.skipped)
    }

    @Test fun negativeReportsAreRejected() {
        val r = JsonCodec.parseEntries("""[{"number":"+910000000101","category":"loan_scam","reports_count":-3}]""", "x", now)
        assertEquals(0, r.entries.size)
        assertEquals(1, r.skipped)
    }

    @Test fun backupRoundTrip() {
        val numbers = listOf(CallerEntry("+910000000101", "A", "loan_scam", 3, "user", 1_600_000_000_000L))
        val rules = listOf(
            BlockRule(1, BlockRule.TYPE_NUMBER, "+910000000201", 1),
            BlockRule(2, BlockRule.TYPE_CATEGORY, Categories.PARCEL_SCAM, 1),
        )
        val allowed = listOf(AllowedNumber("+910000100101", 1))
        val json = JsonCodec.backupToJson(numbers, rules, allowed, now, "0.1.0", listOf("+910000000301"))
        val b = JsonCodec.parseBackup(json, now)
        assertEquals(numbers, b.numbers)   // a real backup may restore "user" (= reported by you)
        assertEquals(listOf("+910000000301"), b.notSpamNumbers)
        assertEquals(listOf("+910000000201"), b.blockedNumbers)
        assertEquals(listOf("parcel_scam"), b.blockedCategories)
        assertEquals(listOf("+910000100101"), b.allowedNumbers)
    }

    @Test fun bundledStarterDataIsFictionalAndValid() {
        for (name in listOf("spam_numbers.json", "business_numbers.json")) {
            val file = File("src/main/assets/data/$name")
            assertTrue("missing $file", file.exists())
            val r = JsonCodec.parseEntries(file.readText(), "example", now)
            assertTrue(r.entries.isNotEmpty())
            assertEquals(0, r.skipped)
            for (e in r.entries) {
                // +91 followed by 0 is not a dialable Indian number: guaranteed fictional.
                assertTrue("${e.number} must be in the fictional +910 range", e.number.startsWith("+910"))
                assertEquals("example", e.source)
                assertTrue("${e.category} unknown", e.category in Categories.all)
            }
        }
    }
}
