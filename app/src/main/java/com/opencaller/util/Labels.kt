package com.opencaller.util

import com.opencaller.data.CallerEntry
import com.opencaller.data.Categories

/** Wording for labels, kept in one pure place so it is unit-tested and the same everywhere. */
object Labels {
    /** Shown wherever a spam label is shown in detail (number sheet, expanded notification). */
    const val DISCLAIMER = "Labels can be wrong. Never threaten or harass a caller."

    /** Where a label came from. Only "user" means you reported it on this phone. */
    fun origin(source: String): String = when (source) {
        "user" -> "Reported by you"
        "example" -> "Example data (fictional)"
        "import" -> "From a list you imported"
        else -> "Reported by community"
    }

    /** "Verified" only for reviewed data; an imported file cannot make a number look verified. */
    fun trustedLabel(e: CallerEntry): String {
        val kind = if (e.category == Categories.GOVERNMENT) "Government" else "Business"
        return if (e.source == "community" || e.source == "example") "Verified $kind" else "$kind (not verified)"
    }

    fun spamTitle(e: CallerEntry): String =
        "Suspected Spam - ${Categories.label(e.category)} - ${reports(e.reportsCount)}"

    fun reports(n: Int): String = if (n == 1) "1 report" else "$n reports"
}
