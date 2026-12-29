package com.mytuin.gardenplanner.data.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.mytuin.gardenplanner.data.dao.ActivityDao
import com.mytuin.gardenplanner.data.dao.AreaDao
import com.mytuin.gardenplanner.data.dao.CultivarDao
import com.mytuin.gardenplanner.data.dao.CultivarOverrideDao
import com.mytuin.gardenplanner.data.dao.ExperimentDao
import com.mytuin.gardenplanner.data.dao.ExperimentLinkDao
import com.mytuin.gardenplanner.data.dao.GardenDao
import com.mytuin.gardenplanner.data.dao.GardenPreferenceDao
import com.mytuin.gardenplanner.data.dao.GrowingSpaceDao
import com.mytuin.gardenplanner.data.dao.GrowingSpaceHistoryDao
import com.mytuin.gardenplanner.data.dao.HarvestDao
import com.mytuin.gardenplanner.data.dao.HarvestLossDao
import com.mytuin.gardenplanner.data.dao.InboxItemDao
import com.mytuin.gardenplanner.data.dao.MeasurementDao
import com.mytuin.gardenplanner.data.dao.MediaAttachmentDao
import com.mytuin.gardenplanner.data.dao.ObservationDao
import com.mytuin.gardenplanner.data.dao.PlanDao
import com.mytuin.gardenplanner.data.dao.PlanTargetDao
import com.mytuin.gardenplanner.data.dao.PlantAliasDao
import com.mytuin.gardenplanner.data.dao.PlantDao
import com.mytuin.gardenplanner.data.dao.PlantInstanceDao
import com.mytuin.gardenplanner.data.dao.PlantInstanceHistoryDao
import com.mytuin.gardenplanner.data.dao.PlantMultiValueDao
import com.mytuin.gardenplanner.data.dao.PlantNoteDao
import com.mytuin.gardenplanner.data.dao.PlantNumericFactDao
import com.mytuin.gardenplanner.data.dao.PlantProblemRelationshipDao
import com.mytuin.gardenplanner.data.dao.PlantRelationshipDao
import com.mytuin.gardenplanner.data.dao.PlantSourceDao
import com.mytuin.gardenplanner.data.dao.PlantTemporalFactDao
import com.mytuin.gardenplanner.data.dao.ProblemDao
import com.mytuin.gardenplanner.data.dao.ProblemObservationDao
import com.mytuin.gardenplanner.data.dao.RecommendationDao
import com.mytuin.gardenplanner.data.dao.RecommendationEvidenceDao
import com.mytuin.gardenplanner.data.dao.RecommendationFactorDao
import com.mytuin.gardenplanner.data.dao.RotationGroupDao
import com.mytuin.gardenplanner.data.dao.SoilRecordDao
import com.mytuin.gardenplanner.data.dao.SourceDao
import com.mytuin.gardenplanner.data.dao.SpatialObjectDao
import com.mytuin.gardenplanner.data.dao.SpatialObjectHistoryDao
import com.mytuin.gardenplanner.data.dao.UserDecisionDao
import com.mytuin.gardenplanner.data.dao.WeatherCacheDao
import com.mytuin.gardenplanner.data.entities.ActivityEntity
import com.mytuin.gardenplanner.data.entities.AreaEntity
import com.mytuin.gardenplanner.data.entities.CultivarEntity
import com.mytuin.gardenplanner.data.entities.CultivarOverrideEntity
import com.mytuin.gardenplanner.data.entities.ExperimentEntity
import com.mytuin.gardenplanner.data.entities.ExperimentLinkEntity
import com.mytuin.gardenplanner.data.entities.GardenEntity
import com.mytuin.gardenplanner.data.entities.GardenPlantPreferenceEntity
import com.mytuin.gardenplanner.data.entities.GardenPreferenceEntity
import com.mytuin.gardenplanner.data.entities.GrowingSpaceEntity
import com.mytuin.gardenplanner.data.entities.GrowingSpaceHistoryEntity
import com.mytuin.gardenplanner.data.entities.HarvestEntity
import com.mytuin.gardenplanner.data.entities.HarvestLossEntity
import com.mytuin.gardenplanner.data.entities.InboxItemEntity
import com.mytuin.gardenplanner.data.entities.MeasurementEntity
import com.mytuin.gardenplanner.data.entities.MediaAttachmentEntity
import com.mytuin.gardenplanner.data.entities.ObservationEntity
import com.mytuin.gardenplanner.data.entities.PlanEntity
import com.mytuin.gardenplanner.data.entities.PlanTargetEntity
import com.mytuin.gardenplanner.data.entities.PlantAliasEntity
import com.mytuin.gardenplanner.data.entities.PlantEntity
import com.mytuin.gardenplanner.data.entities.PlantInstanceEntity
import com.mytuin.gardenplanner.data.entities.PlantInstanceHistoryEntity
import com.mytuin.gardenplanner.data.entities.PlantMultiValueEntity
import com.mytuin.gardenplanner.data.entities.PlantNoteEntity
import com.mytuin.gardenplanner.data.entities.PlantNumericFactEntity
import com.mytuin.gardenplanner.data.entities.PlantProblemRelationshipEntity
import com.mytuin.gardenplanner.data.entities.PlantRelationshipEntity
import com.mytuin.gardenplanner.data.entities.PlantSourceEntity
import com.mytuin.gardenplanner.data.entities.PlantTemporalFactEntity
import com.mytuin.gardenplanner.data.entities.ProblemEntity
import com.mytuin.gardenplanner.data.entities.ProblemObservationEntity
import com.mytuin.gardenplanner.data.entities.RecommendationEntity
import com.mytuin.gardenplanner.data.entities.RecommendationEvidenceEntity
import com.mytuin.gardenplanner.data.entities.RecommendationFactorEntity
import com.mytuin.gardenplanner.data.entities.RotationGroupEntity
import com.mytuin.gardenplanner.data.entities.SoilRecordEntity
import com.mytuin.gardenplanner.data.entities.SourceEntity
import com.mytuin.gardenplanner.data.entities.SpatialObjectEntity
import com.mytuin.gardenplanner.data.entities.SpatialObjectHistoryEntity
import com.mytuin.gardenplanner.data.entities.UserDecisionEntity
import com.mytuin.gardenplanner.data.entities.WeatherCacheEntity

