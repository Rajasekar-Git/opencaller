package com.opencaller

import com.opencaller.data.Categories
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Rules for the shared data files (see CONTRIBUTING.md). Stricter than the in-app importer:
 * files in this repo are what every OpenCaller user gets, so a mistake hurts real people.
 */
object DataValidator {
    private val E164 = Regex("""^\+[1-9][0-9]{6,14}$""")
    /** +91 followed by 0 is never a dialable Indian number: safe for examples. */
    private const val FICTIONAL_PREFIX = "+910"
    private val SOURCES = setOf("example", "community")
    private val REQUIRED = listOf("number", "name", "category", "reports_count", "source", "last_updated")
    private const val MIN_TIMESTAMP = 946_684_800_000L

    fun validate(files: Map<String, String>, now: Long): List<String> {
        val errors = ArrayList<String>()
        val seen = HashMap<String, String>()
        for ((path, text) in files) {
            val array = try {
                val t = text.trim()
                if (t.startsWith("[")) JSONArray(t)
                else JSONObject(t).optJSONArray("numbers") ?: run { errors += "$path: no \"numbers\" array"; continue }
            } catch (e: JSONException) {
                errors += "$path: not valid JSON"; continue
            }
            for (i in 0 until array.length()) {
                val where = "$path[$i]"
                val o = array.optJSONObject(i) ?: run { errors += "$where: not an object"; null } ?: continue
                val missing = REQUIRED.filter { !o.has(it) }
                if (missing.isNotEmpty()) { errors += "$where: missing $missing"; continue }
                val number = o.optString("number")
                val category = o.optString("category")
                val source = o.optString("source")
                val reports = o.opt("reports_count")
                val updated = o.opt("last_updated")
                if (!E164.matches(number)) errors += "$where: number '$number' is not E.164 (+<country><number>, digits only)"
                if (category !in Categories.all) errors += "$where: category '$category' not in ${Categories.all}"
                if (source !in SOURCES) errors += "$where: source '$source' must be one of $SOURCES"
                if (o.optString("name").isBlank() || o.optString("name").length > 80) errors += "$where: name empty or > 80 chars"
                if (reports !is Int || reports < 0 || reports > 1_000_000) errors += "$where: reports_count must be 0..1000000"
                if (updated !is Number || updated.toLong() !in MIN_TIMESTAMP..(now + 86_400_000L)) {
                    errors += "$where: last_updated must be epoch millis between 2000 and now"
                }
                val fictional = number.startsWith(FICTIONAL_PREFIX)
                if (source == "example" && !fictional) errors += "$where: example entries must use the fictional +910 range"
                if (source != "example" && fictional) errors += "$where: fictional +910 numbers must have source \"example\""
                if (source == "community" && Categories.isSpam(category) && (reports as? Int ?: 0) < 2) {
                    errors += "$where: community spam entries need 2 independent reports or more"
                }
                seen.put(number, where)?.let { errors += "$where: duplicate of $it" }
            }
        }
        return errors
    }
}
