package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        EarningsEntity::class,
        ShiftEntity::class,
        ShiftBlockEntity::class,
        FuelFillupEntity::class,
        ExpenseEntity::class,
        RecurringCostEntity::class,
        PausedWeekEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CabLedgerDatabase : RoomDatabase() {
    abstract fun earningsDao(): EarningsDao
    abstract fun shiftDao(): ShiftDao
    abstract fun fuelFillupDao(): FuelFillupDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun recurringCostDao(): RecurringCostDao
    abstract fun pausedWeekDao(): PausedWeekDao

    companion object {
        const val DB_NAME = "cabledger.db"
        const val SCHEMA_VERSION = 2

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE earnings ADD COLUMN miles_driven REAL NOT NULL DEFAULT 0.0")
            }
        }

        @Volatile
        private var INSTANCE: CabLedgerDatabase? = null

        fun getInstance(context: Context): CabLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun closeAndClearInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        private fun buildDatabase(context: Context): CabLedgerDatabase {
            return Room.databaseBuilder(
                context,
                CabLedgerDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .setJournalMode(JournalMode.TRUNCATE) // Single clean DB file for reliable zip backup/restore
                .build()
        }
    }
}
