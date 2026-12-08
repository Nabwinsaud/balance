package com.balance.ledger.domain

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** A money movement read from a bank SMS. Amounts are NPR paisa. */
data class BankSmsTxn(val bank: String, val credit: Boolean, val amountMinor: Long, val at: Long, val remarks: String)

/**
 * Reads Nepali bank alerts, e.g.
 *  Nabil:  "...has been withdrawn by NPR 12,000.00 on 08/12/2026 19:41:17, Remarks: ATM WDL ..."
 *  SBL:    "...NPR 7,000.00 deposited on 07/12/2026 12:34:49 for Fund Trf frm NABIL BANK LTD ..."
 *  Prabhu: "NPR 1,000.00 has been withdrawn from your A/C ... on 11/11/2026 13:19:19. Rmk: ..."
 * OTPs, promos and anything without withdrawn/deposited + an NPR amount are ignored.
 */
object BankSms {
    private val AMOUNT = Regex("""(?i)(?:NPR|Rs\.?)\s?([\d,]+(?:\.\d{1,2})?)""")
    private val DIRECTION = Regex("""(?i)\b(withdrawn|debited|deducted|deposited|credited)\b""")
    private val DATE = Regex("""(\d{2}/\d{2}/\d{4} \d{2}:\d{2}:\d{2})""")
    private val REMARKS = Regex("""(?is)(?:Remarks:|Rmk:|\bfor\b)\s*(.+)""")
    private val SKIP = Regex("""(?i)\b(otp|code|password|maturity|maintain)\b""")
    private val TAIL = Regex("""(?is)\s*(Download App|For A/C Balance|Thank You|https?://).*""")
    /** Bank sign-off at the very end ("... Siddhartha Bank"), not a bank named inside the remark. */
    private val SIGNOFF = Regex("""(?i)\s*\b(Siddhartha|Prabhu|Nabil|NIC Asia)\s+Bank\s*$""")
    private val DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")

    private val BANKS = mapOf("NABIL" to "Nabil", "SBL" to "Siddhartha", "PRBU" to "Prabhu", "NICA" to "NIC Asia",
        "IME" to "IME", "GBIME" to "Global IME", "NMB" to "NMB", "KUMARI" to "Kumari", "SANIMA" to "Sanima",
        "LAXMI" to "Laxmi Sunrise", "EVEREST" to "Everest", "NBL" to "Nepal Bank", "RBB" to "RBB", "MBL" to "Machhapuchchhre",
        "PRVU" to "Prabhu", "CITIZEN" to "Citizens", "SCB" to "Standard Chartered", "STANCHART" to "Standard Chartered")

    /** Only alphanumeric sender IDs (banks), never personal phone numbers. */
    fun isBankSender(address: String) = address.any { it.isLetter() }

    fun parse(address: String, body: String, smsDate: Long): BankSmsTxn? {
        if (!isBankSender(address) || SKIP.containsMatchIn(body)) return null
        val dir = DIRECTION.find(body) ?: return null
        val amount = AMOUNT.find(body) ?: return null
        val minor = runCatching { amount.groupValues[1].replace(",", "").toBigDecimal().movePointRight(2).longValueExact() }.getOrNull() ?: return null
        if (minor <= 0) return null
        val credit = dir.groupValues[1].lowercase() in setOf("deposited", "credited")
        val at = DATE.find(body)?.let {
            runCatching { LocalDateTime.parse(it.groupValues[1], DATE_FMT).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
        } ?: smsDate
        val afterDate = DATE.find(body)?.let { body.substring(it.range.last + 1) } ?: body.substring(dir.range.last + 1)
        val remarks = REMARKS.find(afterDate)?.groupValues?.get(1)?.let { SIGNOFF.replace(TAIL.replace(it, ""), "") }?.trim()?.trimEnd(',', '.', '-') ?: ""
        return BankSmsTxn(bankName(address), credit, minor, at, remarks)
    }

    fun bankName(address: String): String {
        val key = address.uppercase().substringBefore('_').substringBefore('-')
        return BANKS[key] ?: key.lowercase().replaceFirstChar { it.uppercase() }
    }

    /** Short human label for a remark, e.g. "ATM WDL -123-" → "ATM withdrawal". */
    fun label(remarks: String, credit: Boolean): String {
        val r = remarks.uppercase()
        return when {
            "ATM FEE" in r -> "ATM fee"
            "ATM" in r -> "ATM withdrawal"
            r.startsWith("ESW") || "ESEWA" in r -> "eSewa"
            "KHALTI" in r -> "Khalti"
            "FPQR" in r || "NQR" in r -> "QR payment"
            r.startsWith("QR PAYMENT TO") -> "QR · " + remarks.substring(14).trimEnd('.', ' ').titleCase()
            "FON:IBFT" in r || "FPY" in r || "FONEPAY" in r -> "Fonepay transfer"
            r.startsWith("MPAY") -> "Mobile banking transfer"
            r.startsWith("ACCOUNTFT:") -> "Transfer · " + remarks.substringAfter(':').trim().titleCase()
            "FUND LOAD" in r -> "Wallet load"
            "ASBA" in r || "IPO" in r -> "IPO / ASBA fee"
            "CARD FEE" in r -> "Card fee"
            "CITYREMIT" in r || "REMIT" in r -> "Remittance"
            "IPS" in r -> "connectIPS"
            "FUND TRF FRM" in r -> "Transfer from " + remarks.substringAfter("frm ", remarks.substringAfter("FRM ")).substringBefore(" -").trim().titleCase()
            "FUND TRF" in r || "TRF" in r -> "Bank transfer"
            remarks.isBlank() -> if (credit) "Deposit" else "Withdrawal"
            else -> remarks.replace(Regex("""\d{5,}"""), "").replace(Regex("""[-:]+\s*$"""), "").trim().take(40).ifBlank { if (credit) "Deposit" else "Withdrawal" }
        }
    }

    private fun String.titleCase() = lowercase().split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
        .replace(" Ltd", "").replace(" Limited", "")
}
