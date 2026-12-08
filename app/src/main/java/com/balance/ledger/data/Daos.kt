package com.balance.ledger.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {
    @Query(
        """
        SELECT p.*,
               COALESCE(SUM(CASE WHEN e.type = 'GAVE' THEN e.amountMinor ELSE -e.amountMinor END), 0) AS balance,
               COUNT(e.id) AS entryCount,
               MAX(e.date) AS lastActivity
        FROM people p
        LEFT JOIN entries e ON e.personId = p.id
        GROUP BY p.id
        ORDER BY (lastActivity IS NULL), lastActivity DESC, p.createdAt DESC
        """,
    )
    fun observeSummaries(): Flow<List<PersonSummary>>

    @Query("SELECT * FROM people WHERE id = :id")
    fun observe(id: Long): Flow<Person?>

    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Person>>

    @Query("SELECT * FROM people WHERE name = :name COLLATE NOCASE AND currency = :currency LIMIT 1")
    suspend fun findByName(name: String, currency: String): Person?

    @Insert
    suspend fun insert(person: Person): Long

    @Update
    suspend fun update(person: Person)

    @Delete
    suspend fun delete(person: Person)
}

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries WHERE personId = :personId ORDER BY date ASC, createdAt ASC")
    fun observeForPerson(personId: Long): Flow<List<Entry>>

    @Query("SELECT * FROM entries WHERE personId = :personId")
    suspend fun listForPerson(personId: Long): List<Entry>

    @Insert
    suspend fun insertAll(entries: List<Entry>)

    @Upsert
    suspend fun upsert(entry: Entry): Long

    @Delete
    suspend fun delete(entry: Entry)

    @Query(
        """
        SELECT e.*, p.name AS personName, p.currency AS currency
        FROM entries e INNER JOIN people p ON p.id = e.personId
        ORDER BY e.date ASC, e.createdAt ASC
        """,
    )
    suspend fun allForExport(): List<ExportRow>
}

@Dao
interface TodoDao {
    @Query(
        """
        SELECT t.*, p.name AS personName
        FROM todos t LEFT JOIN people p ON p.id = t.personId
        ORDER BY t.done ASC, (t.dueDate IS NULL) ASC, t.dueDate ASC, t.createdAt DESC
        """,
    )
    fun observeAll(): Flow<List<TodoItem>>

    @Query("SELECT * FROM todos WHERE id = :id")
    suspend fun get(id: Long): Todo?

    @Query("SELECT * FROM todos WHERE done = 0 AND remindAt > :now")
    suspend fun upcomingReminders(now: Long): List<Todo>

    @Upsert
    suspend fun upsert(todo: Todo): Long

    @Delete
    suspend fun delete(todo: Todo)
}

@Dao
interface BankTxnDao {
    @Query("SELECT * FROM bank_txns WHERE hidden = 0 ORDER BY at DESC")
    fun observeVisible(): Flow<List<BankTxn>>

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insertAll(txns: List<BankTxn>): List<Long>

    @Query("UPDATE bank_txns SET hidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: Long, hidden: Boolean)

    @Query("SELECT COUNT(*) FROM bank_txns WHERE hidden = 1")
    fun observeHiddenCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM bank_txns")
    suspend fun count(): Int

    @Query("UPDATE bank_txns SET hidden = 0")
    suspend fun unhideAll()
}
