package com.opencaller.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import com.opencaller.util.PhoneNumbers

/** Reads the phone's own call log. Results stay in memory on the device; nothing is stored or sent. */
object CallLogReader {

    data class RecentCall(val number: String, val rawNumber: String, val type: Int, val date: Long, val durationSec: Long)

    fun hasPermission(context: Context) =
        context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    fun recent(context: Context, limit: Int = 200): List<RecentCall> {
        if (!hasPermission(context)) return emptyList()
        val out = ArrayList<RecentCall>()
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION),
            null, null,
            "${CallLog.Calls.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext() && out.size < limit) {
                val raw = c.getString(0) ?: ""
                out += RecentCall(PhoneNumbers.normalize(raw), raw, c.getInt(1), c.getLong(2), c.getLong(3))
            }
        }
        return out
    }

    /**
     * True if you have called this number, or answered a call from it (duration > 0).
     * That is our definition of "known" for "silence unknown callers" (no contacts permission needed).
     */
    fun hasTalkedTo(context: Context, normalized: String): Boolean {
        if (!hasPermission(context)) return false
        val tail = PhoneNumbers.lastTen(normalized)
        if (tail.length < 6) return false
        return try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER),
                "${CallLog.Calls.NUMBER} LIKE ? AND (${CallLog.Calls.TYPE} = ? OR ${CallLog.Calls.DURATION} > 0)",
                arrayOf("%$tail", CallLog.Calls.OUTGOING_TYPE.toString()),
                null,
            )?.use { c ->
                var found = false
                while (!found && c.moveToNext()) found = PhoneNumbers.lastTen(c.getString(0)) == tail
                found
            } ?: false
        } catch (e: SecurityException) {
            false
        }
    }
}
