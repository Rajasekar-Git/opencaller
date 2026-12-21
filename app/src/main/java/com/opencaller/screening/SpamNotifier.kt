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
import com.opencaller.util.Labels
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

    /** Expanded text of the spam notification: number, where the label came from, disclaimer. */
    fun spamDetail(e: CallerEntry): String =
        "${PhoneNumbers.pretty(e.number)} - ${Labels.origin(e.source)}\n${Labels.DISCLAIMER}"

    fun showSpam(context: Context, e: CallerEntry) {
        val title = Labels.spamTitle(e)
        val n = builder(context, title, "${PhoneNumbers.pretty(e.number)} - ${Labels.origin(e.source)}")
            .setStyle(Notification.BigTextStyle().bigText(spamDetail(e)))
            .setColor(0xFFD32F2F.toInt())
            .addAction(action(context, e.number, NotificationActionReceiver.ACTION_BLOCK, "Block"))
            .addAction(action(context, e.number, NotificationActionReceiver.ACTION_REPORT, "Report Spam"))
            .addAction(action(context, e.number, NotificationActionReceiver.ACTION_NOT_SPAM, "Not spam"))
            .build()
        post(context, e.number, n)
    }

    fun showTrusted(context: Context, e: CallerEntry) {
        val n = builder(context, "${e.name} - ${Labels.trustedLabel(e)}", PhoneNumbers.pretty(e.number))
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
            // Lock screen shows only "Incoming call screened", not the number or label.
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(
                Notification.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_shield)
                    .setContentTitle("Incoming call screened by OpenCaller")
                    .build(),
            )

    private fun action(context: Context, number: String, act: String, label: String): Notification.Action {
        // Explicit (our own receiver class) + FLAG_IMMUTABLE: no other app can redirect or fill it in.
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
