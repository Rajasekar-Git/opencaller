package com.opencaller.data

import com.opencaller.util.PhoneNumbers
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads and writes the OpenCaller JSON formats. Uses org.json (built into Android), so no extra library.
 *
 * Number list (the files in assets/data, community files): either a top-level array of entries or
 * `{"numbers": [ ... ]}`. Each entry:
 *   {"number": "+91 00000 00101", "name": "...", "category": "loan_scam",
 *    "reports_count": 12, "source": "example", "last_updated": 1766275200000}
 * Only "number" and "category" are required.
 *
 * Files come from the user's file picker, so everything is treated as untrusted:
 *  - at most [MAX_IMPORT_BYTES] bytes and [MAX_ENTRIES] entries per list (bigger files are refused),
 *  - numbers must have 3..15 digits (E.164 limit), categories must be one of [Categories.all],
 *  - absurd values (negative or huge report counts) make the row skipped,
 *  - timestamps outside 2000-01-01 .. now+1 day are replaced by "now",
 *  - names lose control / bidi-override characters and are cut to 80 chars,
 *  - unknown "source" values become "import"; a plain list can never claim "user" (= reported by you),
 *  - malformed JSON (or absurd nesting) raises [ImportException] with a plain message, never a crash.
 *
 * Backup (Settings > Export): `{"format": "opencaller-backup", "version": 1, "numbers": [...],
 *   "blocked_numbers": [...], "blocked_categories": [...], "allowed_numbers": [...]}`
 */
object JsonCodec {

    const val BACKUP_FORMAT = "opencaller-backup"
    const val BACKUP_VERSION = 1

    const val MAX_IMPORT_BYTES = 5 * 1024 * 1024
    const val MAX_ENTRIES = 50_000
    const val MAX_REPORTS = 1_000_000
    const val MAX_DIGITS = 15
    const val MIN_DIGITS = 3
    /** 2000-01-01T00:00:00Z */
    const val MIN_TIMESTAMP = 946_684_800_000L
    private const val DAY_MS = 86_400_000L

    /** Sources a data file may carry. Anything else becomes "import". */
    val KNOWN_SOURCES = setOf("example", "community", "user", "import")

    /** A user-facing reason the file was refused. The message never echoes file content. */
    class ImportException(message: String) : Exception(message)

    data class ParseResult(val entries: List<CallerEntry>, val skipped: Int)

    data class Backup(
        val numbers: List<CallerEntry>,
        val blockedNumbers: List<String>,
        val blockedCategories: List<String>,
        val allowedNumbers: List<String>,
        val skipped: Int,
        /** Numbers the user marked "Not spam / wrong label". */
        val notSpamNumbers: List<String> = emptyList(),
    )

