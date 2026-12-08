package com.balance.ledger.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/** GAVE = money went from you to them (they owe you more). GOT = money came back to you. */
enum class EntryType { GAVE, GOT }

@Entity(tableName = "people", indices = [Index("name")])
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String? = null,
    /** ISO currency code; every entry for this person is in this currency. */
    val currency: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("personId"), Index("date")],
)
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val type: EntryType,
    /** Amount in minor units (paisa / cents). Always positive. */
    val amountMinor: Long,
    val note: String = "",
    val date: LocalDate,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "todos",
    foreignKeys = [
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("personId")],
)
data class Todo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    @ColumnInfo(defaultValue = "") val description: String = "",
    val personId: Long? = null,
    val dueDate: LocalDate? = null,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    /** When to ring, epoch millis; null = plain to-do. */
    val remindAt: Long? = null,
)

/** A money movement read from a bank SMS (Expenses tab). Only these fields are kept, never the SMS text. */
@Entity(tableName = "bank_txns", indices = [Index(value = ["smsId"], unique = true)])
data class BankTxn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The SMS row id, so re-scanning never adds the same message twice. */
    val smsId: Long,
    val bank: String,
    val credit: Boolean,
    /** NPR paisa. */
    val amountMinor: Long,
    val at: Long,
    val remarks: String,
    val hidden: Boolean,
)

/** A person plus their computed balance. balance > 0 → they owe you; < 0 → you owe them. */
data class PersonSummary(
    @Embedded val person: Person,
    val balance: Long,
    val entryCount: Int,
    val lastActivity: LocalDate?,
)

data class TodoItem(
    @Embedded val todo: Todo,
    val personName: String?,
)

data class ExportRow(
    @Embedded val entry: Entry,
    val personName: String,
    val currency: String,
)
