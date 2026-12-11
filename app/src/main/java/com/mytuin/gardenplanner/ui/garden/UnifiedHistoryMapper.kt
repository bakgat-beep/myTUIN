package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.usecases.recommendation.DecisionHistoryEntry
import com.mytuin.gardenplanner.domain.usecases.recommendation.RecommendationHistoryEntry
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.ui.activity.EditableLogRecord
import java.time.Instant
import java.time.ZoneId

internal object UnifiedHistoryMapper {
    private val SOIL_OBSERVATION_TYPES = setOf(ObservationType.SOIL, ObservationType.WATER, ObservationType.ENVIRONMENT)
    private val SOIL_MEASUREMENT_PROPERTIES =
        setOf(
            MeasurementProperty.PH,
            MeasurementProperty.MOISTURE,
            MeasurementProperty.TEMPERATURE,
            MeasurementProperty.SUNLIGHT_HOURS,
            MeasurementProperty.DRAINAGE_TIME,
            MeasurementProperty.ELECTRICAL_CONDUCTIVITY,
            MeasurementProperty.ORGANIC_MATTER,
        )

    data class Context(
        val spaceMap: Map<String, GrowingSpace>,
        val plantMap: Map<String, Plant>,
        val instanceMap: Map<String, PlantInstance>,
        val unitSystem: UnitSystem,
        val zoneId: ZoneId,
        val sourceMap: Map<String, Source> = emptyMap(),
    ) {
        fun plantLabel(instance: PlantInstance): String = plantMap[instance.plantId]?.canonicalName ?: instance.name ?: instance.plantId
    }

    fun mapPlanting(
        instance: PlantInstance,
        ctx: Context,
    ): UnifiedHistoryItem {
        val timestamp = (instance.plantedDate ?: instance.plannedDate)?.toEpochMillis(ctx.zoneId) ?: instance.createdAt
        val plantName = ctx.plantMap[instance.plantId]?.canonicalName ?: instance.name ?: instance.plantId
        val displayLabel = instance.name?.takeIf { it.isNotBlank() && it != plantName }?.let { "$plantName ($it)" } ?: plantName
        return UnifiedHistoryItem(
            id = "plant_${instance.id}",
            primaryCategory = UnifiedHistoryCategory.PLANTINGS,
            isSoilRelated = false,
            year = yearFromMillis(timestamp, ctx.zoneId),
            timestampMillis = timestamp,
            kind = UnifiedHistoryKind.Planting(displayLabel, instance.lifecycle, instance.quantity),
            spaceId = instance.growingSpaceId,
            spaceName = instance.growingSpaceId?.let { ctx.spaceMap[it]?.name },
            plantInstanceId = instance.id,
            plantId = instance.plantId,
            plantLabel = displayLabel,
            planId = null,
            notes = instance.notes,
            isArchived = instance.status == RecordStatus.ARCHIVED,
            editableRecord = null,
        )
    }

    fun mapActivity(
        activity: Activity,
        ctx: Context,
    ): UnifiedHistoryItem {
        val inst = activity.plantInstanceId?.let { ctx.instanceMap[it] }
        val qtyText =
            if (activity.quantity != null && activity.unit != null) {
                UnitConverter.formatMeasurement(activity.quantity, activity.unit, ctx.unitSystem)
            } else {
                null
            }
        return UnifiedHistoryItem(
            id = "act_${activity.id}",
            primaryCategory = UnifiedHistoryCategory.ACTIVITIES,
            isSoilRelated = activity.activityType == ActivityType.SOIL_WORK,
            year = yearFromMillis(activity.occurredAt, ctx.zoneId),
            timestampMillis = activity.occurredAt,
            kind = UnifiedHistoryKind.ActivityEntry(activity.activityType, qtyText, activity.detail),
            spaceId = activity.growingSpaceId,
            spaceName = activity.growingSpaceId?.let { ctx.spaceMap[it]?.name },
            plantInstanceId = activity.plantInstanceId,
            plantId = inst?.plantId,
            plantLabel = inst?.let { ctx.plantLabel(it) },
            planId = activity.planId,
            notes = activity.notes,
            isArchived = activity.status == RecordStatus.ARCHIVED,
            editableRecord = EditableLogRecord.ActivityRecord(activity),
        )
    }

