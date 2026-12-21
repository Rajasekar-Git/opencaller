package com.opencaller.data

/** What happens when the user taps "Report spam". Pure, so it is unit-tested on the JVM. */
object ReportLogic {

    /** Offer auto-block once a number has MORE than this many reports. */
    const val AUTO_BLOCK_THRESHOLD = 3

    fun applyReport(existing: CallerEntry?, number: String, category: String, now: Long): CallerEntry {
        require(number.isNotEmpty()) { "number is empty" }
        if (existing == null) {
            return CallerEntry(
                number = number,
                name = Categories.label(category),
                category = category,
                reportsCount = 1,
                source = "user",
                lastUpdated = now,
            )
        }
        // A user report re-labels a trusted/other entry as the reported spam category.
        val relabel = !Categories.isSpam(existing.category)
        return existing.copy(
            category = if (relabel) category else existing.category,
            name = if (relabel) Categories.label(category) else existing.name,
            reportsCount = existing.reportsCount + 1,
            lastUpdated = now,
        )
    }

    fun shouldOfferAutoBlock(entry: CallerEntry, alreadyBlocked: Boolean): Boolean =
        !alreadyBlocked && entry.reportsCount > AUTO_BLOCK_THRESHOLD
}
