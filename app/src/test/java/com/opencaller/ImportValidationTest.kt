package com.opencaller

import com.opencaller.data.JsonCodec
import com.opencaller.data.JsonCodec.ImportException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream

/** JSON from a user-picked file is untrusted: limits, validation, no crashes. */
class ImportValidationTest {
    private val now = 1_766_275_200_000L

    private fun parse(json: String) = JsonCodec.parseEntries(json, "import", now)

    private fun assertRefused(json: String) {
        try {
            JsonCodec.parseBackup(json, now); fail("expected ImportException")
        } catch (e: ImportException) { /* ok */ }
    }

    @Test fun malformedJsonIsAPlainErrorNotACrash() {
        listOf("", "   ", "{", "[", "nope", "{\"numbers\":[", "[{]", "\u0000\u0001", "<xml/>").forEach(::assertRefused)
    }

    @Test fun absurdNestingDoesNotCrash() {
        assertRefused("[".repeat(200_000) + "]".repeat(200_000))
        assertRefused("{\"numbers\":" + "[".repeat(200_000))
    }

    @Test fun oversizeFileIsRefused() {
        val big = "[" + " ".repeat(JsonCodec.MAX_IMPORT_BYTES) + "]"
        assertRefused(big)
    }

    @Test fun readLimitedStopsAtTheLimit() {
        assertEquals("abc", JsonCodec.readLimited(ByteArrayInputStream("abc".toByteArray()), 10))
        try {
            JsonCodec.readLimited(ByteArrayInputStream(ByteArray(11)), 10); fail()
        } catch (e: ImportException) { /* ok */ }
    }

    @Test fun tooManyEntriesIsRefused() {
        val row = """{"number":"+910000000101","category":"loan_scam"}"""
        val json = "[" + List(JsonCodec.MAX_ENTRIES + 1) { row }.joinToString(",") + "]"
        assertRefused(json)
        val blocked = """{"format":"opencaller-backup","version":1,"blocked_numbers":[""" +
            List(JsonCodec.MAX_ENTRIES + 1) { "\"+910000000101\"" }.joinToString(",") + "]}"
        assertRefused(blocked)
    }

    @Test fun newerBackupVersionIsRefused() =
        assertRefused("""{"format":"opencaller-backup","version":99,"numbers":[]}""")

    @Test fun objectWithoutNumbersIsNotOurFile() = assertRefused("""{"hello":"world"}""")

    @Test fun badNumbersAreSkipped() {
        val r = parse("""[
            {"number":"12","category":"loan_scam"},
            {"number":"+1234567890123456","category":"loan_scam"},
            {"number":"abc","category":"loan_scam"},
            {"number":919876543210,"category":"loan_scam"},
            {"number":["+910000000101"],"category":"loan_scam"},
            {"number":"+910000000101","category":"loan_scam"}
        ]""")
        assertEquals(listOf("+910000000101"), r.entries.map { it.number })
        assertEquals(5, r.skipped)
    }

    @Test fun onlyKnownCategories() {
        val r = parse("""[
            {"number":"+910000000101","category":"politician"},
            {"number":"+910000000102","category":"ex_partner"},
            {"number":"+910000000103","category":"loan_scam"}
        ]""")
        assertEquals(1, r.entries.size)
        assertEquals(2, r.skipped)
    }

    @Test fun absurdReportCountsAreRejected() {
        val r = parse("""[
            {"number":"+910000000101","category":"loan_scam","reports_count":-1},
            {"number":"+910000000102","category":"loan_scam","reports_count":999999999999},
            {"number":"+910000000103","category":"loan_scam","reports_count":1.5},
            {"number":"+910000000104","category":"loan_scam","reports_count":"lots"},
            {"number":"+910000000105","category":"loan_scam","reports_count":12}
        ]""")
        assertEquals(listOf(12), r.entries.map { it.reportsCount })
        assertEquals(4, r.skipped)
    }

    @Test fun absurdTimestampsBecomeNow() {
        val r = parse("""[
            {"number":"+910000000101","category":"loan_scam","last_updated":4102444800000},
            {"number":"+910000000102","category":"loan_scam","last_updated":-5},
            {"number":"+910000000103","category":"loan_scam","last_updated":1700000000000}
        ]""")
        assertEquals(listOf(now, now, 1_700_000_000_000L), r.entries.map { it.lastUpdated })
    }

    @Test fun namesAreCleanedAndCut() {
        val r = parse("""[{"number":"+910000000101","category":"loan_scam",
            "name":"Bank\u202E\u0000\n   of   ${"x".repeat(200)}"}]""")
        val name = r.entries.single().name
        assertFalse(name.contains('\u202E'))
        assertFalse(name.contains('\u0000'))
        assertFalse(name.contains('\n'))
        assertTrue(name.startsWith("Bank of x"))
        assertEquals(80, name.length)
    }

    @Test fun unknownOrUserSourceFromSharedListBecomesImport() {
        val r = parse("""[
            {"number":"+910000000101","category":"loan_scam","source":"user"},
            {"number":"+910000000102","category":"loan_scam","source":"police"},
            {"number":"+910000000103","category":"loan_scam","source":"community"}
        ]""")
        assertEquals(listOf("import", "import", "community"), r.entries.map { it.source })
    }

    @Test fun backupListsAreValidated() {
        val b = JsonCodec.parseBackup("""{"format":"opencaller-backup","version":1,"numbers":[],
            "blocked_numbers":["+910000000201","x",5,"+910000000201"],
            "blocked_categories":["kyc_scam","DROP TABLE","business"],
            "allowed_numbers":["1"]}""", now)
        assertEquals(listOf("+910000000201"), b.blockedNumbers)
        assertEquals(listOf("kyc_scam", "business"), b.blockedCategories)
        assertTrue(b.allowedNumbers.isEmpty())
        assertEquals(4, b.skipped)
    }
}