    fun mapObservation(
        observation: Observation,
        ctx: Context,
    ): UnifiedHistoryItem {
        val inst = observation.plantInstanceId?.let { ctx.instanceMap[it] }
        return UnifiedHistoryItem(
            id = "obs_${observation.id}",
            primaryCategory = UnifiedHistoryCategory.OBSERVATIONS,
            isSoilRelated = observation.observationType in SOIL_OBSERVATION_TYPES,
            year = yearFromMillis(observation.observedAt, ctx.zoneId),
            timestampMillis = observation.observedAt,
            kind = UnifiedHistoryKind.ObservationEntry(observation.observationType, observation.confidence),
            spaceId = observation.growingSpaceId,
            spaceName = observation.growingSpaceId?.let { ctx.spaceMap[it]?.name },
            plantInstanceId = observation.plantInstanceId,
            plantId = inst?.plantId,
            plantLabel = inst?.let { ctx.plantLabel(it) },
            planId = null,
            notes = observation.notes,
            isArchived = false,
            editableRecord = EditableLogRecord.ObservationRecord(observation),
        )
    }

    fun mapHarvest(
        harvest: Harvest,
        ctx: Context,
    ): UnifiedHistoryItem {
        val inst = harvest.plantInstanceId?.let { ctx.instanceMap[it] }
        val timestamp = harvest.date.toEpochMillis(ctx.zoneId)
        val qtyText = UnitConverter.formatMeasurement(harvest.quantity, harvest.unit, ctx.unitSystem)
        return UnifiedHistoryItem(
            id = "harv_${harvest.id}",
            primaryCategory = UnifiedHistoryCategory.HARVESTS_AND_LOSSES,
            isSoilRelated = false,
            year = harvest.date.date.year,
            timestampMillis = timestamp,
            kind = UnifiedHistoryKind.HarvestEntry(qtyText, harvest.sizeCategory, harvest.preservationMethod),
            spaceId = harvest.growingSpaceId,
            spaceName = harvest.growingSpaceId?.let { ctx.spaceMap[it]?.name },
            plantInstanceId = harvest.plantInstanceId,
            plantId = inst?.plantId,
            plantLabel = inst?.let { ctx.plantLabel(it) },
            planId = null,
            notes = harvest.notes,
            isArchived = false,
            editableRecord = EditableLogRecord.HarvestRecord(harvest),
        )
    }

    fun mapHarvestLoss(
        loss: HarvestLoss,
        ctx: Context,
    ): UnifiedHistoryItem {
        val inst = loss.plantInstanceId?.let { ctx.instanceMap[it] }
        val timestamp = loss.date.toEpochMillis(ctx.zoneId)
        val qtyText = UnitConverter.formatMeasurement(loss.quantity, loss.unit, ctx.unitSystem)
        return UnifiedHistoryItem(
            id = "loss_${loss.id}",
            primaryCategory = UnifiedHistoryCategory.HARVESTS_AND_LOSSES,
            isSoilRelated = false,
            year = loss.date.date.year,
            timestampMillis = timestamp,
            kind = UnifiedHistoryKind.HarvestLossEntry(qtyText, loss.cause, loss.severity),
            spaceId = loss.growingSpaceId,
            spaceName = loss.growingSpaceId?.let { ctx.spaceMap[it]?.name },
            plantInstanceId = loss.plantInstanceId,
            plantId = inst?.plantId,
            plantLabel = inst?.let { ctx.plantLabel(it) },
            planId = null,
            notes = loss.notes,
            isArchived = false,
            editableRecord = EditableLogRecord.HarvestLossRecord(loss),
        )
    }

    fun mapMeasurement(
        measurement: Measurement,
        ctx: Context,
    ): UnifiedHistoryItem {
        val inst = measurement.plantInstanceId?.let { ctx.instanceMap[it] }
        val timestamp = measurement.measuredAt.toEpochMillis(ctx.zoneId)
        val valueText = UnitConverter.formatMeasurement(measurement.value, measurement.unit, ctx.unitSystem)
        val source = measurement.sourceId?.let { ctx.sourceMap[it] }
        return UnifiedHistoryItem(
            id = "meas_${measurement.id}",
            primaryCategory = UnifiedHistoryCategory.SOIL,
            isSoilRelated = measurement.property in SOIL_MEASUREMENT_PROPERTIES,
            year = measurement.measuredAt.date.year,
            timestampMillis = timestamp,
            kind =
                UnifiedHistoryKind.MeasurementEntry(
                    property = measurement.property,
                    valueText = valueText,
                    confidence = measurement.confidence,
                    sourceId = measurement.sourceId,
                    sourceTitle = source?.let { it.title ?: it.authorOrOrganisation ?: it.id },
                    sourceStatus = source?.status,
                ),
            spaceId = measurement.growingSpaceId,
            spaceName = measurement.growingSpaceId?.let { ctx.spaceMap[it]?.name },
            plantInstanceId = measurement.plantInstanceId,
            plantId = inst?.plantId,
            plantLabel = inst?.let { ctx.plantLabel(it) },
            planId = null,
            notes = measurement.notes,
            isArchived = false,
            editableRecord = EditableLogRecord.MeasurementRecord(measurement),
        )
    }

