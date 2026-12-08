package com.balance.ledger.reminders

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.balance.ledger.BalanceApp
import com.balance.ledger.MainActivity
import com.balance.ledger.R
import com.balance.ledger.data.ReminderSound
import com.balance.ledger.data.Todo

/** To-dos with a time ring like an alarm: exact alarm → insistent full-screen notification. */
object Reminders {
    const val EXTRA_ID = "todo_id"
    const val SNOOZE_MS = 10 * 60_000L

    fun schedule(context: Context, todo: Todo) {
        val at = todo.remindAt
        if (todo.done || at == null || at <= System.currentTimeMillis()) return cancel(context, todo.id)
        val am = context.getSystemService(AlarmManager::class.java)
        val show = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        // setAlarmClock = exact, wakes the phone, survives Doze; shows the alarm icon in the status bar.
        am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), fireIntent(context, todo.id))
    }

    fun cancel(context: Context, id: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(fireIntent(context, id))
        stopRinging(context, id)
    }

    fun stopRinging(context: Context, id: Long) {
        context.getSystemService(NotificationManager::class.java).cancel(id.toInt())
    }

    /** After boot, app update or restore: alarms are lost, so set them again from the database. */
    suspend fun rescheduleAll(context: Context) {
        val todos = (context.applicationContext as BalanceApp).container.todos
        todos.upcomingReminders(System.currentTimeMillis()).forEach { schedule(context, it) }
    }

    fun ring(context: Context, todo: Todo, sound: ReminderSound) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val channelId = ensureChannel(nm, sound)
        val id = todo.id
        val full = PendingIntent.getActivity(
            context, id.toInt(),
            Intent(context, AlarmActivity::class.java).putExtra(EXTRA_ID, id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(todo.title)
            .setContentText(todo.description.ifBlank { "Reminder" })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(0, "Done", action(context, ReminderReceiver.ACTION_DONE, id))
            .addAction(0, "Snooze 10 min", action(context, ReminderReceiver.ACTION_SNOOZE, id))
            .addAction(0, "Dismiss", action(context, ReminderReceiver.ACTION_DISMISS, id))
            .build()
        n.flags = n.flags or Notification.FLAG_INSISTENT // keep ringing until handled
        nm.notify(id.toInt(), n)
    }

    private fun ensureChannel(nm: NotificationManager, sound: ReminderSound): String {
        // A channel's sound is fixed once created, so each sound gets its own channel.
        val id = "reminder_" + sound.name.lowercase()
        if (nm.getNotificationChannel(id) != null) return id
        val type = when (sound) {
            ReminderSound.ALARM -> RingtoneManager.TYPE_ALARM
            ReminderSound.RINGTONE -> RingtoneManager.TYPE_RINGTONE
            ReminderSound.NOTIFICATION -> RingtoneManager.TYPE_NOTIFICATION
        }
        val ch = NotificationChannel(id, "Reminders · ${sound.label}", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(
                RingtoneManager.getDefaultUri(type),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        nm.createNotificationChannel(ch)
        return id
    }

    private fun fireIntent(context: Context, id: Long) = PendingIntent.getBroadcast(
        context, id.toInt(),
        Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun action(context: Context, action: String, id: Long): PendingIntent = PendingIntent.getBroadcast(
        context, id.toInt() * 4 + listOf(ReminderReceiver.ACTION_DONE, ReminderReceiver.ACTION_SNOOZE, ReminderReceiver.ACTION_DISMISS).indexOf(action) + 1,
        Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
