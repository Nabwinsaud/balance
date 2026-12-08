package com.balance.ledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Formats copied from real alerts with account numbers and references replaced. */
class BankSmsTest {
    @Test
    fun nabilWithdrawal() {
        val t = BankSms.parse("NABIL_ALERT", "Dear Customer, Your 001##12345 has been withdrawn by NPR 12,000.00 on 08/12/2026 19:41:17, Remarks: ATM WDL -1234567- Download App: https://rebrand.ly/nBank", 0)!!
        assertEquals("Nabil", t.bank)
        assertFalse(t.credit)
        assertEquals(1_200_000L, t.amountMinor)
        assertEquals("ATM withdrawal", BankSms.label(t.remarks, t.credit))
        assertTrue(t.at > 0)
    }

    @Test
    fun nabilDepositAndEsewa() {
        val d = BankSms.parse("NABIL_ALERT", "Dear Customer, Your 001##12345 has been deposited by NPR 500.50 on 07/12/2026 10:00:00, Remarks: ESW DLA:N1W5SZKQ For A/C Balance: http://x", 0)!!
        assertTrue(d.credit)
        assertEquals(50_050L, d.amountMinor)
        assertEquals("eSewa", BankSms.label(d.remarks, d.credit))
    }

    @Test
    fun siddharthaTransferIn() {
        val t = BankSms.parse("SBL_Alert", "Dear NABIN, AC ###123456789, NPR 7,000.00 deposited on 07/12/2026 12:34:49 for Fund Trf frm NABIL BANK LTD -LAW:1234567 Siddhartha Bank", 0)!!
        assertEquals("Siddhartha", t.bank)
        assertTrue(t.credit)
        assertEquals("Transfer from Nabil Bank", BankSms.label(t.remarks, t.credit))
    }

    @Test
    fun prabhuAndAtmFee() {
        val p = BankSms.parse("PRBU_ALERT", "Dear NABIN, NPR 1,000.00 has been withdrawn from your A/C 012###34 on 11/11/2026 13:19:19. Rmk: 123456,654321,217 Thank You ! Prabhu Bank", 0)!!
        assertEquals("Prabhu", p.bank)
        assertFalse(p.credit)
        val fee = BankSms.parse("SBL_Alert", "Dear NABIN, AC ###123456789, NPR 15.00 withdrawn on 07/12/2026 12:36:55 for ATM Fee @ 'BHOLDHOKA Siddhartha Bank", 0)!!
        assertEquals("ATM fee", BankSms.label(fee.remarks, fee.credit))
    }

    @Test
    fun ignoresOtpsPromosAndPeople() {
        assertNull(BankSms.parse("NCHL-ALERT", "Your OTP is 123456 for connectIPS transaction of NPR 21000. Do not share OTP/Password with anyone.", 0))
        assertNull(BankSms.parse("Khalti", "Book your Bus Ticket via Khalti! Use promocode: X to get 2% upto Rs.100 Cashback.", 0))
        assertNull(BankSms.parse("NABIL_ALERT", "Your FoneLoan maturity date is on Dec 15, 2026. Kindly maintain balance of NPR 1,000.00", 0))
        assertNull(BankSms.parse("9800000000", "I deposited NPR 500.00 for you", 0))
    }

    @Test
    fun readableLabels() {
        assertEquals("QR payment", BankSms.label("MPAY FPQR,", false))
        assertEquals("Mobile banking transfer", BankSms.label("MPAY NABIL,", false))
        assertEquals("Transfer · Ram Sh", BankSms.label("ACCOUNTFT:RAM SH", false))
        assertEquals("QR · Dakshinkali Store", BankSms.label("QR Payment to DAKSHINKALI STORE.........", false))
        assertEquals("Wallet load", BankSms.label("NARBNPKA Fund load", false))
    }
}
