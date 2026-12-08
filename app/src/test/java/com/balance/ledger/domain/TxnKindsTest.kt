package com.balance.ledger.domain

import com.balance.ledger.data.BankTxn
import org.junit.Assert.assertEquals
import org.junit.Test

class TxnKindsTest {
    private var nextId = 1L
    private fun t(credit: Boolean, rs: Long, minute: Long, remarks: String, bank: String = "Nabil") =
        BankTxn(id = nextId++, smsId = nextId, bank = bank, credit = credit, amountMinor = rs * 100, at = minute * 60_000, remarks = remarks, hidden = false)

    @Test
    fun todaysCase() {
        val esewa = t(false, 12_000, 0, "ESW DLA:N1XL2PKB")
        val cardless = t(false, 12_008, 20, "XP-NB-123-NB-X")
        val atm = t(false, 12_000, 36, "ATM WDL -123-")
        val k = TxnKinds.classify(listOf(esewa, cardless, atm))
        assertEquals(TxnKind.WALLET, k[esewa.id])
        assertEquals(TxnKind.SPEND, k[cardless.id])
        assertEquals(TxnKind.SPEND, k[atm.id])
    }

    @Test
    fun pairsTransferBetweenOwnAccounts() {
        val out = t(false, 7_000, 0, "MPAY NABIL,")
        val into = t(true, 7_000, 2, "Fund Trf frm NABIL BANK LTD -LAW:1", bank = "Siddhartha")
        val salary = t(true, 50_000, 3, "SALARY")
        val k = TxnKinds.classify(listOf(out, into, salary))
        assertEquals(TxnKind.TRANSFER, k[out.id])
        assertEquals(TxnKind.TRANSFER, k[into.id])
        assertEquals(TxnKind.INCOME, k[salary.id])
    }

    @Test
    fun noPairWhenTooFarApartOrUsedTwice() {
        val out1 = t(false, 1_000, 0, "MPAY NABIL,")
        val out2 = t(false, 1_000, 5, "MPAY NABIL,")
        val into = t(true, 1_000, 6, "Fund Trf frm NABIL BANK LTD", bank = "Siddhartha")
        val late = t(true, 2_000, 200, "Fund Trf frm NABIL BANK LTD", bank = "Siddhartha")
        val lateOut = t(false, 2_000, 0, "MPAY NABIL,")
        val k = TxnKinds.classify(listOf(out1, out2, into, late, lateOut))
        assertEquals(TxnKind.SPEND, k[out1.id])
        assertEquals(TxnKind.TRANSFER, k[out2.id])
        assertEquals(TxnKind.TRANSFER, k[into.id])
        assertEquals(TxnKind.INCOME, k[late.id])
        assertEquals(TxnKind.SPEND, k[lateOut.id])
    }
}