const val GARDEN_DATABASE_VERSION: Int = 37

/**
 * The V1 Room database.
 *
 * Schema version history:
 *   v1 — Garden, Plant, PlantAlias, Cultivar.
 *   v2 — adds GrowingSpace (step 5c).
 *   v3 — adds GrowingSpaceHistory (step 5d, DEC-041).
 *   v4 — adds GardenPreference and GardenPlantPreference (step 6i, DEC-042).
 *   v5 — adds Area (Phase 1 step 1a).
 *   v6 — adds SpatialObject (Phase 1 step 1b).
 *   v7 — adds area_id to growing_space (Phase 1 step 1c).
 *   v8 — adds PlantInstance (Phase 1 step 2a).
 *   v9 — adds PlantInstanceHistory (Phase 1 step 2b, DEC-041).
 *   v10 — adds Activity (Phase 1 step 3a).
 *   v11 — adds Observation (Phase 1 step 3b, DEC-045).
 *   v12 — adds Measurement (Phase 1 step 3c).
 *   v13 — adds Harvest (Phase 1 step 3d).
 *   v14 — adds HarvestLoss (Phase 1 step 3d').
 *   v15 — adds Problem and ProblemObservation (Phase 1 step 3e).
 *   v16 — adds Plan and PlanTarget; adds plan_id to activity (Phase 1 step 3f).
 *   v17 — adds Source (Phase 1 step 3g).
 *   v18 — adds 14 scalar classification columns to plant (Phase 1 step 4a).
 *   v19 — adds plant_multi_value join table (Phase 1 step 4b).
 *   v20 — unit vocabulary unification; MIGRATION_19_20 rewrites the two plural ids in measurement (Phase 1 step 4c-A).
 *   v21 — adds PlantNumericFact, PlantTemporalFact and PlantNote (Phase 1 step 4c-B).
 *   v22 — adds PlantRelationship, PlantProblemRelationship and PlantSource (Phase 1 step 4d).
 *   v23 — adds RotationGroup (Phase 1 step 4e).
 *   v24 — adds SoilRecord (Phase 1 step 5).
 *   v25 — adds Recommendation, RecommendationFactor, RecommendationEvidence and UserDecision (Phase 1 step 6).
 *   v26 — adds Experiment, ExperimentLink and InboxItem (Phase 1 step 7).
 *   v27 — Plant §41 completion (fertility_requirement, toxicity scalars and three multi-value kinds),
 *         Measurement.source_id, Problem.priority (Phase 1 wrap-up step 8).
 *   v28 — adds spatial_object_history companion table (Phase 2 step 9g, DEC-051).
 *   v29 — adds recurrence column to plan (structured recurring cadence).
 *   v30 — adds plant/cultivar provenance columns and cultivar_override table.
 *   v31 — adds Activity.intervention_type and Harvest.preservation_method.
 *   v32 — adds Problem.resolved_at.
 *   v33 — adds optional icon_key to plant and plant_instance.
 *   v34 — adds optional icon_key to cultivar (v32->v34 via Migrations.MIGRATION_32_34; v33->v34 via Migrations.MIGRATION_33_34).
 *   v35 — adds unique index on cultivar(plant_id, name) and COLLATE NOCASE on plant_alias.alias (Migrations.MIGRATION_34_35).
 *   v36 — adds media_attachment, weather_cache, garden frost profile columns, and flexible plan recurrence columns (Migrations.MIGRATION_35_36).
 *   v37 — adds composite (garden_id, date/timestamp) indexes on activity, observation, measurement, harvest, and plan (Migrations.MIGRATION_36_37).
 *
 * Most migrations are @AutoMigration; data and collation migrations
 * live in Migrations.kt (MIGRATION_19_20, MIGRATION_32_34, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37).
 *
 * fallbackToDestructiveMigration is never used.
 */
