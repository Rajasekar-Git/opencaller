package com.opencaller.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One known number. [number] is always the output of PhoneNumbers.normalize. */
@Entity(tableName = "numbers")
data class CallerEntry(
    @PrimaryKey val number: String,
    val name: String,
    val category: String,
    @ColumnInfo(name = "reports_count") val reportsCount: Int,
    /** "example" (starter data), "user" (reported on this phone), "import" (from a JSON file), "community". */
    val source: String,
    /** Epoch millis. */
    @ColumnInfo(name = "last_updated") val lastUpdated: Long,
)

@Entity(
    tableName = "block_rules",
    indices = [Index(value = ["type", "value"], unique = true)],
)
data class BlockRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** [TYPE_NUMBER] or [TYPE_CATEGORY]. */
    val type: String,
    val value: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
) {
    companion object {
        const val TYPE_NUMBER = "number"
        const val TYPE_CATEGORY = "category"
    }
}

/** Numbers the user said "Allow" to: never flagged, never blocked, never silenced. */
@Entity(tableName = "allowed_numbers")
data class AllowedNumber(
    @PrimaryKey val number: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * "Not spam / wrong label": the user says a shared (or their own) spam label is wrong for this number.
 * Stored on this phone only; wins over any spam label from starter data, imports or community lists.
 */
@Entity(tableName = "label_overrides")
data class LabelOverride(
    @PrimaryKey val number: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "blocked_log", indices = [Index("timestamp")])
data class BlockedLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    /** "number", "category:<id>" or "silenced_unknown". */
    val reason: String,
    val timestamp: Long,
)

object Categories {
    const val LOAN_SCAM = "loan_scam"
    const val KYC_SCAM = "kyc_scam"
    const val PARCEL_SCAM = "parcel_scam"
    const val TELEMARKETING = "telemarketing"
    const val BUSINESS = "business"
    const val GOVERNMENT = "government"

    val all = listOf(LOAN_SCAM, KYC_SCAM, PARCEL_SCAM, TELEMARKETING, BUSINESS, GOVERNMENT)
    val spam = setOf(LOAN_SCAM, KYC_SCAM, PARCEL_SCAM, TELEMARKETING)
    /** Categories a user can pick when reporting spam. */
    val reportable = listOf(LOAN_SCAM, KYC_SCAM, PARCEL_SCAM, TELEMARKETING)

    fun isSpam(category: String) = category in spam
    fun isTrusted(category: String) = category == BUSINESS || category == GOVERNMENT

    fun label(category: String): String = when (category) {
        LOAN_SCAM -> "Loan scam"
        KYC_SCAM -> "KYC scam"
        PARCEL_SCAM -> "Parcel / courier scam"
        TELEMARKETING -> "Telemarketing"
        BUSINESS -> "Business"
        GOVERNMENT -> "Government"
        else -> category.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}
