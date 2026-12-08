package com.balance.ledger.domain

import java.math.BigDecimal
import java.time.LocalDate

/** One row of Balance's own CSV export, from your point of view (gave = you gave). */
data class CsvRow(val date: LocalDate, val person: String, val gave: Boolean, val amountMinor: Long, val currency: String, val note: String)

data class CsvParse(val rows: List<CsvRow>, val badLines: Int)

/** Reads the file written by Settings → Export to CSV: date,person,type,amount,currency,note. */
object CsvImport {
    const val HEADER = "date,person,type,amount,currency,note"

    fun looksLikeExport(text: String) = text.trimStart('﻿').lineSequence().firstOrNull()?.trim()?.lowercase() == HEADER

    fun parse(text: String): CsvParse {
        val records = records(text.trimStart('﻿')).drop(1).filter { r -> r.any { it.isNotBlank() } }
        var bad = 0
        val rows = records.mapNotNull { f ->
            runCatching {
                val currency = Currencies.of(f[4].trim().uppercase())
                val minor = Money.toMinor(BigDecimal(f[3].trim()), currency)
                require(minor > 0 && f[1].isNotBlank())
                val gave = when (f[2].trim().lowercase()) {
                    "gave" -> true
                    "got" -> false
                    else -> error("type")
                }
                CsvRow(LocalDate.parse(f[0].trim()), f[1].trim(), gave, minor, currency.code, f.getOrElse(5) { "" })
            }.getOrElse { bad++; null }
        }
        return CsvParse(rows, bad)
    }

    /** Splits CSV into records, honouring "quoted, fields" with "" escapes and newlines inside quotes. */
    private fun records(text: String): List<List<String>> {
        val out = mutableListOf<List<String>>()
        var fields = mutableListOf<String>()
        val cur = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                quoted && ch == '"' && text.getOrNull(i + 1) == '"' -> { cur.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                !quoted && ch == ',' -> { fields.add(cur.toString()); cur.clear() }
                !quoted && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && text.getOrNull(i + 1) == '\n') i++
                    fields.add(cur.toString()); cur.clear()
                    out.add(fields); fields = mutableListOf()
                }
                else -> cur.append(ch)
            }
            i++
        }
        if (cur.isNotEmpty() || fields.isNotEmpty()) { fields.add(cur.toString()); out.add(fields) }
        return out
    }
}
