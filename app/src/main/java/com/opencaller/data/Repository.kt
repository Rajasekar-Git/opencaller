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
    private val overrides = db.overrideDao()

    /**
     * The label to use on this phone: the stored entry, unless the user marked the number
     * "Not spam / wrong label" and the stored label is a spam one (then: no label).
     */
    suspend fun lookup(rawNumber: String): CallerEntry? {
        val number = PhoneNumbers.normalize(rawNumber)
        val e = callers.find(number) ?: return null
        return if (Categories.isSpam(e.category) && overrides.has(number)) null else e
    }

    /** The stored entry, ignoring "Not spam" (for the number sheet, which shows both). */
    suspend fun lookupStored(rawNumber: String): CallerEntry? = callers.find(PhoneNumbers.normalize(rawNumber))

    suspend fun isMarkedNotSpam(number: String): Boolean = overrides.has(PhoneNumbers.normalize(number))

    /** "Not spam / wrong label": hides any spam label for this number on this phone. Local only. */
    suspend fun markNotSpam(rawNumber: String) {
        val number = PhoneNumbers.normalize(rawNumber)
        if (number.isEmpty()) return
        overrides.add(LabelOverride(number, clock()))
    }

    suspend fun undoNotSpam(rawNumber: String) = overrides.remove(PhoneNumbers.normalize(rawNumber))
    fun observe(number: String): Flow<CallerEntry?> = callers.observe(number)

    data class ReportOutcome(val entry: CallerEntry, val offerAutoBlock: Boolean)

    suspend fun reportSpam(rawNumber: String, category: String): ReportOutcome {
        val number = PhoneNumbers.normalize(rawNumber)
        val updated = ReportLogic.applyReport(callers.find(number), number, category, clock())
        callers.upsert(updated)
        rules.disallow(number) // reporting overrides an earlier "Allow"
        overrides.remove(number) // ... and an earlier "Not spam"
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
        callers.all(), rules.blockRules(), rules.allowed(), clock(), BuildConfig.VERSION_NAME, overrides.all(),
    )

    data class ImportSummary(val numbers: Int, val blocks: Int, val allowed: Int, val skipped: Int)

    /**
     * What an import would do, computed BEFORE anything is written, so the app can ask the user first.
     * [changed] counts numbers that already exist here and would get a different label;
     * [keptYours] counts numbers you reported yourself, which an import never overwrites.
     */
    data class ImportPreview(
        val backup: JsonCodec.Backup,
        val newNumbers: Int,
        val changed: Int,
        val keptYours: Int,
    ) {
        val blockRules get() = backup.blockedNumbers.size + backup.blockedCategories.size
        val allowed get() = backup.allowedNumbers.size
        val isEmpty get() = backup.numbers.isEmpty() && blockRules == 0 && allowed == 0 && backup.notSpamNumbers.isEmpty()
    }

    /** Parses and validates; writes nothing. Throws [JsonCodec.ImportException] for unusable files. */
    suspend fun previewImport(json: String): ImportPreview {
        val b = JsonCodec.parseBackup(json, clock())
        var new = 0; var changed = 0; var yours = 0
        for (e in b.numbers) {
            val have = callers.find(e.number)
            when {
                have == null -> new++
                have.source == "user" && e.source != "user" -> yours++
                have.category != e.category || have.name != e.name -> changed++
            }
        }
        return ImportPreview(b, new, changed, yours)
    }

    /** Writes a previewed import. Only call after the user confirmed. */
    suspend fun applyImport(p: ImportPreview): ImportSummary {
        val b = p.backup
        val merged = b.numbers.mapNotNull { incoming ->
            val have = callers.find(incoming.number)
            when {
                have == null -> incoming
                // Never let a shared list overwrite what you reported yourself.
                have.source == "user" && incoming.source != "user" -> null
                // Keep the higher report count of what we have and what is imported.
                have.reportsCount > incoming.reportsCount -> incoming.copy(reportsCount = have.reportsCount)
                else -> incoming
            }
        }
        callers.upsertAll(merged)
        b.blockedNumbers.forEach { blockNumber(it) }
        b.blockedCategories.forEach { setCategoryBlocked(it, true) }
        b.allowedNumbers.forEach { allowNumber(it) }
        b.notSpamNumbers.forEach { markNotSpam(it) }
        return ImportSummary(merged.size, p.blockRules, b.allowedNumbers.size, b.skipped + p.keptYours)
    }

    /** Preview + apply in one go (tests and non-interactive use). */
    suspend fun importJson(json: String): ImportSummary = applyImport(previewImport(json))

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        timeInMillis = clock()
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    companion object {
        const val SEED_VERSION = 1
        val SEED_FILES = listOf("data/spam_numbers.json", "data/business_numbers.json")
    }
}
