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
 * Backup (Settings > Export): `{"format": "opencaller-backup", "version": 1, "numbers": [...],
 *   "blocked_numbers": [...], "blocked_categories": [...], "allowed_numbers": [...]}`
 */
object JsonCodec {

    const val BACKUP_FORMAT = "opencaller-backup"
    const val BACKUP_VERSION = 1

    data class ParseResult(val entries: List<CallerEntry>, val skipped: Int)

    data class Backup(
        val numbers: List<CallerEntry>,
        val blockedNumbers: List<String>,
        val blockedCategories: List<String>,
        val allowedNumbers: List<String>,
        val skipped: Int,
    )

    fun parseEntries(json: String, defaultSource: String, now: Long): ParseResult {
        val trimmed = json.trim()
        val array = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("numbers") ?: JSONArray()
            else -> throw IllegalArgumentException("Not a JSON list of numbers")
        }
        return parseArray(array, defaultSource, now)
    }

    private fun parseArray(array: JSONArray, defaultSource: String, now: Long): ParseResult {
        val out = LinkedHashMap<String, CallerEntry>()
        var skipped = 0
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i)
            if (o == null) { skipped++; continue }
            val number = PhoneNumbers.normalize(o.optString("number", ""))
            val category = o.optString("category", "").trim().lowercase()
            if (number.length < 3 || category.isEmpty() || !category.all { it.isLetterOrDigit() || it == '_' }) {
                skipped++; continue
            }
            val name = o.optString("name", "").trim().ifEmpty { Categories.label(category) }
            val entry = CallerEntry(
                number = number,
                name = name.take(MAX_NAME),
                category = category,
                reportsCount = o.optInt("reports_count", 0).coerceAtLeast(0),
                source = o.optString("source", "").trim().ifEmpty { defaultSource },
                lastUpdated = o.optLong("last_updated", now).takeIf { it > 0 } ?: now,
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
        return root.toString(2)
    }

    /** Accepts a full backup, or a plain number list (then only numbers are imported). */
    fun parseBackup(json: String, now: Long): Backup {
        val trimmed = json.trim()
        if (trimmed.startsWith("[")) {
            val r = parseArray(JSONArray(trimmed), "import", now)
            return Backup(r.entries, emptyList(), emptyList(), emptyList(), r.skipped)
        }
        val root = JSONObject(trimmed)
        val r = parseArray(root.optJSONArray("numbers") ?: JSONArray(), "import", now)
        fun strings(key: String, normalize: Boolean): List<String> {
            val a = root.optJSONArray(key) ?: return emptyList()
            return (0 until a.length()).mapNotNull { i ->
                val s = a.optString(i, "").trim()
                val v = if (normalize) PhoneNumbers.normalize(s) else s.lowercase()
                v.takeIf { it.isNotEmpty() }
            }.distinct()
        }
        return Backup(
            numbers = r.entries,
            blockedNumbers = strings("blocked_numbers", true),
            blockedCategories = strings("blocked_categories", false),
            allowedNumbers = strings("allowed_numbers", true),
            skipped = r.skipped,
        )
    }

    private const val MAX_NAME = 80
}
