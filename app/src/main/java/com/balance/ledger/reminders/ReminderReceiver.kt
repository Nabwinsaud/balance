package com.balance.ledger.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.balance.ledger.BalanceApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handle(context.applicationContext, intent)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handle(context: Context, intent: Intent) {
        val container = (context as BalanceApp).container
        val id = intent.getLongExtra(Reminders.EXTRA_ID, -1)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Reminders.rescheduleAll(context)
            ACTION_FIRE -> {
                val todo = container.todos.get(id) ?: return
                if (!todo.done) Reminders.ring(context, todo, container.settings.reminderSound.first())
            }
            ACTION_DISMISS -> {
                Reminders.stopRinging(context, id)
                // Clear the time so the bell disappears; the to-do itself stays.
                container.todos.get(id)?.let { container.todos.save(it.copy(remindAt = null)) }
            }
            ACTION_DONE -> {
                Reminders.stopRinging(context, id)
                container.todos.get(id)?.let { container.todos.save(it.copy(done = true, completedAt = System.currentTimeMillis())) }
            }
            ACTION_SNOOZE -> {
                Reminders.stopRinging(context, id)
                container.todos.get(id)?.let {
                    val snoozed = container.todos.save(it.copy(remindAt = System.currentTimeMillis() + Reminders.SNOOZE_MS))
                    Reminders.schedule(context, snoozed)
                }
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.balance.ledger.REMINDER_FIRE"
        const val ACTION_DISMISS = "com.balance.ledger.REMINDER_DISMISS"
        const val ACTION_DONE = "com.balance.ledger.REMINDER_DONE"
        const val ACTION_SNOOZE = "com.balance.ledger.REMINDER_SNOOZE"
    }
}
