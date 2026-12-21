package com.opencaller

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Validates every shared data file (JSON files in app/src/main/assets/data and, if present, data).
 * CI runs this on every pull request: a PR that adds a bad entry cannot be merged green.
 */
class DataFilesTest {
    private val now = System.currentTimeMillis()

    private fun dataFiles(): List<File> =
        listOf("app/src/main/assets/data", "data").map(ProjectFiles::file).filter { it.isDirectory }
            .flatMap { d -> d.listFiles { f -> f.extension == "json" }!!.toList() }
            .sortedBy { it.path }

    @Test fun allDataFilesAreValid() {
        val files = dataFiles()
        assertTrue("no data files found", files.isNotEmpty())
        val errors = DataValidator.validate(files.associate { it.relativeTo(ProjectFiles.root).path to it.readText() }, now)
        assertTrue("Data file problems:\n" + errors.joinToString("\n"), errors.isEmpty())
    }

    // ---- the validator itself catches each kind of mistake

    private fun errorsFor(vararg entries: String): List<String> =
        DataValidator.validate(mapOf("x.json" to """{"numbers":[${entries.joinToString(",")}]}"""), now)

    private fun row(
        number: String = "+910000000101", category: String = "loan_scam", source: String = "example",
        reports: Int = 3, name: String = "Example", extra: String = "",
    ) = """{"number":"$number","name":"$name","category":"$category","reports_count":$reports,
            "source":"$source","last_updated":1766275200000$extra}"""

    private fun assertError(contains: String, errors: List<String>) =
        assertTrue("expected '$contains' in $errors", errors.any { it.contains(contains) })

    @Test fun goodRowsPass() {
        assertEquals(emptyList<String>(), errorsFor(row(), row(number = "+919876543210", source = "community", reports = 2)))
    }

    @Test fun rejectsBadNumbers() {
        assertError("E.164", errorsFor(row(number = "98765 43210")))
        assertError("E.164", errorsFor(row(number = "+91987654321012345")))
        assertError("E.164", errorsFor(row(number = "+0123456789")))
    }

    @Test fun rejectsUnknownCategory() = assertError("category", errorsFor(row(category = "politician")))

    @Test fun rejectsDuplicates() = assertError("duplicate", errorsFor(row(), row()))

    @Test fun duplicatesAcrossFilesToo() {
        val r = row()
        val errs = DataValidator.validate(mapOf("a.json" to "[$r]", "b.json" to "[$r]"), now)
        assertError("duplicate", errs)
    }

    @Test fun rejectsMissingFields() {
        assertError("missing", errorsFor("""{"number":"+910000000101","category":"loan_scam"}"""))
    }

    @Test fun rejectsUnknownSource() = assertError("source", errorsFor(row(source = "user")))

    @Test fun fictionalRangeOnlyForExamples() {
        assertError("fictional", errorsFor(row(number = "+910000000101", source = "community")))
        assertError("fictional", errorsFor(row(number = "+919876543210", source = "example")))
    }

    @Test fun communitySpamNeedsTwoReports() =
        assertError("2 independent reports", errorsFor(row(number = "+919876543210", source = "community", reports = 1)))

    @Test fun rejectsAbsurdValues() {
        assertError("reports_count", errorsFor(row(reports = -1)))
        assertError("last_updated", errorsFor(row().replace("1766275200000", "99999999999999")))
    }

    @Test fun rejectsMalformedFile() = assertError("not valid JSON", DataValidator.validate(mapOf("x.json" to "{"), now))
}
