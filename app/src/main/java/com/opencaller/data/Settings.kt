package com.opencaller.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Local settings in SharedPreferences (tiny, readable from the screening service without coroutines). */
class Settings(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("opencaller_settings", Context.MODE_PRIVATE)

    var callerIdEnabled: Boolean
        get() = prefs.getBoolean(KEY_CALLER_ID, true)
        set(v) = prefs.edit().putBoolean(KEY_CALLER_ID, v).apply()

    var spamBlockEnabled: Boolean
        get() = prefs.getBoolean(KEY_SPAM_BLOCK, true)
        set(v) = prefs.edit().putBoolean(KEY_SPAM_BLOCK, v).apply()

    var silenceUnknown: Boolean
        get() = prefs.getBoolean(KEY_SILENCE_UNKNOWN, false)
        set(v) = prefs.edit().putBoolean(KEY_SILENCE_UNKNOWN, v).apply()

    var seededVersion: Int
        get() = prefs.getInt(KEY_SEEDED, 0)
        set(v) = prefs.edit().putInt(KEY_SEEDED, v).apply()

    /** Emits on every settings change so Compose screens stay in sync. */
    fun changes(): Flow<Unit> = callbackFlow {
        val l = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
        prefs.registerOnSharedPreferenceChangeListener(l)
        trySend(Unit)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(l) }
    }

    companion object {
        private const val KEY_CALLER_ID = "caller_id_enabled"
        private const val KEY_SPAM_BLOCK = "spam_block_enabled"
        private const val KEY_SILENCE_UNKNOWN = "silence_unknown"
        private const val KEY_SEEDED = "seeded_version"
    }
}
