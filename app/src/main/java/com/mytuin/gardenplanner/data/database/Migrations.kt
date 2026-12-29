package com.mytuin.gardenplanner.data.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Manual migrations.
 *
 * Until this file existed, every schema change was an
 * @AutoMigration. MIGRATION_19_20 is the first non-auto migration:
 * it changes the stored value of vocabulary ids without changing
 * the SQL schema. Room's AutoMigration machinery cannot express
 * data-only updates, so a Migration class is required.
 *
 * Register at runtime via Room's addMigrations in
 * GardenDatabaseFactory.
 */
object Migrations {
    /**
     * Step 4c-A: unit vocabulary unification (DEC-046).
     *
     * ActivityQuantityUnit already used singular ids; MeasurementUnit
     * used plural for hour and minute. QuantityUnit uses singular.
     * This migration rewrites any existing measurement rows that
     * stored the plural forms.
     *
     * No schema change: the unit column remains TEXT on both tables.
     * Only the set of permitted id values changes.
     */
    val MIGRATION_19_20: Migration =
        object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE measurement SET unit = 'hour' WHERE unit = 'hours'")
                db.execSQL("UPDATE measurement SET unit = 'minute' WHERE unit = 'minutes'")
            }
        }

    /**
     * Adds optional icon_key columns to plant, plant_instance, and cultivar
     * (replaces AutoMigration(32, 34) since 34.json is not present in schemas/).
     */
    val MIGRATION_32_34: Migration =
        object : Migration(32, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `plant` ADD COLUMN `icon_key` TEXT")
                db.execSQL("ALTER TABLE `plant_instance` ADD COLUMN `icon_key` TEXT")
                db.execSQL("ALTER TABLE `cultivar` ADD COLUMN `icon_key` TEXT")
            }
        }

    /**
     * Bridges existing v33 databases (which already carry plant.icon_key
     * and plant_instance.icon_key) to v34 without requiring a historical
     * 33.json schema snapshot.
     */
    val MIGRATION_33_34: Migration =
        object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `cultivar` ADD COLUMN `icon_key` TEXT")
            }
        }

    /**
     * Adds natural-key uniqueness constraints:
     *   - plant_alias.alias uses COLLATE NOCASE so (plant_id, alias) rejects
     *     case-only duplicates after cleaning any existing collisions.
     *   - cultivar adds UNIQUE(plant_id, name) and drops the redundant
     *     single-column index_cultivar_plant_id. Any pre-existing duplicate
     *     cultivar names are disambiguated in place to preserve FK integrity.
     */
    val MIGRATION_34_35: Migration =
        object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `plant_alias_new` (
                        `id` TEXT NOT NULL,
                        `plant_id` TEXT NOT NULL,
                        `alias` TEXT NOT NULL COLLATE NOCASE,
                        `alias_type` TEXT NOT NULL,
                        `language` TEXT,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`plant_id`) REFERENCES `plant`(`id`) ON UPDATE RESTRICT ON DELETE RESTRICT
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `plant_alias_new` (`id`, `plant_id`, `alias`, `alias_type`, `language`)
                    SELECT `id`, `plant_id`, `alias`, `alias_type`, `language`
                    FROM `plant_alias` p
                    WHERE p.rowid = (
                        SELECT MIN(p2.rowid)
                        FROM `plant_alias` p2
                        WHERE p2.`plant_id` = p.`plant_id`
                          AND LOWER(p2.`alias`) = LOWER(p.`alias`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `plant_alias`")
                db.execSQL("ALTER TABLE `plant_alias_new` RENAME TO `plant_alias`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_plant_alias_plant_id_alias` " +
                        "ON `plant_alias` (`plant_id`, `alias`)",
                )

                // Disambiguate any duplicate (plant_id, name) pairs without colliding with existing names.
                val cultivarRows = mutableListOf<Triple<Long, String, String>>()
                val allNamesByPlant = mutableMapOf<String, MutableSet<String>>()
                db
                    .query("SELECT rowid, `plant_id`, `name` FROM `cultivar` ORDER BY `plant_id` ASC, rowid ASC")
                    .use { cursor ->
                        while (cursor.moveToNext()) {
                            val rowId = cursor.getLong(0)
                            val plantId = cursor.getString(1)
                            val name = cursor.getString(2)
                            cultivarRows += Triple(rowId, plantId, name)
                            allNamesByPlant.getOrPut(plantId) { mutableSetOf() }.add(name.lowercase(java.util.Locale.ROOT))
                        }
                    }
                val keptNamesByPlant = mutableMapOf<String, MutableSet<String>>()
                cultivarRows.forEach { (rowId, plantId, name) ->
                    val kept = keptNamesByPlant.getOrPut(plantId) { mutableSetOf() }
                    val existing = allNamesByPlant.getValue(plantId)
                    val lower = name.lowercase(java.util.Locale.ROOT)
                    if (!kept.add(lower)) {
                        var suffix = 2
                        var candidate = "$name ($suffix)"
                        while (
                            candidate.lowercase(java.util.Locale.ROOT) in existing ||
                            candidate.lowercase(java.util.Locale.ROOT) in kept
                        ) {
                            suffix++
                            candidate = "$name ($suffix)"
                        }
                        kept.add(candidate.lowercase(java.util.Locale.ROOT))
                        db.execSQL("UPDATE `cultivar` SET `name` = ? WHERE rowid = ?", arrayOf<Any>(candidate, rowId))
                    }
                }
                db.execSQL("DROP INDEX IF EXISTS `index_cultivar_plant_id`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_cultivar_plant_id_name` " +
                        "ON `cultivar` (`plant_id`, `name`)",
                )
            }
        }

    /**
     * Adds media_attachment (photos), weather_cache (optional cached forecasts),
     * garden frost profile columns, and flexible plan recurrence columns.
     */
    val MIGRATION_35_36: Migration =
        object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `garden` ADD COLUMN `last_spring_frost_month` INTEGER")
                db.execSQL("ALTER TABLE `garden` ADD COLUMN `last_spring_frost_day` INTEGER")
                db.execSQL("ALTER TABLE `garden` ADD COLUMN `first_autumn_frost_month` INTEGER")
                db.execSQL("ALTER TABLE `garden` ADD COLUMN `first_autumn_frost_day` INTEGER")
                db.execSQL("ALTER TABLE `garden` ADD COLUMN `hardiness_zone` TEXT")
                db.execSQL("ALTER TABLE `garden` ADD COLUMN `frost_dates_user_confirmed` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `plan` ADD COLUMN `recurrence_interval_days` INTEGER")
                db.execSQL("ALTER TABLE `plan` ADD COLUMN `recurrence_days_of_week` INTEGER")
                db.execSQL("ALTER TABLE `plan` ADD COLUMN `skipped_occurrence_count` INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_attachment` (
                        `id` TEXT NOT NULL,
                        `garden_id` TEXT NOT NULL,
                        `entity_type` TEXT NOT NULL,
                        `entity_id` TEXT NOT NULL,
                        `file_path` TEXT NOT NULL,
                        `thumbnail_path` TEXT NOT NULL,
                        `caption` TEXT,
                        `taken_at` INTEGER,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`garden_id`) REFERENCES `garden`(`id`) ON UPDATE RESTRICT ON DELETE RESTRICT
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_media_attachment_garden_id_created_at` " +
                        "ON `media_attachment` (`garden_id`, `created_at`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_media_attachment_entity_type_entity_id` " +
                        "ON `media_attachment` (`entity_type`, `entity_id`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weather_cache` (
                        `garden_id` TEXT NOT NULL,
                        `fetched_at` INTEGER NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `forecast_json` TEXT NOT NULL,
                        `attribution` TEXT NOT NULL,
                        PRIMARY KEY(`garden_id`),
                        FOREIGN KEY(`garden_id`) REFERENCES `garden`(`id`) ON UPDATE RESTRICT ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
            }
        }

    /**
     * Adds composite garden-scoped indexes for chronological queries and plan status lookups.
     */
    val MIGRATION_36_37: Migration =
        object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_activity_garden_id_occurred_at` " +
                        "ON `activity` (`garden_id`, `occurred_at`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_observation_garden_id_observed_at` " +
                        "ON `observation` (`garden_id`, `observed_at`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_measurement_garden_id_measured_at_epoch_day` " +
                        "ON `measurement` (`garden_id`, `measured_at_epoch_day`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_harvest_garden_id_date_epoch_day` " +
                        "ON `harvest` (`garden_id`, `date_epoch_day`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_plan_garden_id_status_planned_start_epoch_day` " +
                        "ON `plan` (`garden_id`, `status`, `planned_start_epoch_day`)",
                )
            }
        }
}
