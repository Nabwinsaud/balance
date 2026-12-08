package com.balance.ledger.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.absoluteValue

data class AppCurrency(
    val code: String,
    val symbol: String,
    val name: String,
    val decimals: Int = 2,
    /** South-Asian digit grouping: 1,00,000 instead of 100,000. */
    val lakhGrouping: Boolean = false,
)

object Currencies {
    val all: List<AppCurrency> = listOf(
        AppCurrency("NPR", "Rs", "Nepalese Rupee", lakhGrouping = true),
        AppCurrency("INR", "₹", "Indian Rupee", lakhGrouping = true),
        AppCurrency("USD", "$", "US Dollar"),
        AppCurrency("EUR", "€", "Euro"),
        AppCurrency("GBP", "£", "British Pound"),
        AppCurrency("AUD", "A$", "Australian Dollar"),
        AppCurrency("CAD", "C$", "Canadian Dollar"),
        AppCurrency("AED", "AED", "UAE Dirham"),
        AppCurrency("SAR", "SAR", "Saudi Riyal"),
        AppCurrency("QAR", "QAR", "Qatari Riyal"),
        AppCurrency("KWD", "KWD", "Kuwaiti Dinar", decimals = 3),
        AppCurrency("MYR", "RM", "Malaysian Ringgit"),
        AppCurrency("SGD", "S$", "Singapore Dollar"),
        AppCurrency("JPY", "¥", "Japanese Yen", decimals = 0),
        AppCurrency("KRW", "₩", "South Korean Won", decimals = 0),
        AppCurrency("CNY", "CN¥", "Chinese Yuan"),
        AppCurrency("BDT", "৳", "Bangladeshi Taka", lakhGrouping = true),
        AppCurrency("PKR", "Rs", "Pakistani Rupee", lakhGrouping = true),
        AppCurrency("LKR", "Rs", "Sri Lankan Rupee"),
    )

    private val byCode = all.associateBy { it.code }

    fun of(code: String): AppCurrency = byCode[code] ?: AppCurrency(code, code, code)
}

object Money {
    /** Formats minor units, e.g. 1050000 NPR → "Rs 10,500". Negative values get a leading "−". */
    fun format(minor: Long, currency: AppCurrency, showPlus: Boolean = false): String {
        val abs = minor.absoluteValue
        val factor = pow10(currency.decimals)
        val whole = abs / factor
        val frac = abs % factor
        val wholeStr = group(whole.toString(), currency.lakhGrouping)
        val fracStr = if (currency.decimals > 0 && frac != 0L) {
            "." + frac.toString().padStart(currency.decimals, '0')
        } else {
            ""
        }
        val sign = when {
            minor < 0 -> "−"
            showPlus && minor > 0 -> "+"
            else -> ""
        }
        val sep = if (currency.symbol.last().isLetter()) " " else ""
        return "$sign${currency.symbol}$sep$wholeStr$fracStr"
    }

    /** Plain number for editing, e.g. 1050 (no symbol, no grouping). */
    fun toInput(minor: Long, currency: AppCurrency): String =
        BigDecimal.valueOf(minor, currency.decimals).stripTrailingZeros().toPlainString()

    fun toMinor(value: BigDecimal, currency: AppCurrency): Long =
        value.setScale(currency.decimals, RoundingMode.HALF_UP).movePointRight(currency.decimals).longValueExact()

    private fun pow10(n: Int): Long {
        var r = 1L
        repeat(n) { r *= 10 }
        return r
    }

    private fun group(digits: String, lakh: Boolean): String {
        if (digits.length <= 3) return digits
        val last3 = digits.takeLast(3)
        var rest = digits.dropLast(3)
        val size = if (lakh) 2 else 3
        val parts = ArrayDeque<String>()
        while (rest.length > size) {
            parts.addFirst(rest.takeLast(size))
            rest = rest.dropLast(size)
        }
        if (rest.isNotEmpty()) parts.addFirst(rest)
        parts.addLast(last3)
        return parts.joinToString(",")
    }
}

/**
 * Tiny calculator so amounts can be typed the way they're written in notes:
 * "1000 + 113", "1700 * 70%", "(500+100)*2". Returns null for invalid input.
 */
object AmountParser {
    private const val OPERATORS = "+-*/×÷x%"

    fun parse(input: String): BigDecimal? {
        val s = input
            .replace(",", "")
            .replace(" ", "")
            .replace('×', '*')
            .replace('x', '*')
            .replace('X', '*')
            .replace('÷', '/')
            .replace('−', '-')
        if (s.isEmpty()) return null
        return try {
            val parser = Parser(s)
            val value = parser.expr()
            if (parser.pos != s.length) null else value
        } catch (e: Exception) {
            null
        }
    }

    fun isExpression(input: String): Boolean = input.trim().drop(1).any { it in OPERATORS }

    private class Parser(val s: String) {
        var pos = 0

        fun expr(): BigDecimal {
            var v = term()
            while (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                val op = s[pos++]
                val r = term()
                v = if (op == '+') v.add(r) else v.subtract(r)
            }
            return v
        }

        fun term(): BigDecimal {
            var v = factor()
            while (pos < s.length && (s[pos] == '*' || s[pos] == '/')) {
                val op = s[pos++]
                val r = factor()
                v = if (op == '*') v.multiply(r) else v.divide(r, 10, RoundingMode.HALF_UP)
            }
            return v
        }

        fun factor(): BigDecimal {
            if (pos < s.length && s[pos] == '-') {
                pos++
                return factor().negate()
            }
            var v: BigDecimal
            if (pos < s.length && s[pos] == '(') {
                pos++
                v = expr()
                require(pos < s.length && s[pos] == ')')
                pos++
            } else {
                val start = pos
                while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                require(pos > start)
                v = BigDecimal(s.substring(start, pos))
            }
            if (pos < s.length && s[pos] == '%') {
                pos++
                v = v.divide(BigDecimal(100), 10, RoundingMode.HALF_UP)
            }
            return v
        }
    }
}
