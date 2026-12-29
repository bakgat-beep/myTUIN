package com.mytuin.gardenplanner.domain.transfer

import com.mytuin.gardenplanner.domain.model.garden.Activity
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Area
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GardenPlantPreference
import com.mytuin.gardenplanner.domain.model.garden.GardenPreference
import com.mytuin.gardenplanner.domain.model.garden.Geometry
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpaceHistory
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.InboxItem
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Observation
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlanTarget
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.PlantInstanceHistory
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.ProblemObservation
import com.mytuin.gardenplanner.domain.model.garden.SoilRecord
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.model.garden.SpatialObject
import com.mytuin.gardenplanner.domain.model.garden.SpatialObjectHistory
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationEvidence
import com.mytuin.gardenplanner.domain.model.recommendation.RecommendationFactor
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision

/**
 * Serializes [GardenBackupBundle] into canonical versioned JSON using
 * canonical vocabulary IDs (`.id`).
 */
object GardenBackupSerializer {
    fun serialize(
        bundle: GardenBackupBundle,
        pretty: Boolean = false,
    ): String {
        val root =
            jsonObj(
                "format" to BACKUP_FORMAT.toJson(),
                "version" to BACKUP_VERSION.toJson(),
                "complete" to bundle.isComplete.toJson(),
                "exportedAt" to bundle.exportedAt.toJson(),
                "includedSections" to bundle.includedSections.map { it.name }.toJsonArray { it.toJson() },
                "warningNote" to bundle.warningNote.toJson(),
                "garden" to encodeGarden(bundle.garden),
                "preferences" to bundle.preferences.toJsonArray(::encodePreference),
                "plantPreferences" to bundle.plantPreferences.toJsonArray(::encodePlantPreference),
                "areas" to bundle.areas.toJsonArray(::encodeArea),
                "growingSpaces" to bundle.growingSpaces.toJsonArray(::encodeGrowingSpace),
                "spatialObjects" to bundle.spatialObjects.toJsonArray(::encodeSpatialObject),
                "plantInstances" to bundle.plantInstances.toJsonArray(::encodePlantInstance),
                "soilRecords" to bundle.soilRecords.toJsonArray(::encodeSoilRecord),
                "measurements" to bundle.measurements.toJsonArray(::encodeMeasurement),
                "observations" to bundle.observations.toJsonArray(::encodeObservation),
                "activities" to bundle.activities.toJsonArray(::encodeActivity),
                "harvests" to bundle.harvests.toJsonArray(::encodeHarvest),
                "harvestLosses" to bundle.harvestLosses.toJsonArray(::encodeHarvestLoss),
                "problems" to bundle.problems.toJsonArray(::encodeProblem),
                "plans" to bundle.plans.toJsonArray(::encodePlan),
                "planTargets" to bundle.planTargets.toJsonArray(::encodePlanTarget),
                "recommendations" to bundle.recommendations.toJsonArray(::encodeRecommendation),
                "recommendationFactors" to bundle.recommendationFactors.toJsonArray(::encodeFactor),
                "recommendationEvidence" to bundle.recommendationEvidence.toJsonArray(::encodeEvidence),
                "userDecisions" to bundle.userDecisions.toJsonArray(::encodeDecision),
                "inboxItems" to bundle.inboxItems.toJsonArray(::encodeInboxItem),
                "experiments" to bundle.experiments.toJsonArray(::encodeExperiment),
                "sources" to bundle.sources.toJsonArray(::encodeSource),
                "growingSpaceHistory" to bundle.growingSpaceHistory.toJsonArray(::encodeGrowingSpaceHistory),
                "spatialObjectHistory" to bundle.spatialObjectHistory.toJsonArray(::encodeSpatialObjectHistory),
                "plantInstanceHistory" to bundle.plantInstanceHistory.toJsonArray(::encodePlantInstanceHistory),
                "problemObservations" to bundle.problemObservations.toJsonArray(::encodeProblemObservation),
                "experimentLinks" to bundle.experimentLinks.toJsonArray(::encodeExperimentLink),
                "customPlants" to bundle.customPlants.toJsonArray(PlantJsonEncoder::encodePlant),
                "customPlantAliases" to bundle.customPlantAliases.toJsonArray(PlantJsonEncoder::encodeAlias),
                "customCultivars" to bundle.customCultivars.toJsonArray(PlantJsonEncoder::encodeCultivar),
                "customCultivarOverrides" to bundle.customCultivarOverrides.toJsonArray(PlantJsonEncoder::encodeCultivarOverride),
                "customPlantMultiValues" to bundle.customPlantMultiValues.toJsonArray(PlantJsonEncoder::encodeMultiValue),
                "customPlantNumericFacts" to bundle.customPlantNumericFacts.toJsonArray(PlantJsonEncoder::encodeNumericFact),
                "customPlantTemporalFacts" to bundle.customPlantTemporalFacts.toJsonArray(PlantJsonEncoder::encodeTemporalFact),
                "customPlantNotes" to bundle.customPlantNotes.toJsonArray(PlantJsonEncoder::encodeNote),
                "customRotationGroups" to bundle.customRotationGroups.toJsonArray(PlantJsonEncoder::encodeRotationGroup),
                "customPlantRelationships" to bundle.customPlantRelationships.toJsonArray(PlantRelationsJsonCodec::encodeRelationship),
                "customPlantProblemRelationships" to
                    bundle.customPlantProblemRelationships.toJsonArray(PlantRelationsJsonCodec::encodeProblemRelationship),
                "customPlantSources" to bundle.customPlantSources.toJsonArray(PlantRelationsJsonCodec::encodePlantSource),
            )
        return SimpleJson.encode(root, pretty = pretty)
    }