@Database(
    entities = [
        GardenEntity::class,
        GardenPreferenceEntity::class,
        GardenPlantPreferenceEntity::class,
        AreaEntity::class,
        SpatialObjectEntity::class,
        SpatialObjectHistoryEntity::class,
        GrowingSpaceEntity::class,
        GrowingSpaceHistoryEntity::class,
        PlantEntity::class,
        PlantMultiValueEntity::class,
        PlantNumericFactEntity::class,
        PlantTemporalFactEntity::class,
        PlantNoteEntity::class,
        PlantRelationshipEntity::class,
        PlantProblemRelationshipEntity::class,
        PlantSourceEntity::class,
        RotationGroupEntity::class,
        SoilRecordEntity::class,
        RecommendationEntity::class,
        RecommendationFactorEntity::class,
        RecommendationEvidenceEntity::class,
        UserDecisionEntity::class,
        ExperimentEntity::class,
        ExperimentLinkEntity::class,
        InboxItemEntity::class,
        PlantInstanceEntity::class,
        PlantInstanceHistoryEntity::class,
        PlantAliasEntity::class,
        CultivarEntity::class,
        CultivarOverrideEntity::class,
        ActivityEntity::class,
        ObservationEntity::class,
        MeasurementEntity::class,
        HarvestEntity::class,
        HarvestLossEntity::class,
        ProblemEntity::class,
        ProblemObservationEntity::class,
        PlanEntity::class,
        PlanTargetEntity::class,
        SourceEntity::class,
        MediaAttachmentEntity::class,
        WeatherCacheEntity::class,
    ],
    version = GARDEN_DATABASE_VERSION,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9),
        AutoMigration(from = 9, to = 10),
        AutoMigration(from = 10, to = 11),
        AutoMigration(from = 11, to = 12),
        AutoMigration(from = 12, to = 13),
        AutoMigration(from = 13, to = 14),
        AutoMigration(from = 14, to = 15),
        AutoMigration(from = 15, to = 16),
        AutoMigration(from = 16, to = 17),
        AutoMigration(from = 17, to = 18),
        AutoMigration(from = 18, to = 19),
        AutoMigration(from = 20, to = 21),
        AutoMigration(from = 21, to = 22),
        AutoMigration(from = 22, to = 23),
        AutoMigration(from = 23, to = 24),
        AutoMigration(from = 24, to = 25),
        AutoMigration(from = 25, to = 26),
        AutoMigration(from = 26, to = 27),
        AutoMigration(from = 27, to = 28),
        AutoMigration(from = 28, to = 29),
        AutoMigration(from = 29, to = 30),
        AutoMigration(from = 30, to = 31),
        AutoMigration(from = 31, to = 32),
    ],
)
@TypeConverters(VocabularyConverters::class)
abstract class GardenDatabase : RoomDatabase() {
    abstract fun gardenDao(): GardenDao

