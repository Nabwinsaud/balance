package com.balance.ledger.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import java.io.File

/**
 * Whole-database backup and restore. A backup is a copy of balance.db: people, entries and to-dos.
 * Restore validates the file first and keeps a copy of the current data in app storage before replacing it.
 */
object Backup {
    const val DB_NAME = "balance.db"
    private val REQUIRED_TABLES = setOf("people", "entries", "todos")

    fun write(context: Context, container: AppContainer, target: Uri) {
        container.checkpoint()
        val db = context.getDatabasePath(DB_NAME)
        context.contentResolver.openOutputStream(target)?.use { out -> db.inputStream().use { it.copyTo(out) } }
            ?: error("Could not open file")
    }

    sealed interface Picked {
        data class Database(val file: File) : Picked
        data class Csv(val parse: com.balance.ledger.domain.CsvParse) : Picked
    }

    private const val MAX_BYTES = 50L * 1024 * 1024

    /** Works out what the picked file is: a full backup (.db) or a CSV export. Throws with a readable message otherwise. */
    fun inspect(context: Context, source: Uri): Picked {
        val head = context.contentResolver.openInputStream(source)?.use { it.readNBytesCompat(16) }
            ?: error("Couldn't open that file")
        if (head.isEmpty()) error("That file is empty")
        if (String(head, Charsets.US_ASCII).startsWith("SQLite format 3")) return Picked.Database(validate(context, source))
        val text = context.contentResolver.openInputStream(source)?.use { input ->
            val bytes = input.readNBytesCompat(MAX_BYTES.toInt() + 1)
            if (bytes.size > MAX_BYTES) error("That file is too big to be a Balance file")
            String(bytes, Charsets.UTF_8)
        } ?: error("Couldn't open that file")
        if (!com.balance.ledger.domain.CsvImport.looksLikeExport(text)) error("Pick a Balance backup (.db) or a Balance CSV export")
        val parse = com.balance.ledger.domain.CsvImport.parse(text)
        if (parse.rows.isEmpty()) error("No entries found in that CSV")
        return Picked.Csv(parse)
    }

    private fun java.io.InputStream.readNBytesCompat(n: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < n) {
            val r = read(buf, 0, minOf(buf.size, n - out.size()))
            if (r < 0) break
            out.write(buf, 0, r)
        }
        return out.toByteArray()
    }

    /** Copies the picked file to cache and checks it really is a Balance backup. Returns the copy. */
    private fun validate(context: Context, source: Uri): File {
        val tmp = File(context.cacheDir, "restore-candidate.db")
        context.contentResolver.openInputStream(source)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            ?: error("Could not open file")
        val ok = runCatching {
            SQLiteDatabase.openDatabase(tmp.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val tables = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                    buildSet { while (c.moveToNext()) add(c.getString(0)) }
                }
                REQUIRED_TABLES.all { it in tables } && db.version in 1..AppDatabase.VERSION
            }
        }.getOrDefault(false)
        if (!ok) {
            tmp.delete()
            error("That database isn't a Balance backup, or it's from a newer version")
        }
        return tmp
    }

    /** Saves the current data, then swaps in [candidate]. The app must restart afterwards. */
    fun restore(context: Context, container: AppContainer, candidate: File) {
        val db = context.getDatabasePath(DB_NAME)
        container.checkpoint()
        val safety = File(context.filesDir, "before-restore-${System.currentTimeMillis()}.db")
        db.copyTo(safety, overwrite = true)
        container.closeDatabase()
        File(db.path + "-wal").delete()
        File(db.path + "-shm").delete()
        candidate.copyTo(db, overwrite = true)
        candidate.delete()
    }
}
