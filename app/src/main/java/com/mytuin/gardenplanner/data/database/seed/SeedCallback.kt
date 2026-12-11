package com.mytuin.gardenplanner.data.database.seed

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Applies SeedData at first database creation and ensures standard plants
 * exist when opening existing database files.
 */
object SeedCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        execInTransaction(db, SeedData.insertStatements)
    }

    override fun onOpen(db: SupportSQLiteDatabase) {
        super.onOpen(db)
        if (needsSeedMaintenance(db)) {
            execInTransaction(db, SeedData.ensureStandardPlantsStatements)
        }
    }

    private fun needsSeedMaintenance(db: SupportSQLiteDatabase): Boolean {
        db.query(SeedData.needsSeedMaintenanceQuery).use { cursor ->
            if (!cursor.moveToFirst()) return true
            return cursor.getInt(0) != 0
        }
    }

    private fun execInTransaction(
        db: SupportSQLiteDatabase,
        statements: List<String>,
    ) {
        db.beginTransaction()
        try {
            statements.forEach { db.execSQL(it) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
