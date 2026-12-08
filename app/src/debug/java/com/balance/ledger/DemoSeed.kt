package com.balance.ledger

import android.content.ContentProvider
import android.content.ContentValues
import android.net.Uri
import com.balance.ledger.data.Entry
import com.balance.ledger.data.EntryType
import com.balance.ledger.data.Todo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Debug builds only: fills an empty database with made-up people so screenshots and testing never need real data. */
class DemoSeed : ContentProvider() {
    override fun onCreate(): Boolean {
        Thread {
            val c = (context!!.applicationContext as BalanceApp).container
            runBlocking {
                if (c.ledger.summaries().first().isNotEmpty()) return@runBlocking
                val today = LocalDate.now()
                suspend fun person(name: String, phone: String?, cur: String, vararg e: Triple<Long, EntryType, Pair<Long, String>>): Long {
                    val id = c.ledger.addPerson(name, phone, cur)
                    e.forEach { (daysAgo, type, an) ->
                        c.ledger.saveEntry(Entry(personId = id, type = type, amountMinor = an.first, note = an.second, date = today.minusDays(daysAgo)))
                    }
                    return id
                }
                val G = EntryType.GAVE
                val R = EntryType.GOT
                val ram = person("Ram Shrestha", "9800000001", "NPR",
                    Triple(21, G, 500_000L to "Bike servicing"), Triple(12, G, 250_000L to "Concert tickets"), Triple(3, R, 300_000L to "Paid back part"))
                person("Sita Karki", null, "NPR", Triple(9, R, 1_200_000L to "Rent share"), Triple(2, G, 150_000L to "Groceries 1000+500"))
                person("Hari Thapa", "9800000003", "NPR", Triple(30, G, 800_000L to "Laptop repair"), Triple(5, R, 800_000L to "Settled up"))
                person("Alex Morgan", null, "USD", Triple(14, G, 4_500L to "Dinner in Pokhara"))
                person("Mina Gurung", null, "NPR", Triple(1, G, 75_000L to "Momo + tea"))
                val sevenPm = today.atTime(LocalTime.of(19, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                c.todos.save(Todo(title = "Ask Ram for the rest of the bike money", personId = ram, dueDate = today, remindAt = sevenPm))
                c.todos.save(Todo(title = "Pay internet bill", description = "Worldlink · Rs 1,500", dueDate = today.plusDays(2)))
                c.todos.save(Todo(title = "Split trip expenses with Alex"))
                c.todos.save(Todo(title = "Buy gas cylinder", done = true, completedAt = System.currentTimeMillis()))
            }
        }.start()
        return true
    }

    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?) = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<out String>?) = 0
}
