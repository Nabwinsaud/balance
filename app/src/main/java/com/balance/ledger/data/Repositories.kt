package com.balance.ledger.data

import androidx.room.withTransaction
import com.balance.ledger.domain.CsvRow
import com.balance.ledger.domain.SharedLedger
import kotlinx.coroutines.flow.Flow

data class ImportResult(val personId: Long, val added: Int, val skipped: Int)

class LedgerRepository(private val db: AppDatabase) {
    private val people = db.personDao()
    private val entries = db.entryDao()

    fun summaries(): Flow<List<PersonSummary>> = people.observeSummaries()
    fun allPeople(): Flow<List<Person>> = people.observeAll()
    fun person(id: Long): Flow<Person?> = people.observe(id)
    fun entries(personId: Long): Flow<List<Entry>> = entries.observeForPerson(personId)

    suspend fun addPerson(name: String, phone: String?, currency: String): Long =
        people.insert(Person(name = name.trim(), phone = phone?.trim()?.ifBlank { null }, currency = currency))

    suspend fun updatePerson(person: Person) = people.update(person)
    suspend fun deletePerson(person: Person) = people.delete(person)

    suspend fun saveEntry(entry: Entry) {
        require(entry.amountMinor > 0) { "Amount must be positive" }
        entries.upsert(entry)
    }

    suspend fun deleteEntry(entry: Entry) = entries.delete(entry)
    suspend fun exportRows(): List<ExportRow> = entries.allForExport()

    /** Adds a ledger someone shared by QR. Their "gave" is our "got". */
    suspend fun importShared(shared: SharedLedger): ImportResult = db.withTransaction {
        addToPerson(shared.senderName, shared.currency, shared.entries.map {
            Triple(if (it.gave) EntryType.GOT else EntryType.GAVE, it.amountMinor, it.date to it.note)
        })
    }

    /** Merges rows from a CSV export into the current data; nothing existing is changed or removed. */
    suspend fun importCsv(rows: List<CsvRow>): Pair<Int, Int> = db.withTransaction {
        var added = 0
        var skipped = 0
        rows.groupBy { it.person to it.currency }.forEach { (key, list) ->
            val r = addToPerson(key.first, key.second, list.map {
                Triple(if (it.gave) EntryType.GAVE else EntryType.GOT, it.amountMinor, it.date to it.note)
            })
            added += r.added
            skipped += r.skipped
        }
        added to skipped
    }

    /**
     * Adds entries to the person with this name and currency (created if missing).
     * Entries already present (same date, type, amount, note) are skipped, so importing twice is safe.
     */
    private suspend fun addToPerson(name: String, currency: String, items: List<Triple<EntryType, Long, Pair<java.time.LocalDate, String>>>): ImportResult {
        val personId = people.findByName(name, currency)?.id ?: people.insert(Person(name = name, currency = currency))
        val existing = entries.listForPerson(personId).map { listOf(it.date, it.type, it.amountMinor, it.note) }.toMutableSet()
        val fresh = items.map { (type, amount, dn) -> Entry(personId = personId, type = type, amountMinor = amount, date = dn.first, note = dn.second) }
            .filter { existing.add(listOf(it.date, it.type, it.amountMinor, it.note)) }
        entries.insertAll(fresh)
        return ImportResult(personId, fresh.size, items.size - fresh.size)
    }
}

class TodoRepository(db: AppDatabase) {
    private val todos = db.todoDao()

    fun observe(): Flow<List<TodoItem>> = todos.observeAll()
    /** Returns the saved row (with its id, also for new to-dos). */
    suspend fun save(todo: Todo): Todo {
        require(todo.title.isNotBlank())
        val id = todos.upsert(todo)
        // Upsert returns -1 when it updated an existing row.
        return if (todo.id != 0L) todo else todo.copy(id = id)
    }
    suspend fun get(id: Long): Todo? = todos.get(id)
    suspend fun upcomingReminders(now: Long): List<Todo> = todos.upcomingReminders(now)
    suspend fun delete(todo: Todo) = todos.delete(todo)
}
