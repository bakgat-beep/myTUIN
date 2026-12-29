package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.data.dao.ExperimentDao
import com.mytuin.gardenplanner.data.dao.ExperimentLinkDao
import com.mytuin.gardenplanner.data.dao.GardenDao
import com.mytuin.gardenplanner.data.dao.GrowingSpaceDao
import com.mytuin.gardenplanner.data.dao.MeasurementDao
import com.mytuin.gardenplanner.data.dao.PlantDao
import com.mytuin.gardenplanner.data.dao.PlantProblemRelationshipDao
import com.mytuin.gardenplanner.data.dao.PlantRelationshipDao
import com.mytuin.gardenplanner.data.dao.PlantSourceDao
import com.mytuin.gardenplanner.data.dao.ProblemDao
import com.mytuin.gardenplanner.data.dao.RecommendationDao
import com.mytuin.gardenplanner.data.dao.RecommendationEvidenceDao
import com.mytuin.gardenplanner.domain.model.garden.SourceExperimentCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceMeasurementCitation
import com.mytuin.gardenplanner.domain.model.garden.SourcePlantCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceProblemCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceRecommendationCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceRelationshipCitation
import com.mytuin.gardenplanner.domain.model.garden.SourceUsageSummary
import com.mytuin.gardenplanner.domain.repository.SourceUsageRepository
import com.mytuin.gardenplanner.domain.vocabulary.ExperimentLinkType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationEvidenceSourceType
import com.mytuin.gardenplanner.domain.vocabulary.RecommendationSubjectType
import javax.inject.Inject