    private fun encodeGarden(g: Garden): JsonValue =
        jsonObj(
            "id" to g.id.toJson(),
            "name" to g.name.toJson(),
            "description" to g.description.toJson(),
            "countryCode" to g.countryCode.toJson(),
            "region" to g.region.toJson(),
            "locality" to g.locality.toJson(),
            "latitude" to g.latitude.toJson(),
            "longitude" to g.longitude.toJson(),
            "timezone" to g.timezone.toJson(),
            "hemisphere" to g.hemisphere.id.toJson(),
            "status" to g.status.id.toJson(),
            "createdAt" to g.createdAt.toJson(),
            "updatedAt" to g.updatedAt.toJson(),
            "lastSpringFrostMonth" to g.lastSpringFrostMonth.toJson(),
            "lastSpringFrostDay" to g.lastSpringFrostDay.toJson(),
            "firstAutumnFrostMonth" to g.firstAutumnFrostMonth.toJson(),
            "firstAutumnFrostDay" to g.firstAutumnFrostDay.toJson(),
            "hardinessZone" to g.hardinessZone.toJson(),
            "frostDatesUserConfirmed" to g.frostDatesUserConfirmed.toJson(),
        )

    private fun encodePreference(p: GardenPreference): JsonValue =
        jsonObj("gardenId" to p.gardenId.toJson(), "key" to p.key.id.toJson(), "priority" to p.priority.id.toJson())

    private fun encodePlantPreference(p: GardenPlantPreference): JsonValue =
        jsonObj("gardenId" to p.gardenId.toJson(), "plantId" to p.plantId.toJson(), "kind" to p.kind.id.toJson())

    private fun encodeArea(a: Area): JsonValue =
        jsonObj(
            "id" to a.id.toJson(),
            "gardenId" to a.gardenId.toJson(),
            "name" to a.name.toJson(),
            "areaType" to a.areaType.id.toJson(),
            "description" to a.description.toJson(),
            "geometry" to encodeGeometry(a.geometry),
            "status" to a.status?.id.toJson(),
            "createdAt" to a.createdAt.toJson(),
            "updatedAt" to a.updatedAt.toJson(),
        )

    private fun encodeGrowingSpace(s: GrowingSpace): JsonValue =
        jsonObj(
            "id" to s.id.toJson(),
            "gardenId" to s.gardenId.toJson(),
            "name" to s.name.toJson(),
            "spaceType" to s.spaceType.id.toJson(),
            "status" to s.status.id.toJson(),
            "geometry" to encodeGeometry(s.geometry),
            "lengthMetres" to s.lengthMetres.toJson(),
            "widthMetres" to s.widthMetres.toJson(),
            "heightMetres" to s.heightMetres.toJson(),
            "diameterMetres" to s.diameterMetres.toJson(),
            "areaSquareMetres" to s.areaSquareMetres.toJson(),
            "volumeCubicMetres" to s.volumeCubicMetres.toJson(),
            "description" to s.description.toJson(),
            "areaId" to s.areaId.toJson(),
            "notes" to s.notes.toJson(),
            "createdAt" to s.createdAt.toJson(),
            "updatedAt" to s.updatedAt.toJson(),
        )

