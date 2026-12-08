package com.balance.ledger.domain

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/** One shared entry, from the sender's point of view: gave = sender gave money. */
data class SharedEntry(val date: LocalDate, val gave: Boolean, val amountMinor: Long, val note: String)

/** What a QR code carries: who sent it, the currency, and every entry with that person. */
data class SharedLedger(val senderName: String, val currency: String, val entries: List<SharedEntry>)

/**
 * Packs a ledger into a short text for a QR code: "BAL1:" + base64url(deflate(tab-separated lines)).
 * Line 1 = sender \t currency; then date \t G|R \t amountMinor \t note per entry.
 */
object ShareCode {
    private const val PREFIX = "BAL1:"

    fun encode(ledger: SharedLedger): String {
        val text = buildString {
            append(clean(ledger.senderName)).append('\t').append(ledger.currency)
            ledger.entries.forEach { e ->
                append('\n').append(e.date).append('\t').append(if (e.gave) 'G' else 'R')
                    .append('\t').append(e.amountMinor).append('\t').append(clean(e.note))
            }
        }
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(deflate(text.toByteArray()))
    }

    /** Null when the text isn't a Balance code or is damaged. */
    fun decode(code: String): SharedLedger? = runCatching {
        require(code.startsWith(PREFIX))
        val lines = String(inflate(Base64.getUrlDecoder().decode(code.removePrefix(PREFIX)))).split('\n')
        val (name, currency) = lines.first().split('\t').let { it[0] to it[1] }
        val entries = lines.drop(1).map { line ->
            val f = line.split('\t', limit = 4)
            val amount = f[2].toLong()
            require(amount > 0)
            SharedEntry(LocalDate.parse(f[0]), f[1] == "G", amount, f.getOrElse(3) { "" })
        }
        require(name.isNotBlank() && currency.isNotBlank())
        SharedLedger(name, currency, entries)
    }.getOrNull()

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').trim()

    private fun deflate(bytes: ByteArray): ByteArray {
        val d = Deflater(Deflater.BEST_COMPRESSION).apply { setInput(bytes); finish() }
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return out.toByteArray()
    }

    private fun inflate(bytes: ByteArray): ByteArray {
        val i = Inflater().apply { setInput(bytes) }
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!i.finished()) {
            val n = i.inflate(buf)
            if (n == 0 && (i.needsInput() || i.needsDictionary())) error("truncated")
            out.write(buf, 0, n)
            require(out.size() < 1_000_000) // guard against a hostile code inflating forever
        }
        i.end()
        return out.toByteArray()
    }
}
