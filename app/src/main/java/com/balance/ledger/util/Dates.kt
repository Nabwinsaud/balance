package com.balance.ledger.util

import androidx.compose.runtime.saveable.Saver
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object Dates {
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM")
    private val full = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy")

    fun friendly(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        today.plusDays(1) -> "Tomorrow"
        else -> if (date.year == today.year) date.format(dayMonth) else date.format(full)
    }

    fun full(date: LocalDate): String = date.format(full)
    fun monthYear(date: LocalDate): String = date.format(monthYear)

    /** Material DatePicker works in UTC-midnight millis. */
    fun toPickerMillis(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun fromPickerMillis(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    val LocalDateSaver = Saver<LocalDate, Long>(save = { it.toEpochDay() }, restore = { LocalDate.ofEpochDay(it) })
    val NullableLocalDateSaver = Saver<LocalDate?, Long>(
        save = { it?.toEpochDay() ?: Long.MIN_VALUE },
        restore = { if (it == Long.MIN_VALUE) null else LocalDate.ofEpochDay(it) },
    )
}
