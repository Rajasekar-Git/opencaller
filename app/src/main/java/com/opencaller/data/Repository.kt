package com.opencaller.data

import android.content.Context
import com.opencaller.BuildConfig
import com.opencaller.util.PhoneNumbers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Single entry point to local data. Nothing here touches the network. */
class Repository(
    private val db: AppDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val callers = db.callerDao()
    private val rules = db.ruleDao()
    private val log = db.blockedLogDao()

    suspend fun lookup(rawNumber: String): CallerEntry? = callers.find(PhoneNumbers.normalize(rawNumber))
    fun observe(number: String): Flow<CallerEntry?> = callers.observe(number)

    data class ReportOutcome(val entry: CallerEntry, val offerAutoBlock: Boolean)

    suspend fun reportSpam(rawNumber: String, category: String): ReportOutcome {
        val number = PhoneNumbers.normalize(rawNumber)
        val updated = ReportLogic.applyReport(callers.find(number), number, category, clock())
        callers.upsert(updated)
        rules.disallow(number) // reporting overrides an earlier "Allow"
        val blocked = rules.isBlocked(BlockRule.TYPE_NUMBER, number)
        return ReportOutcome(updated, ReportLogic.shouldOfferAutoBlock(updated, blocked))
    }

    suspend fun blockNumber(rawNumber: String) {
        val number = PhoneNumbers.normalize(rawNumber)
        if (number.isEmpty()) return
        rules.addBlock(BlockRule(type = BlockRule.TYPE_NUMBER, value = number, createdAt = clock()))
        rules.disallow(number)
    }

    suspend fun unblockNumber(number: String) = rules.removeBlock(BlockRule.TYPE_NUMBER, number)

    suspend fun setCategoryBlocked(category: String, blocked: Boolean) {
        if (blocked) rules.addBlock(BlockRule(type = BlockRule.TYPE_CATEGORY, value = category, createdAt = clock()))
        else rules.removeBlock(BlockRule.TYPE_CATEGORY, category)
    }

    suspend fun allowNumber(rawNumber: String) {
        val number = PhoneNumbers.normalize(rawNumber)
        if (number.isEmpty()) return
        rules.allow(AllowedNumber(number, clock()))
        rules.removeBlock(BlockRule.TYPE_NUMBER, number)
    }

    suspend fun removeAllowed(number: String) = rules.disallow(number)

    suspend fun isNumberBlocked(number: String) = rules.isBlocked(BlockRule.TYPE_NUMBER, number)
    suspend fun isAllowed(number: String) = rules.isAllowed(number)
    suspend fun blockedCategories(): Set<String> =
        rules.blockRules().filter { it.type == BlockRule.TYPE_CATEGORY }.map { it.value }.toSet()

    fun blockRules(): Flow<List<BlockRule>> = rules.blockRulesFlow()
    fun allowed(): Flow<List<AllowedNumber>> = rules.allowedFlow()

    suspend fun logBlocked(number: String, reason: String) =
        log.insert(BlockedLogEntry(number = number, reason = reason, timestamp = clock()))

    fun blockedToday(): Flow<Int> = log.countSince(startOfToday())
    fun blockedLog(limit: Int = 100): Flow<List<BlockedLogEntry>> = log.recent(limit)
    suspend fun clearBlockedLog() = log.clear()

    fun totalNumbers(): Flow<Int> = callers.countFlow()
    fun lastUpdated(): Flow<Long?> = callers.lastUpdatedFlow()

    /** First launch: copy the bundled starter lists into Room. Existing rows are never overwritten. */
    suspend fun seedFromAssets(context: Context, settings: Settings) = withContext(Dispatchers.IO) {
        if (settings.seededVersion >= SEED_VERSION) return@withContext
        for (file in SEED_FILES) {
            val json = context.assets.open(file).bufferedReader().use { it.readText() }
            callers.insertIgnore(JsonCodec.parseEntries(json, "example", clock()).entries)
        }
        settings.seededVersion = SEED_VERSION
    }

    suspend fun exportJson(): String = JsonCodec.backupToJson(
        callers.all(), rules.blockRules(), rules.allowed(), clock(), BuildConfig.VERSION_NAME,
    )

    data class ImportSummary(val numbers: Int, val blocks: Int, val allowed: Int, val skipped: Int)

    suspend fun importJson(json: String): ImportSummary {
        val b = JsonCodec.parseBackup(json, clock())
        // Merge: keep the higher report count of what we have and what is imported.
        val merged = b.numbers.map { incoming ->
            val have = callers.find(incoming.number)
            if (have != null && have.reportsCount > incoming.reportsCount) incoming.copy(reportsCount = have.reportsCount)
            else incoming
        }
        callers.upsertAll(merged)
        b.blockedNumbers.forEach { blockNumber(it) }
        b.blockedCategories.forEach { setCategoryBlocked(it, true) }
        b.allowedNumbers.forEach { allowNumber(it) }
        return ImportSummary(merged.size, b.blockedNumbers.size + b.blockedCategories.size, b.allowedNumbers.size, b.skipped)
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        timeInMillis = clock()
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    companion object {
        const val SEED_VERSION = 1
        val SEED_FILES = listOf("data/spam_numbers.json", "data/business_numbers.json")
    }
}
