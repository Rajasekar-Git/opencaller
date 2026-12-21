package com.opencaller.util

/**
 * Turns the many ways an Indian number is written into one key for the local database.
 *
 *   "+91 98xxx xxxxx", "098xxxxxxxx", "0091-98xxx-xxxxx", "91 98xxx xxxxx", "98xxxxxxxx"
 *   all become "+9198xxxxxxxx".
 *
 * Non-Indian numbers that start with "+" (or "00") keep their country code: "+1 555 0100" -> "+15550100".
 * Anything else (short codes, landline without STD prefix) is kept as its digits only.
 * Pure Kotlin: no Android classes, so it is unit-tested on the JVM and costs microseconds per call.
 */
object PhoneNumbers {

    private const val INDIA = "91"

    fun normalize(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = buildString { for (c in trimmed) if (c in '0'..'9') append(c) }
        if (digits.isEmpty()) return ""

        // International form: "+<cc>..." or "00<cc>..."
        val international = when {
            hasPlus -> digits
            digits.startsWith("00") && digits.length > 4 -> digits.substring(2)
            else -> null
        }
        if (international != null) {
            return "+$international"
        }
        return when {
            // 0 + 10-digit national number (trunk prefix)
            digits.length == 11 && digits.startsWith("0") -> "+$INDIA${digits.substring(1)}"
            // 91 + 10 digits written without the plus
            digits.length == 12 && digits.startsWith(INDIA) -> "+$digits"
            // bare 10-digit number
            digits.length == 10 -> "+$INDIA$digits"
            else -> digits
        }
    }

    /**
     * Key for the Search screen. Accepts pasted text such as "+91 98765-43210", "tel:098765 43210",
     * non-breaking spaces or unicode dashes. Returns null when there are too few digits to be a number.
     */
    fun searchKey(query: String?): String? {
        if (query.isNullOrBlank()) return null
        val cleaned = query.trim().removePrefix("tel:").trim()
        val n = normalize(cleaned)
        return n.takeIf { it.count(Char::isDigit) >= 3 }
    }

    /** Last 10 digits, handy for matching numbers stored in other formats (e.g. the system call log). */
    fun lastTen(raw: String?): String {
        val n = normalize(raw).filter { it.isDigit() }
        return if (n.length > 10) n.takeLast(10) else n
    }

    /** "+919876543210" -> "+91 98765 43210" for display. Others are shown as stored. */
    fun pretty(normalized: String): String =
        if (normalized.length == 13 && normalized.startsWith("+91"))
            "+91 ${normalized.substring(3, 8)} ${normalized.substring(8)}"
        else normalized
}
