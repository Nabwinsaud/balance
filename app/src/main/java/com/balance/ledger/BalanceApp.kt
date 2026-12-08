package com.balance.ledger

import android.app.Application
import com.balance.ledger.data.AppContainer
import com.balance.ledger.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BalanceApp : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Cheap safety net: re-arm reminder alarms (lost after a restore or if the system dropped them).
        CoroutineScope(Dispatchers.IO).launch { runCatching { Reminders.rescheduleAll(this@BalanceApp) } }
    }
}
