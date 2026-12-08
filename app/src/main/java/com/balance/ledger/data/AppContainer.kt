package com.balance.ledger.data

import android.content.Context

/** Simple manual dependency container, created once by [com.balance.ledger.BalanceApp]. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val db by lazy { AppDatabase.build(appContext) }

    val ledger by lazy { LedgerRepository(db) }
    val todos by lazy { TodoRepository(db) }
    val expenses by lazy { ExpenseRepository(appContext, db.bankTxnDao(), settings) }
    val settings by lazy { SettingsRepository(appContext) }
    val contentResolver get() = appContext.contentResolver

    /** Flushes the write-ahead log into balance.db so a file copy contains everything. */
    fun checkpoint() {
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
    }

    fun closeDatabase() = db.close()
}
