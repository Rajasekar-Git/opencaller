package com.opencaller.screening

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.opencaller.app
import com.opencaller.data.Categories
import com.opencaller.data.JsonCodec
import com.opencaller.util.PhoneNumbers
import kotlinx.coroutines.launch

/**
 * Handles Block / Report Spam / Not spam / Allow from the caller-ID notification. All local.
 * Not exported (see AndroidManifest.xml): only our own immutable, explicit PendingIntents reach it.
 */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val number = PhoneNumbers.normalize(intent.getStringExtra(EXTRA_NUMBER))
        if (!JsonCodec.isValidNumber(number)) return
        val pending = goAsync()
        val app = context.app
        app.appScope.launch {
            try {
                val repo = app.repository
                when (intent.action) {
                    ACTION_BLOCK -> repo.blockNumber(number)
                    ACTION_REPORT -> {
                        val category = repo.lookup(number)?.category?.takeIf { Categories.isSpam(it) }
                            ?: Categories.TELEMARKETING
                        repo.reportSpam(number, category)
                    }
                    ACTION_NOT_SPAM -> repo.markNotSpam(number)
                    ACTION_ALLOW -> repo.allowNumber(number)
                }
                context.getSystemService(NotificationManager::class.java)
                    .cancel(SpamNotifier.notificationId(number))
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_BLOCK = "com.opencaller.action.BLOCK"
        const val ACTION_REPORT = "com.opencaller.action.REPORT"
        const val ACTION_ALLOW = "com.opencaller.action.ALLOW"
        const val ACTION_NOT_SPAM = "com.opencaller.action.NOT_SPAM"
        const val EXTRA_NUMBER = "number"
    }
}