    private fun encodeSpatialObject(o: SpatialObject): JsonValue =
        jsonObj(
            "id" to o.id.toJson(),
            "gardenId" to o.gardenId.toJson(),
            "objectType" to o.objectType.id.toJson(),
            "geometry" to encodeGeometry(o.geometry),
            "status" to o.status.id.toJson(),
            "name" to o.name.toJson(),
            "description" to o.description.toJson(),
            "areaId" to o.areaId.toJson(),
            "notes" to o.notes.toJson(),
            "createdAt" to o.createdAt.toJson(),
            "updatedAt" to o.updatedAt.toJson(),
        )

    private fun encodePlantInstance(p: PlantInstance): JsonValue =
        jsonObj(
            "id" to p.id.toJson(),
            "gardenId" to p.gardenId.toJson(),
            "plantId" to p.plantId.toJson(),
            "status" to p.status.id.toJson(),
            "cultivarId" to p.cultivarId.toJson(),
            "growingSpaceId" to p.growingSpaceId.toJson(),
            "spatialObjectId" to p.spatialObjectId.toJson(),
            "name" to p.name.toJson(),
            "quantity" to p.quantity.toJson(),
            "plannedDate" to encodeKnownDate(p.plannedDate),
            "plantedDate" to encodeKnownDate(p.plantedDate),
            "expectedEndDate" to encodeKnownDate(p.expectedEndDate),
            "removedDate" to encodeKnownDate(p.removedDate),
            "plantingStock" to p.plantingStock?.id.toJson(),
            "lifecycle" to p.lifecycle?.id.toJson(),
            "geometry" to encodeGeometry(p.geometry),
            "iconKey" to p.iconKey.toJson(),
            "notes" to p.notes.toJson(),
            "createdAt" to p.createdAt.toJson(),
            "updatedAt" to p.updatedAt.toJson(),
        )

    private fun encodeSoilRecord(s: SoilRecord): JsonValue =
        jsonObj(
            "id" to s.id.toJson(),
            "gardenId" to s.gardenId.toJson(),
            "status" to s.status.id.toJson(),
            "areaId" to s.areaId.toJson(),
            "growingSpaceId" to s.growingSpaceId.toJson(),
            "name" to s.name.toJson(),
            "notes" to s.notes.toJson(),
            "createdAt" to s.createdAt.toJson(),
            "updatedAt" to s.updatedAt.toJson(),
        )

    private fun encodeMeasurement(m: Measurement): JsonValue =
        jsonObj(
            "id" to m.id.toJson(),
            "gardenId" to m.gardenId.toJson(),
            "property" to m.property.id.toJson(),
            "value" to m.value.toJson(),
            "unit" to m.unit.id.toJson(),
            "measuredAt" to encodeKnownDate(m.measuredAt),
            "confidence" to m.confidence.id.toJson(),
            "areaId" to m.areaId.toJson(),
            "growingSpaceId" to m.growingSpaceId.toJson(),
            "spatialObjectId" to m.spatialObjectId.toJson(),
            "plantInstanceId" to m.plantInstanceId.toJson(),
            "sourceId" to m.sourceId.toJson(),
            "notes" to m.notes.toJson(),
            "createdAt" to m.createdAt.toJson(),
        )

    private fun encodeObservation(o: Observation): JsonValue =
        jsonObj(
            "id" to o.id.toJson(),
            "activityId" to o.activityId.toJson(),
            "gardenId" to o.gardenId.toJson(),
            "observedAt" to o.observedAt.toJson(),
            "observationType" to o.observationType.id.toJson(),
            "confidence" to o.confidence.id.toJson(),
            "areaId" to o.areaId.toJson(),
            "growingSpaceId" to o.growingSpaceId.toJson(),
            "spatialObjectId" to o.spatialObjectId.toJson(),
            "plantInstanceId" to o.plantInstanceId.toJson(),
            "structuredValues" to o.structuredValues.toJson(),
            "notes" to o.notes.toJson(),
            "createdAt" to o.createdAt.toJson(),
        )