    abstract fun gardenPreferenceDao(): GardenPreferenceDao

    abstract fun areaDao(): AreaDao

    abstract fun spatialObjectDao(): SpatialObjectDao

    abstract fun spatialObjectHistoryDao(): SpatialObjectHistoryDao

    abstract fun growingSpaceDao(): GrowingSpaceDao

    abstract fun growingSpaceHistoryDao(): GrowingSpaceHistoryDao

    abstract fun plantDao(): PlantDao

    abstract fun plantMultiValueDao(): PlantMultiValueDao

    abstract fun plantInstanceDao(): PlantInstanceDao

    abstract fun plantInstanceHistoryDao(): PlantInstanceHistoryDao

    abstract fun plantAliasDao(): PlantAliasDao

    abstract fun cultivarDao(): CultivarDao

    abstract fun cultivarOverrideDao(): CultivarOverrideDao

    abstract fun activityDao(): ActivityDao

    abstract fun observationDao(): ObservationDao

    abstract fun measurementDao(): MeasurementDao

    abstract fun harvestDao(): HarvestDao

    abstract fun harvestLossDao(): HarvestLossDao

    abstract fun problemDao(): ProblemDao

    abstract fun problemObservationDao(): ProblemObservationDao

    abstract fun planDao(): PlanDao

    abstract fun planTargetDao(): PlanTargetDao

    abstract fun sourceDao(): SourceDao

    abstract fun plantNumericFactDao(): PlantNumericFactDao

    abstract fun plantTemporalFactDao(): PlantTemporalFactDao

    abstract fun plantNoteDao(): PlantNoteDao

    abstract fun plantRelationshipDao(): PlantRelationshipDao

    abstract fun plantProblemRelationshipDao(): PlantProblemRelationshipDao

    abstract fun plantSourceDao(): PlantSourceDao

    abstract fun rotationGroupDao(): RotationGroupDao

    abstract fun soilRecordDao(): SoilRecordDao

    abstract fun recommendationDao(): RecommendationDao

    abstract fun recommendationFactorDao(): RecommendationFactorDao

    abstract fun recommendationEvidenceDao(): RecommendationEvidenceDao

    abstract fun userDecisionDao(): UserDecisionDao

    abstract fun experimentDao(): ExperimentDao

    abstract fun experimentLinkDao(): ExperimentLinkDao

    abstract fun inboxItemDao(): InboxItemDao

    abstract fun mediaAttachmentDao(): MediaAttachmentDao

    abstract fun weatherCacheDao(): WeatherCacheDao
}
