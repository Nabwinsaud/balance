package com.balance.ledger.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import com.balance.ledger.domain.BankSms
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Expenses read from bank SMS on the phone. Nothing leaves the device; only parsed fields are stored. */
class ExpenseRepository(
    private val context: Context,
    private val dao: BankTxnDao,
    private val settings: SettingsRepository,
) {
    fun visible(): Flow<List<BankTxn>> = dao.observeVisible()
    fun hiddenCount(): Flow<Int> = dao.observeHiddenCount()
    suspend fun setHidden(id: Long, hidden: Boolean) = dao.setHidden(id, hidden)
    suspend fun unhideAll() = dao.unhideAll()

    fun hasPermission() = context.checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /** Reads inbox SMS newer than the last scan, keeps bank transactions. Returns how many were added. */
    suspend fun scan(): Int {
        if (!hasPermission()) return 0
        // Empty table (first run, or after restoring an older backup): read the whole inbox again.
        val since = if (dao.count() == 0) 0L else settings.smsScannedUntil.first()
        val found = mutableListOf<BankTxn>()
        var newest = since
        context.contentResolver.query(
            Uri.parse("content://sms/inbox"), arrayOf("_id", "address", "body", "date"),
            "date > ?", arrayOf(since.toString()), "date ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val date = c.getLong(3)
                newest = maxOf(newest, date)
                val address = c.getString(1) ?: continue
                if (!BankSms.isBankSender(address)) continue // never look at personal messages
                val t = BankSms.parse(address, c.getString(2) ?: continue, date) ?: continue
                found += BankTxn(smsId = c.getLong(0), bank = t.bank, credit = t.credit, amountMinor = t.amountMinor, at = t.at, remarks = t.remarks, hidden = false)
            }
        }
        val added = if (found.isEmpty()) 0 else dao.insertAll(found).count { it != -1L }
        if (newest > since) settings.setSmsScannedUntil(newest)
        return added
    }
}