    private fun encodeActivity(a: Activity): JsonValue =
        jsonObj(
            "id" to a.id.toJson(),
            "gardenId" to a.gardenId.toJson(),
            "activityType" to a.activityType.id.toJson(),
            "occurredAt" to a.occurredAt.toJson(),
            "createdAt" to a.createdAt.toJson(),
            "areaId" to a.areaId.toJson(),
            "growingSpaceId" to a.growingSpaceId.toJson(),
            "spatialObjectId" to a.spatialObjectId.toJson(),
            "plantInstanceId" to a.plantInstanceId.toJson(),
            "planId" to a.planId.toJson(),
            "quantity" to a.quantity.toJson(),
            "unit" to a.unit?.id.toJson(),
            "detail" to encodeActivityDetail(a.detail),
            "dataOrigin" to a.dataOrigin?.id.toJson(),
            "status" to a.status?.id.toJson(),
            "notes" to a.notes.toJson(),
        )

    private fun encodeActivityDetail(detail: ActivityDetail): JsonValue =
        when (detail) {
            ActivityDetail.Plain -> jsonObj("kind" to "plain".toJson())
            is ActivityDetail.Planting -> jsonObj("kind" to "planting".toJson(), "method" to detail.method?.id.toJson())
            is ActivityDetail.Watering -> jsonObj("kind" to "watering".toJson(), "method" to detail.method?.id.toJson())
            is ActivityDetail.Feeding -> jsonObj("kind" to "feeding".toJson(), "method" to detail.method?.id.toJson())
            is ActivityDetail.Pruning -> jsonObj("kind" to "pruning".toJson(), "method" to detail.method?.id.toJson())
            is ActivityDetail.SoilWork -> jsonObj("kind" to "soil_work".toJson(), "method" to detail.method?.id.toJson())
            is ActivityDetail.Intervention -> jsonObj("kind" to "intervention".toJson(), "method" to detail.method?.id.toJson())
        }

    private fun encodeHarvest(h: Harvest): JsonValue =
        jsonObj(
            "id" to h.id.toJson(),
            "activityId" to h.activityId.toJson(),
            "gardenId" to h.gardenId.toJson(),
            "date" to encodeKnownDate(h.date),
            "quantity" to h.quantity.toJson(),
            "unit" to h.unit.id.toJson(),
            "sizeCategory" to h.sizeCategory?.id.toJson(),
            "preservationMethod" to h.preservationMethod?.id.toJson(),
            "plantInstanceId" to h.plantInstanceId.toJson(),
            "growingSpaceId" to h.growingSpaceId.toJson(),
            "notes" to h.notes.toJson(),
            "createdAt" to h.createdAt.toJson(),
        )

    private fun encodeHarvestLoss(l: HarvestLoss): JsonValue =
        jsonObj(
            "id" to l.id.toJson(),
            "gardenId" to l.gardenId.toJson(),
            "date" to encodeKnownDate(l.date),
            "quantity" to l.quantity.toJson(),
            "unit" to l.unit.id.toJson(),
            "activityId" to l.activityId.toJson(),
            "cause" to l.cause?.id.toJson(),
            "severity" to l.severity?.id.toJson(),
            "plantInstanceId" to l.plantInstanceId.toJson(),
            "growingSpaceId" to l.growingSpaceId.toJson(),
            "notes" to l.notes.toJson(),
            "createdAt" to l.createdAt.toJson(),
        )

    private fun encodeProblem(p: Problem): JsonValue =
        jsonObj(
            "id" to p.id.toJson(),
            "gardenId" to p.gardenId.toJson(),
            "name" to p.name.toJson(),
            "problemType" to p.problemType.id.toJson(),
            "status" to p.status.id.toJson(),
            "severity" to p.severity?.id.toJson(),
            "confidence" to p.confidence?.id.toJson(),
            "recordStatus" to p.recordStatus?.id.toJson(),
            "description" to p.description.toJson(),
            "areaId" to p.areaId.toJson(),
            "growingSpaceId" to p.growingSpaceId.toJson(),
            "plantInstanceId" to p.plantInstanceId.toJson(),
            "priority" to p.priority?.id.toJson(),
            "notes" to p.notes.toJson(),
            "createdAt" to p.createdAt.toJson(),
            "updatedAt" to p.updatedAt.toJson(),
            "resolvedAt" to p.resolvedAt.toJson(),
        )