    /**
     * Parses a number list. [allowUserSource] is true only for the app's own starter data / backups:
     * a shared list must not be able to make an entry look like "Reported by you".
     */
    fun parseEntries(json: String, defaultSource: String, now: Long, allowUserSource: Boolean = false): ParseResult {
        val trimmed = checkSize(json).trim()
        val array = safely {
            when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("numbers") ?: JSONArray()
                else -> throw ImportException("This is not an OpenCaller JSON file")
            }
        }
        return parseArray(array, defaultSource, now, allowUserSource)
    }

    /** Reads at most [max] bytes as UTF-8; a bigger file is refused instead of filling memory. */
    fun readLimited(input: java.io.InputStream, max: Int = MAX_IMPORT_BYTES): String {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (out.size() + n > max) throw ImportException("File is too big (max ${max / 1024 / 1024} MB)")
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun checkSize(json: String): String {
        if (json.length > MAX_IMPORT_BYTES) throw ImportException("File is too big (max ${MAX_IMPORT_BYTES / 1024 / 1024} MB)")
        return json
    }

    /** org.json errors (and StackOverflowError from absurd nesting) become a plain ImportException. */
    private inline fun <T> safely(block: () -> T): T = try {
        block()
    } catch (e: ImportException) {
        throw e
    } catch (e: org.json.JSONException) {
        throw ImportException("The file is not valid JSON")
    } catch (e: StackOverflowError) {
        throw ImportException("The file is not valid JSON")
    }

    /** Digits-only length check on a normalized number: 3..15 digits, optional leading "+". */
    fun isValidNumber(normalized: String): Boolean {
        val digits = if (normalized.startsWith("+")) normalized.substring(1) else normalized
        return digits.length in MIN_DIGITS..MAX_DIGITS && digits.all { it in '0'..'9' }
    }

    /** Removes control and invisible formatting characters (e.g. right-to-left override) used for spoofing. */
    fun cleanText(s: String, max: Int): String = buildString {
        for (c in s) {
            val t = Character.getType(c)
            if (t == Character.CONTROL.toInt() || t == Character.FORMAT.toInt()) continue
            if (Character.isISOControl(c)) continue
            append(c)
        }
    }.trim().replace(Regex("\\s+"), " ").take(max)

    private fun parseArray(array: JSONArray, defaultSource: String, now: Long, allowUserSource: Boolean): ParseResult {
        if (array.length() > MAX_ENTRIES) throw ImportException("Too many numbers in one file (max $MAX_ENTRIES)")
        val out = LinkedHashMap<String, CallerEntry>()
        var skipped = 0
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i)
            if (o == null) { skipped++; continue }
            val rawNumber = o.opt("number") as? String ?: ""
            val number = PhoneNumbers.normalize(rawNumber.take(64))
            val category = (o.opt("category") as? String ?: "").trim().lowercase()
            if (!isValidNumber(number) || category !in Categories.all) {
                skipped++; continue
            }
            val reports = o.opt("reports_count").let { v ->
                when (v) {
                    null, JSONObject.NULL -> 0L
                    is Number -> if (v.toDouble() == v.toLong().toDouble()) v.toLong() else -1L
                    else -> -1L
                }
            }
            if (reports !in 0..MAX_REPORTS.toLong()) { skipped++; continue }
            val name = cleanText(o.opt("name") as? String ?: "", MAX_NAME).ifEmpty { Categories.label(category) }
            var source = cleanText(o.opt("source") as? String ?: "", 20).lowercase().ifEmpty { defaultSource }
            if (source !in KNOWN_SOURCES || (source == "user" && !allowUserSource)) source = "import"
            val ts = (o.opt("last_updated") as? Number)?.toLong()
            val entry = CallerEntry(
                number = number,
                name = name,
                category = category,
                reportsCount = reports.toInt(),
                source = source,
                lastUpdated = ts?.takeIf { it in MIN_TIMESTAMP..(now + DAY_MS) } ?: now,
            )
            // Duplicates inside one file: keep the one with more reports.
            val prev = out[number]
            if (prev == null || entry.reportsCount >= prev.reportsCount) out[number] = entry
            if (prev != null) skipped++
        }
        return ParseResult(out.values.toList(), skipped)
    }

    fun entryToJson(e: CallerEntry): JSONObject = JSONObject()
        .put("number", e.number)
        .put("name", e.name)
        .put("category", e.category)
        .put("reports_count", e.reportsCount)
        .put("source", e.source)
        .put("last_updated", e.lastUpdated)

    fun backupToJson(
        numbers: List<CallerEntry>,
        rules: List<BlockRule>,
        allowed: List<AllowedNumber>,
        now: Long,
        appVersion: String,
        notSpam: List<String> = emptyList(),
    ): String {
        val root = JSONObject()
            .put("format", BACKUP_FORMAT)
            .put("version", BACKUP_VERSION)
            .put("app_version", appVersion)
            .put("exported_at", now)
            .put("numbers", JSONArray().apply { numbers.forEach { put(entryToJson(it)) } })
            .put("blocked_numbers", JSONArray(rules.filter { it.type == BlockRule.TYPE_NUMBER }.map { it.value }))
            .put("blocked_categories", JSONArray(rules.filter { it.type == BlockRule.TYPE_CATEGORY }.map { it.value }))
            .put("allowed_numbers", JSONArray(allowed.map { it.number }))
            .put("not_spam_numbers", JSONArray(notSpam))
        return root.toString(2)
    }

    /**
     * Accepts a full backup, or a plain number list (then only numbers are imported).
     * Only a file marked `"format": "opencaller-backup"` may restore entries with source "user".
     * Throws [ImportException] for anything that is not usable.
     */
    fun parseBackup(json: String, now: Long): Backup {
        val trimmed = checkSize(json).trim()
        return safely {
            when {
                trimmed.startsWith("[") -> {
                    val r = parseArray(JSONArray(trimmed), "import", now, allowUserSource = false)
                    Backup(r.entries, emptyList(), emptyList(), emptyList(), r.skipped)
                }
                trimmed.startsWith("{") -> parseBackupObject(JSONObject(trimmed), now)
                else -> throw ImportException("This is not an OpenCaller JSON file")
            }
        }
    }

    private fun parseBackupObject(root: JSONObject, now: Long): Backup {
        val isBackup = root.opt("format") == BACKUP_FORMAT
        if (isBackup && root.optInt("version", 0) > BACKUP_VERSION) {
            throw ImportException("This backup is from a newer OpenCaller. Please update the app.")
        }
        if (!root.has("numbers") && !isBackup) throw ImportException("This is not an OpenCaller JSON file")
        val r = parseArray(root.optJSONArray("numbers") ?: JSONArray(), "import", now, allowUserSource = isBackup)
        var skipped = r.skipped
        fun numbers(key: String): List<String> {
            val a = root.optJSONArray(key) ?: return emptyList()
            if (a.length() > MAX_ENTRIES) throw ImportException("Too many numbers in one file (max $MAX_ENTRIES)")
            return (0 until a.length()).mapNotNull { i ->
                val v = PhoneNumbers.normalize((a.opt(i) as? String ?: "").take(64))
                if (isValidNumber(v)) v else { skipped++; null }
            }.distinct()
        }
        val blockedNumbers = numbers("blocked_numbers")
        val allowedNumbers = numbers("allowed_numbers")
        val notSpam = numbers("not_spam_numbers")
        val categories = root.optJSONArray("blocked_categories")?.let { a ->
            (0 until minOf(a.length(), 100)).mapNotNull { i ->
                val c = (a.opt(i) as? String ?: "").trim().lowercase()
                if (c in Categories.all) c else { skipped++; null }
            }.distinct()
        } ?: emptyList()
        return Backup(
            numbers = r.entries,
            blockedNumbers = blockedNumbers,
            blockedCategories = categories,
            allowedNumbers = allowedNumbers,
            skipped = skipped,
            notSpamNumbers = notSpam,
        )
    }

    private const val MAX_NAME = 80
}
