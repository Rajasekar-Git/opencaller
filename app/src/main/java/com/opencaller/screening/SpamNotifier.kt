package com.opencaller.screening

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.app.Notification
import com.opencaller.R
import com.opencaller.data.CallerEntry
import com.opencaller.data.Categories
import com.opencaller.util.PhoneNumbers

/** Heads-up notification shown while the phone rings. Used instead of a draw-over-apps overlay. */
object SpamNotifier {
    const val CHANNEL_ID = "caller_id"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val ch = NotificationChannel(CHANNEL_ID, "Caller ID", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Shows who is calling: suspected spam or a known business."
            setSound(null, null) // the ringtone is already playing
            enableVibration(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    fun notificationId(number: String) = number.hashCode()

    fun showSpam(context: Context, e: CallerEntry) {
        val title = "Suspected Spam - ${Categories.label(e.category)} - Reported ${e.reportsCount} times"
        val n = builder(context, title, PhoneNumbers.pretty(e.number))
            .setColor(0xFFD32F2F.toInt())
            .addAction(action(context, e.number, NotificationActionReceiver.ACTION_BLOCK, "Block"))
            .addAction(action(context, e.number, NotificationActionReceiver.ACTION_REPORT, "Report Spam"))
            .addAction(action(context, e.number, NotificationActionReceiver.ACTION_ALLOW, "Allow"))
            .build()
        post(context, e.number, n)
    }

    fun showTrusted(context: Context, e: CallerEntry) {
        val label = if (e.category == Categories.GOVERNMENT) "Verified Government" else "Verified Business"
        val n = builder(context, "${e.name} - $label", PhoneNumbers.pretty(e.number))
            .setColor(0xFF2E7D32.toInt())
            .setTimeoutAfter(60_000)
            .build()
        post(context, e.number, n)
    }

    private fun builder(context: Context, title: String, text: String): Notification.Builder =
        Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(Notification.CATEGORY_CALL)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)

    private fun action(context: Context, number: String, act: String, label: String): Notification.Action {
        val intent = Intent(context, NotificationActionReceiver::class.java)
            .setAction(act)
            .putExtra(NotificationActionReceiver.EXTRA_NUMBER, number)
        val pi = PendingIntent.getBroadcast(
            context, (act + number).hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(null, label, pi).build()
    }

    private fun post(context: Context, number: String, n: Notification) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        context.getSystemService(NotificationManager::class.java).notify(notificationId(number), n)
    }
}
