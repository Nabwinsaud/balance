package com.balance.ledger.domain

import com.balance.ledger.data.BankTxn
import kotlin.math.abs

enum class TxnKind { SPEND, INCOME, TRANSFER, WALLET }

/**
 * Tells real spending apart from money you only moved:
 *  - WALLET: loads to / returns from eSewa, Khalti and similar (spending happens later, inside the wallet).
 *  - TRANSFER: money out of one account and the same amount into another within an hour (e.g. Nabil → Siddhartha).
 * Everything else is SPEND (money out) or INCOME (money in).
 */
object TxnKinds {
    private const val PAIR_WINDOW_MS = 60 * 60_000L
    private val WALLETS = setOf("eSewa", "Khalti", "Wallet load")

    fun classify(txns: List<BankTxn>): Map<Long, TxnKind> {
        val kinds = HashMap<Long, TxnKind>()
        txns.forEach { if (BankSms.label(it.remarks, it.credit) in WALLETS) kinds[it.id] = TxnKind.WALLET }
        // Pair money-out with money-in of the same amount, closest-in-time pairs first, each txn used once.
        val open = txns.filter { it.id !in kinds }
        val candidates = open.filter { !it.credit }.flatMap { out ->
            open.filter { it.credit && it.amountMinor == out.amountMinor && abs(it.at - out.at) <= PAIR_WINDOW_MS }.map { Triple(abs(it.at - out.at), out.id, it.id) }
        }.sortedBy { it.first }
        candidates.forEach { (_, outId, inId) ->
            if (outId !in kinds && inId !in kinds) {
                kinds[outId] = TxnKind.TRANSFER
                kinds[inId] = TxnKind.TRANSFER
            }
        }
        txns.forEach { kinds.putIfAbsent(it.id, if (it.credit) TxnKind.INCOME else TxnKind.SPEND) }
        return kinds
    }
}
