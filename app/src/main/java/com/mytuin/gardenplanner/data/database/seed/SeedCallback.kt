package com.mytuin.gardenplanner.data.database.seed

import androidx.annotation.VisibleForTesting
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.concurrent.ConcurrentHashMap

/**
 * Applies SeedData at first database creation and ensures standard plants
 * exist when opening existing database files.
 */
object SeedCallback : RoomDatabase.Callback() {
    private const val IN_MEMORY_DB_PATH = ":memory:"
    private val verifiedDbPaths = ConcurrentHashMap.newKeySet<String>()

    @VisibleForTesting
    internal fun resetVerifiedCache() {
        verifiedDbPaths.clear()
    }

    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        execInTransaction(db, SeedData.insertStatements)
        markVerifiedIfFileBacked(db)
    }

    override fun onOpen(db: SupportSQLiteDatabase) {
        super.onOpen(db)
        val cacheKey = cacheKeyFor(db)
        if (cacheKey != null && cacheKey in verifiedDbPaths) {
            return
        }
        if (needsSeedMaintenance(db)) {
            execInTransaction(db, SeedData.ensureStandardPlantsStatements)
        }
        markVerifiedIfFileBacked(db)
    }

    private fun cacheKeyFor(db: SupportSQLiteDatabase): String? {
        val path = db.path ?: return null
        if (path.isBlank() || path == IN_MEMORY_DB_PATH) return null
        return "$path|v${db.version}|s${SeedData.SEED_VERSION}"
    }

    private fun markVerifiedIfFileBacked(db: SupportSQLiteDatabase) {
        cacheKeyFor(db)?.let { verifiedDbPaths.add(it) }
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
