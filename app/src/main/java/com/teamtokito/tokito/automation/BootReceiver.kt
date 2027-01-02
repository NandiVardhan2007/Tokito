package com.teamtokito.tokito.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.teamtokito.tokito.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Alarms and web protection do not survive a reboot. Re-arms every reminder still to come, rings the ones missed in the
 * last day while the phone was off, and turns web protection back on.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pending = goAsync()
        val appContext = context.applicationContext
        com.teamtokito.tokito.net.DnsGuardService.restore(appContext)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getDatabase(appContext)
                val now = System.currentTimeMillis()
                val reminders = db.reminderDao().getUpcoming(now - 24 * 3_600_000L) // a reminder that rang has no row any more
                for (r in reminders) {
                    val title = db.taskDao().getTaskById(r.taskId)?.title ?: "Tokito Reminder"
                    ReminderScheduler.schedule(appContext, r.taskId, title, r.triggerTime)
                }
                Log.d("BootReceiver", "Re-armed ${reminders.size} reminders")
            } catch (t: Throwable) {
                Log.e("BootReceiver", "Failed to re-arm reminders: ${t.message}")
            } finally {
                pending.finish()
            }
        }
    }
}