@Suppress("LongParameterList")
class SourceUsageRepositoryImpl
    @Inject
    constructor(
        private val plantSourceDao: PlantSourceDao,
        private val plantRelationshipDao: PlantRelationshipDao,
        private val plantProblemRelationshipDao: PlantProblemRelationshipDao,
        private val plantDao: PlantDao,
        private val problemDao: ProblemDao,
        private val measurementDao: MeasurementDao,
        private val growingSpaceDao: GrowingSpaceDao,
        private val gardenDao: GardenDao,
        private val recommendationEvidenceDao: RecommendationEvidenceDao,
        private val recommendationDao: RecommendationDao,
        private val experimentLinkDao: ExperimentLinkDao,
        private val experimentDao: ExperimentDao,
    ) : SourceUsageRepository {
        override suspend fun getSourceUsages(sourceId: String): SourceUsageSummary {
            val names = UsageNameCache()
            val measurementRows = measurementDao.getForSource(sourceId)
            val recommendationCitations = loadRecommendationCitations(sourceId, names)
            return SourceUsageSummary(
                sourceId = sourceId,
                plantCitations = loadPlantCitations(sourceId, names),
                relationshipCitations = loadRelationshipCitations(sourceId, names),
                problemCitations = loadProblemCitations(sourceId, names),
                measurementCitations = loadMeasurementCitations(measurementRows, names),
                recommendationCitations = recommendationCitations,
                experimentCitations = loadExperimentCitations(measurementRows, recommendationCitations),
            )
        }

        private suspend fun loadPlantCitations(
            sourceId: String,
            names: UsageNameCache,
        ): List<SourcePlantCitation> =
            plantSourceDao
                .getForSource(sourceId)
                .map { link ->
                    SourcePlantCitation(
                        plantId = link.plant_id,
                        plantName = names.plant(link.plant_id),
                        relationship = link.source_relationship,
                        notes = link.notes,
                    )
                }.sortedBy { it.plantName }

        private suspend fun loadRelationshipCitations(
            sourceId: String,
            names: UsageNameCache,
        ): List<SourceRelationshipCitation> =
            plantRelationshipDao
                .getForSource(sourceId)
                .map { rel ->
                    SourceRelationshipCitation(
                        plantId = rel.plant_id,
                        plantName = names.plant(rel.plant_id),
                        relatedPlantId = rel.related_plant_id,
                        relatedPlantName = names.plant(rel.related_plant_id),
                        relationshipType = rel.relationship_type,
                    )
                }.sortedBy { it.plantName }

        private suspend fun loadProblemCitations(
            sourceId: String,
            names: UsageNameCache,
        ): List<SourceProblemCitation> =
            plantProblemRelationshipDao
                .getForSource(sourceId)
                .map { rel ->
                    SourceProblemCitation(
                        plantId = rel.plant_id,
                        plantName = names.plant(rel.plant_id),
                        problemId = rel.problem_id,
                        problemName = names.problem(rel.problem_id),
                        relationshipType = rel.relationship_type,
                    )
                }.sortedBy { it.plantName }

        private suspend fun loadMeasurementCitations(
            rows: List<com.mytuin.gardenplanner.data.entities.MeasurementEntity>,
            names: UsageNameCache,
        ): List<SourceMeasurementCitation> =
            rows.map { row ->
                SourceMeasurementCitation(
                    measurementId = row.id,
                    gardenId = row.garden_id,
                    gardenName = names.garden(row.garden_id),
                    spaceId = row.growing_space_id,
                    spaceName = row.growing_space_id?.let { names.space(it) },
                    property = row.property,
                    value = row.value,
                    unit = row.unit,
                    measuredAt =
                        requireNotNull(
                            knownDateFromEntity(row.measured_at_epoch_day, row.measured_at_time_of_day_millis),
                        ),
                )
            }

        private suspend fun loadRecommendationCitations(
            sourceId: String,
            names: UsageNameCache,
        ): List<SourceRecommendationCitation> {
            val evidenceRows =
                recommendationEvidenceDao.getBySourceRef(
                    sourceType = RecommendationEvidenceSourceType.SOURCE,
                    sourceId = sourceId,
                )
            if (evidenceRows.isEmpty()) return emptyList()
            val recommendationIds = evidenceRows.map { it.recommendation_id }.distinct()
            val recommendationsById =
                recommendationIds
                    .chunked(SQLITE_MAX_BIND_PARAMS)
                    .flatMap { chunk -> recommendationDao.getByIds(chunk) }
                    .associateBy { it.id }
            return evidenceRows.mapNotNull { evidence ->
                val rec = recommendationsById[evidence.recommendation_id] ?: return@mapNotNull null
                val subjectLabel =
                    when (rec.subject_type) {
                        RecommendationSubjectType.PLANT -> names.plant(rec.subject_id)
                        RecommendationSubjectType.GROWING_SPACE -> names.space(rec.subject_id)
                        else -> null
                    }
                SourceRecommendationCitation(
                    recommendationId = rec.id,
                    gardenId = rec.garden_id,
                    subjectType = rec.subject_type,
                    subjectId = rec.subject_id,
                    subjectLabel = subjectLabel,
                    overallResult = rec.overall_result,
                    role = evidence.role,
                )
            }
        }

        private suspend fun loadExperimentCitations(
            measurementRows: List<com.mytuin.gardenplanner.data.entities.MeasurementEntity>,
            recommendationCitations: List<SourceRecommendationCitation>,
        ): List<SourceExperimentCitation> {
            val experimentIds = linkedSetOf<String>()
            val measurementIds = measurementRows.map { it.id }.distinct()
            measurementIds.chunked(SQLITE_MAX_BIND_PARAMS).forEach { chunk ->
                experimentLinkDao
                    .getByLinkedRefs(ExperimentLinkType.MEASUREMENT, chunk)
                    .forEach { experimentIds += it.experiment_id }
            }
            val recommendationIds = recommendationCitations.map { it.recommendationId }.distinct()
            recommendationIds.chunked(SQLITE_MAX_BIND_PARAMS).forEach { chunk ->
                experimentLinkDao
                    .getByLinkedRefs(ExperimentLinkType.RECOMMENDATION, chunk)
                    .forEach { experimentIds += it.experiment_id }
            }
            if (experimentIds.isEmpty()) return emptyList()
            return experimentIds
                .toList()
                .chunked(SQLITE_MAX_BIND_PARAMS)
                .flatMap { chunk -> experimentDao.getByIds(chunk) }
                .map { exp ->
                    SourceExperimentCitation(
                        experimentId = exp.id,
                        gardenId = exp.garden_id,
                        name = exp.name,
                        status = exp.status,
                    )
                }.sortedBy { it.name }
        }

        private companion object {
            const val SQLITE_MAX_BIND_PARAMS = 900
        }

        private inner class UsageNameCache {
            private val plants = mutableMapOf<String, String>()
            private val spaces = mutableMapOf<String, String?>()
            private val gardens = mutableMapOf<String, String>()
            private val problems = mutableMapOf<String, String>()

            suspend fun plant(id: String): String = plants.getOrPut(id) { plantDao.getById(id)?.canonical_name ?: id }

            suspend fun space(id: String): String? = spaces.getOrPut(id) { growingSpaceDao.getById(id)?.name }

            suspend fun garden(id: String): String = gardens.getOrPut(id) { gardenDao.getById(id)?.name ?: id }

            suspend fun problem(id: String): String = problems.getOrPut(id) { problemDao.getById(id)?.name ?: id }
        }
    }