    fun mapPlan(
        plan: Plan,
        ctx: Context,
    ): UnifiedHistoryItem {
        val timestamp = (plan.plannedStart ?: plan.plannedEnd)?.toEpochMillis(ctx.zoneId) ?: plan.updatedAt
        return UnifiedHistoryItem(
            id = "plan_${plan.id}",
            primaryCategory = UnifiedHistoryCategory.PLANS,
            isSoilRelated = false,
            year = yearFromMillis(timestamp, ctx.zoneId),
            timestampMillis = timestamp,
            kind = UnifiedHistoryKind.PlanEntry(plan.planType, plan.status, plan.recurrence),
            spaceId = null,
            spaceName = null,
            plantInstanceId = null,
            plantId = null,
            plantLabel = null,
            planId = plan.id,
            notes = plan.notes,
            isArchived = plan.recordStatus == RecordStatus.ARCHIVED,
            editableRecord = null,
        )
    }

    fun mapDecision(
        entry: DecisionHistoryEntry,
        zoneId: ZoneId,
    ): UnifiedHistoryItem =
        UnifiedHistoryItem(
            id = "dec_${entry.decision.id}",
            primaryCategory = UnifiedHistoryCategory.DECISIONS,
            isSoilRelated = false,
            year = yearFromMillis(entry.decision.decidedAt, zoneId),
            timestampMillis = entry.decision.decidedAt,
            kind =
                UnifiedHistoryKind.DecisionEntry(
                    decisionType = entry.decision.decisionType,
                    subjectLabel = entry.subjectLabel,
                    recommendationStatus = entry.recommendation?.status,
                    confidence = entry.recommendation?.confidence,
                    reason = entry.decision.reason,
                ),
            spaceId = entry.spaceId,
            spaceName = entry.spaceName,
            plantInstanceId = null,
            plantId = entry.plantId,
            plantLabel = entry.subjectLabel,
            planId = entry.decision.planId,
            notes = entry.decision.reason ?: entry.decision.notes ?: entry.recommendation?.overallResult,
            isArchived = false,
            editableRecord = null,
            recommendationId = entry.decision.recommendationId,
        )

    fun mapRecommendation(
        entry: RecommendationHistoryEntry,
        zoneId: ZoneId,
    ): UnifiedHistoryItem =
        UnifiedHistoryItem(
            id = "rec_${entry.recommendation.id}",
            primaryCategory = UnifiedHistoryCategory.DECISIONS,
            isSoilRelated = false,
            year = yearFromMillis(entry.recommendation.createdAt, zoneId),
            timestampMillis = entry.recommendation.createdAt,
            kind =
                UnifiedHistoryKind.RecommendationEntry(
                    status = entry.recommendation.status,
                    confidence = entry.recommendation.confidence,
                    subjectLabel = entry.subjectLabel,
                    summary = entry.recommendation.overallResult,
                    isExpired = entry.isExpired,
                ),
            spaceId = entry.spaceId,
            spaceName = entry.spaceName,
            plantInstanceId = null,
            plantId = entry.plantId,
            plantLabel = entry.subjectLabel,
            planId = null,
            notes = entry.recommendation.overallResult ?: entry.recommendation.notes,
            isArchived = false,
            editableRecord = null,
            recommendationId = entry.recommendation.id,
        )

    fun mapExperiment(
        experiment: Experiment,
        zoneId: ZoneId,
    ): UnifiedHistoryItem =
        UnifiedHistoryItem(
            id = "exp_${experiment.id}",
            primaryCategory = UnifiedHistoryCategory.EXPERIMENTS,
            isSoilRelated = false,
            year = yearFromMillis(experiment.updatedAt, zoneId),
            timestampMillis = experiment.updatedAt,
            kind = UnifiedHistoryKind.ExperimentEntry(experiment.name, experiment.question, experiment.status),
            spaceId = null,
            spaceName = null,
            plantInstanceId = null,
            plantId = null,
            plantLabel = null,
            planId = null,
            notes =
                listOfNotNull(experiment.question.takeIf { it.isNotBlank() }, experiment.hypothesis).joinToString(" — ").ifBlank {
                    experiment.notes
                },
            isArchived = false,
            editableRecord = null,
        )

    private fun yearFromMillis(
        millis: Long,
        zoneId: ZoneId,
    ): Int = Instant.ofEpochMilli(millis).atZone(zoneId).year

    private fun KnownDate.toEpochMillis(zoneId: ZoneId): Long = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
}
