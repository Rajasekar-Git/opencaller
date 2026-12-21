package com.opencaller.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CallerDao {
    @Query("SELECT * FROM numbers WHERE number = :number LIMIT 1")
    suspend fun find(number: String): CallerEntry?

    @Query("SELECT * FROM numbers WHERE number = :number LIMIT 1")
    fun observe(number: String): Flow<CallerEntry?>

    /** Starter data never overwrites what the user already has. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entries: List<CallerEntry>): List<Long>

    @Upsert
    suspend fun upsert(entry: CallerEntry)

    @Upsert
    suspend fun upsertAll(entries: List<CallerEntry>)

    @Query("SELECT * FROM numbers ORDER BY number")
    suspend fun all(): List<CallerEntry>

    @Query("SELECT COUNT(*) FROM numbers")
    fun countFlow(): Flow<Int>

    @Query("SELECT MAX(last_updated) FROM numbers")
    fun lastUpdatedFlow(): Flow<Long?>

    @Query("DELETE FROM numbers WHERE number = :number")
    suspend fun delete(number: String)
}

@Dao
interface RuleDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBlock(rule: BlockRule): Long

    @Query("DELETE FROM block_rules WHERE type = :type AND value = :value")
    suspend fun removeBlock(type: String, value: String)

    @Query("SELECT EXISTS(SELECT 1 FROM block_rules WHERE type = :type AND value = :value)")
    suspend fun isBlocked(type: String, value: String): Boolean

    @Query("SELECT * FROM block_rules ORDER BY type, value")
    fun blockRulesFlow(): Flow<List<BlockRule>>

    @Query("SELECT * FROM block_rules")
    suspend fun blockRules(): List<BlockRule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun allow(allowed: AllowedNumber)

    @Query("DELETE FROM allowed_numbers WHERE number = :number")
    suspend fun disallow(number: String)

    @Query("SELECT EXISTS(SELECT 1 FROM allowed_numbers WHERE number = :number)")
    suspend fun isAllowed(number: String): Boolean

    @Query("SELECT * FROM allowed_numbers ORDER BY number")
    fun allowedFlow(): Flow<List<AllowedNumber>>

    @Query("SELECT * FROM allowed_numbers")
    suspend fun allowed(): List<AllowedNumber>
}

@Dao
interface BlockedLogDao {
    @Insert
    suspend fun insert(entry: BlockedLogEntry)

    @Query("SELECT COUNT(*) FROM blocked_log WHERE timestamp >= :since AND reason != 'silenced_unknown'")
    fun countSince(since: Long): Flow<Int>

    @Query("SELECT * FROM blocked_log ORDER BY timestamp DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<BlockedLogEntry>>

    @Query("DELETE FROM blocked_log")
    suspend fun clear()
}

@Dao
interface OverrideDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(o: LabelOverride)

    @Query("DELETE FROM label_overrides WHERE number = :number")
    suspend fun remove(number: String)

    @Query("SELECT EXISTS(SELECT 1 FROM label_overrides WHERE number = :number)")
    suspend fun has(number: String): Boolean

    @Query("SELECT number FROM label_overrides ORDER BY number")
    suspend fun all(): List<String>
}