    private fun encodePlan(p: Plan): JsonValue =
        jsonObj(
            "id" to p.id.toJson(),
            "gardenId" to p.gardenId.toJson(),
            "planType" to p.planType.id.toJson(),
            "status" to p.status.id.toJson(),
            "recordStatus" to p.recordStatus?.id.toJson(),
            "plannedStart" to encodeKnownDate(p.plannedStart),
            "plannedEnd" to encodeKnownDate(p.plannedEnd),
            "quantity" to p.quantity.toJson(),
            "unit" to p.unit?.id.toJson(),
            "priority" to p.priority?.id.toJson(),
            "notes" to p.notes.toJson(),
            "recurrence" to p.recurrence?.id.toJson(),
            "recurrenceIntervalDays" to p.recurrenceIntervalDays.toJson(),
            "recurrenceDaysOfWeek" to p.recurrenceDaysOfWeek.toJson(),
            "skippedOccurrenceCount" to p.skippedOccurrenceCount.toJson(),
            "createdAt" to p.createdAt.toJson(),
            "updatedAt" to p.updatedAt.toJson(),
        )

    private fun encodePlanTarget(t: PlanTarget): JsonValue =
        jsonObj(
            "planId" to t.planId.toJson(),
            "targetType" to t.targetType.id.toJson(),
            "targetId" to t.targetId.toJson(),
            "completedAt" to t.completedAt.toJson(),
            "notes" to t.notes.toJson(),
        )

    private fun encodeRecommendation(r: Recommendation): JsonValue =
        jsonObj(
            "id" to r.id.toJson(),
            "gardenId" to r.gardenId.toJson(),
            "subjectType" to r.subjectType.id.toJson(),
            "subjectId" to r.subjectId.toJson(),
            "recommendationType" to r.recommendationType.id.toJson(),
            "status" to r.status.id.toJson(),
            "confidence" to r.confidence.id.toJson(),
            "overallResult" to r.overallResult.toJson(),
            "expiresAt" to r.expiresAt.toJson(),
            "context" to r.context.toJson(),
            "notes" to r.notes.toJson(),
            "createdAt" to r.createdAt.toJson(),
        )

    private fun encodeFactor(f: RecommendationFactor): JsonValue =
        jsonObj(
            "id" to f.id.toJson(),
            "recommendationId" to f.recommendationId.toJson(),
            "dimension" to f.dimension.id.toJson(),
            "result" to f.result.id.toJson(),
            "confidence" to f.confidence.id.toJson(),
            "weight" to f.weight.toJson(),
            "reasonType" to f.reasonType?.id.toJson(),
            "notes" to f.notes.toJson(),
        )

    private fun encodeEvidence(e: RecommendationEvidence): JsonValue =
        jsonObj(
            "id" to e.id.toJson(),
            "recommendationId" to e.recommendationId.toJson(),
            "sourceType" to e.sourceType.id.toJson(),
            "sourceId" to e.sourceId.toJson(),
            "role" to e.role?.id.toJson(),
            "notes" to e.notes.toJson(),
        )

    private fun encodeDecision(d: UserDecision): JsonValue =
        jsonObj(
            "id" to d.id.toJson(),
            "gardenId" to d.gardenId.toJson(),
            "decisionType" to d.decisionType.id.toJson(),
            "decidedAt" to d.decidedAt.toJson(),
            "recommendationId" to d.recommendationId.toJson(),
            "planId" to d.planId.toJson(),
            "reason" to d.reason.toJson(),
            "notes" to d.notes.toJson(),
            "createdAt" to d.createdAt.toJson(),
        )

    private fun encodeInboxItem(i: InboxItem): JsonValue =
        jsonObj(
            "id" to i.id.toJson(),
            "gardenId" to i.gardenId.toJson(),
            "itemType" to i.itemType.id.toJson(),
            "priority" to i.priority.id.toJson(),
            "status" to i.status.id.toJson(),
            "title" to i.title.toJson(),
            "description" to i.description.toJson(),
            "relatedEntityType" to i.relatedEntityType?.id.toJson(),
            "relatedEntityId" to i.relatedEntityId.toJson(),
            "dueAt" to i.dueAt.toJson(),
            "mutedUntil" to i.mutedUntil.toJson(),
            "createdAt" to i.createdAt.toJson(),
            "updatedAt" to i.updatedAt.toJson(),
        )

    private fun encodeExperiment(e: Experiment): JsonValue =
        jsonObj(
            "id" to e.id.toJson(),
            "gardenId" to e.gardenId.toJson(),
            "name" to e.name.toJson(),
            "question" to e.question.toJson(),
            "status" to e.status.id.toJson(),
            "hypothesis" to e.hypothesis.toJson(),
            "startDate" to encodeKnownDate(e.startDate),
            "endDate" to encodeKnownDate(e.endDate),
            "notes" to e.notes.toJson(),
            "createdAt" to e.createdAt.toJson(),
            "updatedAt" to e.updatedAt.toJson(),
        )

