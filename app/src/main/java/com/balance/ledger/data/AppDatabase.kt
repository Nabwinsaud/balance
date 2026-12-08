package com.balance.ledger.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Person::class, Entry::class, Todo::class], version = AppDatabase.VERSION, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun personDao(): PersonDao
    abstract fun entryDao(): EntryDao
    abstract fun todoDao(): TodoDao

    companion object {
        const val VERSION = 3

        // NOTE: never add fallbackToDestructiveMigration() — this holds money records.
        // Add a proper Migration whenever the schema version changes.
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "balance.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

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
