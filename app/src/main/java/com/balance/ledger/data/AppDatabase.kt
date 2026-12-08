package com.balance.ledger.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Person::class, Entry::class, Todo::class, BankTxn::class], version = AppDatabase.VERSION, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun personDao(): PersonDao
    abstract fun entryDao(): EntryDao
    abstract fun todoDao(): TodoDao
    abstract fun bankTxnDao(): BankTxnDao

    companion object {
        const val VERSION = 4

        // NOTE: never add fallbackToDestructiveMigration() — this holds money records.
        // Add a proper Migration whenever the schema version changes.
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "balance.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()

        /** v4: Expenses from bank SMS. Only adds a new table; existing data is untouched. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bank_txns` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `smsId` INTEGER NOT NULL, " +
                        "`bank` TEXT NOT NULL, `credit` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, `at` INTEGER NOT NULL, " +
                        "`remarks` TEXT NOT NULL, `hidden` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bank_txns_smsId` ON `bank_txns` (`smsId`)")
            }
        }

        /** v3: to-dos can ring at a time. Adds a nullable column; existing rows are untouched. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE todos ADD COLUMN remindAt INTEGER")
            }
        }

        /** v2: to-dos get a description. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE todos ADD COLUMN description TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
