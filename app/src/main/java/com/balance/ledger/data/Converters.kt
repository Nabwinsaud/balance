package com.balance.ledger.data

import androidx.room.TypeConverter
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun dateToEpochDay(date: LocalDate?): Long? = date?.toEpochDay()

    @TypeConverter
    fun epochDayToDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun typeToString(type: EntryType): String = type.name

    @TypeConverter
    fun stringToType(value: String): EntryType = EntryType.valueOf(value)
}