    internal fun encodeSource(s: Source): JsonValue =
        jsonObj(
            "id" to s.id.toJson(),
            "sourceType" to s.sourceType.id.toJson(),
            "status" to s.status.id.toJson(),
            "createdAt" to s.createdAt.toJson(),
            "title" to s.title.toJson(),
            "authorOrOrganisation" to s.authorOrOrganisation.toJson(),
            "publicationDate" to encodeKnownDate(s.publicationDate),
            "accessDate" to encodeKnownDate(s.accessDate),
            "url" to s.url.toJson(),
            "geographicScope" to s.geographicScope?.id.toJson(),
            "hemisphere" to s.hemisphere?.id.toJson(),
            "context" to s.context.toJson(),
            "notes" to s.notes.toJson(),
        )

    private fun encodeGrowingSpaceHistory(h: GrowingSpaceHistory): JsonValue =
        jsonObj(
            "id" to h.id.toJson(),
            "growingSpaceId" to h.growingSpaceId.toJson(),
            "geometry" to encodeGeometry(h.geometry),
            "lengthMetres" to h.lengthMetres.toJson(),
            "widthMetres" to h.widthMetres.toJson(),
            "heightMetres" to h.heightMetres.toJson(),
            "diameterMetres" to h.diameterMetres.toJson(),
            "areaSquareMetres" to h.areaSquareMetres.toJson(),
            "volumeCubicMetres" to h.volumeCubicMetres.toJson(),
            "validFrom" to h.validFrom.toJson(),
            "validTo" to h.validTo.toJson(),
            "recordedAt" to h.recordedAt.toJson(),
            "reason" to h.reason.toJson(),
        )

    private fun encodeSpatialObjectHistory(h: SpatialObjectHistory): JsonValue =
        jsonObj(
            "id" to h.id.toJson(),
            "spatialObjectId" to h.spatialObjectId.toJson(),
            "geometry" to encodeGeometry(h.geometry),
            "validFrom" to h.validFrom.toJson(),
            "validTo" to h.validTo.toJson(),
            "recordedAt" to h.recordedAt.toJson(),
            "reason" to h.reason.toJson(),
        )

    private fun encodePlantInstanceHistory(h: PlantInstanceHistory): JsonValue =
        jsonObj(
            "id" to h.id.toJson(),
            "plantInstanceId" to h.plantInstanceId.toJson(),
            "growingSpaceId" to h.growingSpaceId.toJson(),
            "spatialObjectId" to h.spatialObjectId.toJson(),
            "geometry" to encodeGeometry(h.geometry),
            "validFrom" to h.validFrom.toJson(),
            "validTo" to h.validTo.toJson(),
            "recordedAt" to h.recordedAt.toJson(),
            "reason" to h.reason.toJson(),
        )

    private fun encodeProblemObservation(link: ProblemObservation): JsonValue =
        jsonObj(
            "problemId" to link.problemId.toJson(),
            "observationId" to link.observationId.toJson(),
            "evidenceDirection" to link.evidenceDirection?.id.toJson(),
            "notes" to link.notes.toJson(),
        )

    private fun encodeExperimentLink(link: ExperimentLink): JsonValue =
        jsonObj(
            "experimentId" to link.experimentId.toJson(),
            "linkedType" to link.linkedType.id.toJson(),
            "linkedId" to link.linkedId.toJson(),
            "notes" to link.notes.toJson(),
        )

    private fun encodeGeometry(geometry: Geometry?): JsonValue =
        when (geometry) {
            null -> JsonValue.JsonNull
            is Geometry.Point ->
                jsonObj("type" to "point".toJson(), "at" to jsonObj("x" to geometry.at.x.toJson(), "y" to geometry.at.y.toJson()))
            is Geometry.LineString ->
                jsonObj(
                    "type" to "line".toJson(),
                    "vertices" to geometry.vertices.toJsonArray { jsonObj("x" to it.x.toJson(), "y" to it.y.toJson()) },
                )
            is Geometry.Polygon ->
                jsonObj(
                    "type" to "polygon".toJson(),
                    "ring" to geometry.ring.toJsonArray { jsonObj("x" to it.x.toJson(), "y" to it.y.toJson()) },
                )
        }

    private fun encodeKnownDate(date: KnownDate?): JsonValue =
        if (date == null) {
            JsonValue.JsonNull
        } else {
            jsonObj("date" to date.date.toString().toJson(), "time" to date.time?.toString().toJson())
        }
}
