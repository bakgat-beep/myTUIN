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
        execInTransaction(db, SeedData.ensureStandardPlantsStatements)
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
