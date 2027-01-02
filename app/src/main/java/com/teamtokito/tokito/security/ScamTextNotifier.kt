package com.teamtokito.tokito.security

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.teamtokito.tokito.MainActivity
import com.teamtokito.tokito.R
import com.teamtokito.tokito.TokitoWidgetProvider
import com.teamtokito.tokito.sync.SyncCrypto
import com.teamtokito.tokito.trace.Campaign
import com.teamtokito.tokito.ui.T

/**
 * Heads-up alert for a message whose wording looks like a scam, in plain words, with Block, Not a scam and Listen.
 * The message itself is never shown; only the kind of scam and the sender's name are.
 */
object ScamTextNotifier {
    private const val TAG = "ScamTextNotifier"
    private const val CHANNEL_ID = "tokito_scamtext"

    fun notificationId(senderKey: String) = ("scam" + senderKey).hashCode()

    private fun action(context: Context, name: String, senderKey: String, spoken: String = "", extras: Intent.() -> Unit = {}): PendingIntent = PendingIntent.getBroadcast(
        context, (name + senderKey).hashCode(),
        Intent(context, LinkAlertReceiver::class.java).setAction(name).apply(extras)
            .putExtra(LinkAlertReceiver.EXTRA_SENDER_KEY, senderKey).putExtra(LinkAlertReceiver.EXTRA_REASON, spoken),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** [text] goes along for "Not a scam" only when the user switched on saving wrong warnings. */
    fun show(context: Context, senderKey: String, sender: String, kind: String, text: String, traceId: String, notifId: Int) {
        val body = T.s(R.string.nt_sm_body, kind)
        post(context, notificationId(senderKey), T.s(R.string.nt_sm_title, sender), body) {
            addAction(0, context.getString(R.string.sm_block), action(context, LinkAlertReceiver.SCAM_BLOCK, senderKey))
            addAction(0, context.getString(R.string.sm_not_scam), action(context, LinkAlertReceiver.SCAM_FALSE, senderKey) {
                putExtra(LinkAlertReceiver.EXTRA_INDICATOR, SyncCrypto.indicator(text)).putExtra(LinkAlertReceiver.EXTRA_TRACE, traceId).putExtra(LinkAlertReceiver.EXTRA_NOTIF, notifId)
                if (ThreatReview.saves(context)) putExtra(LinkAlertReceiver.EXTRA_TEXT, text)
            })
            addAction(0, context.getString(R.string.lg_listen), action(context, LinkAlertReceiver.SCAM_LISTEN, senderKey, body))
        }
    }

    /** A message joined a campaign: say what links them, and open the evidence on tap. */
    fun showCampaign(context: Context, campaign: Campaign) {
        val body = T.s(R.string.nt_tc_body, campaign.evidence.keys.joinToString(", ") { it.value })
        val key = "campaign" + campaign.sightings.first().id
        val open = PendingIntent.getActivity(
            context, key.hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(TokitoWidgetProvider.EXTRA_WIDGET_ACTION, TokitoWidgetProvider.VALUE_TRACE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        post(context, notificationId(key), T.s(R.string.nt_tc_title, campaign.sightings.size), body) {
            setContentIntent(open)
            addAction(0, T.s(R.string.nt_tc_open), open)
            addAction(0, context.getString(R.string.lg_listen), action(context, LinkAlertReceiver.SCAM_LISTEN, key, body))
        }
    }

    private fun post(context: Context, id: Int, title: String, body: String, extras: NotificationCompat.Builder.() -> Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) { Log.w(TAG, "POST_NOTIFICATIONS not granted; dropping a scam alert"); return }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) { Log.w(TAG, "Notifications disabled; dropping a scam alert"); return }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, T.s(R.string.nt_sm_channel), NotificationManager.IMPORTANCE_HIGH)
                .apply { description = T.s(R.string.nt_sm_channel_d) }
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_tokito)
            .setColor(0xFF9C8CFF.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .apply(extras)
            .build()
        try { manager.notify(id, notification) } catch (e: SecurityException) { Log.w(TAG, "Could not post scam alert", e) }
    }
}
