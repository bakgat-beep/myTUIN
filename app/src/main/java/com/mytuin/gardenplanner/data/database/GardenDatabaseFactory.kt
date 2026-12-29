package com.mytuin.gardenplanner.data.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import com.mytuin.gardenplanner.data.database.seed.SeedCallback

/**
 * The point at which the Room database is constructed.
 *
 * The overload accepting a [name] parameter exists for tests that
 * need a real file-backed database under an isolated name.
 *
 * Foreign keys are enabled via [foreignKeysOpenHelperFactory] inside
 * `SupportSQLiteOpenHelper.Callback.onConfigure`, which applies to
 * every pooled SQLite connection under WAL mode.
 *
 * Two callbacks are registered:
 *   - foreignKeysCallback: keeps SQLite foreign-key enforcement enabled
 *     for callers and tests that reuse this callback directly
 *     (D11; V1_DATABASE_SCHEMA §67).
 *   - SeedCallback: applies SeedData on first creation
 *     (§11, §30 item 12).
 *
 * Manual migrations are registered via addMigrations. AutoMigrations
 * are declared on the @Database annotation. See Migrations.kt for
 * the data-only migrations that Room's auto mechanism cannot
 * express.
 *
 * fallbackToDestructiveMigration is never used.
 */
object GardenDatabaseFactory {
    const val DATABASE_NAME: String = "garden.db"

    fun create(
        context: Context,
        name: String = DATABASE_NAME,
    ): GardenDatabase =
        Room
            .databaseBuilder(
                context.applicationContext,
                GardenDatabase::class.java,
                name,
            ).openHelperFactory(foreignKeysOpenHelperFactory)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addCallback(foreignKeysCallback)
            .addCallback(SeedCallback)
            .addMigrations(
                Migrations.MIGRATION_19_20,
                Migrations.MIGRATION_32_34,
                Migrations.MIGRATION_33_34,
                Migrations.MIGRATION_34_35,
                Migrations.MIGRATION_35_36,
                Migrations.MIGRATION_36_37,
            ).build()

    val foreignKeysCallback: RoomDatabase.Callback =
        object : RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.execSQL("PRAGMA foreign_keys = ON")
            }
        }

    private val foreignKeysOpenHelperFactory: SupportSQLiteOpenHelper.Factory =
        SupportSQLiteOpenHelper.Factory { configuration ->
            val delegate = configuration.callback
            val callback =
                object : SupportSQLiteOpenHelper.Callback(delegate.version) {
                    override fun onConfigure(db: SupportSQLiteDatabase) {
                        delegate.onConfigure(db)
                        db.setForeignKeyConstraintsEnabled(true)
                    }

                    override fun onCreate(db: SupportSQLiteDatabase) {
                        delegate.onCreate(db)
                    }

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) {
                        delegate.onUpgrade(db, oldVersion, newVersion)
                    }

                    override fun onDowngrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) {
                        delegate.onDowngrade(db, oldVersion, newVersion)
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        delegate.onOpen(db)
                    }

                    override fun onCorruption(db: SupportSQLiteDatabase) {
                        delegate.onCorruption(db)
                    }
                }
            val wrappedConfig =
                SupportSQLiteOpenHelper.Configuration
                    .builder(configuration.context)
                    .name(configuration.name)
                    .callback(callback)
                    .noBackupDirectory(configuration.useNoBackupDirectory)
                    .allowDataLossOnRecovery(configuration.allowDataLossOnRecovery)
                    .build()
            FrameworkSQLiteOpenHelperFactory().create(wrappedConfig)
        }
}
