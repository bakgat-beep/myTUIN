package com.mytuin.gardenplanner.data.repositories

import android.database.sqlite.SQLiteConstraintException
import com.mytuin.gardenplanner.data.dao.AreaDao
import com.mytuin.gardenplanner.data.dao.GardenDao
import com.mytuin.gardenplanner.data.dao.GrowingSpaceDao
import com.mytuin.gardenplanner.data.dao.ObservationDao
import com.mytuin.gardenplanner.data.dao.PlantInstanceDao
import com.mytuin.gardenplanner.data.dao.ProblemDao
import com.mytuin.gardenplanner.data.dao.ProblemObservationDao
import com.mytuin.gardenplanner.data.entities.ProblemObservationEntity
import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.ProblemObservation
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.vocabulary.ProblemEvidenceDirection
import com.mytuin.gardenplanner.domain.vocabulary.ProblemStatus
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Problem has four foreign keys on insert, so a bare
 * SQLiteConstraintException cannot say which one failed. This
 * implementation pre-checks each optional parent, following the
 * established pattern.
 *
 * The Observation link methods pre-check both parents and use
 * REPLACE for upsert, so re-linking the same pair overwrites the
 * evidence direction without raising a constraint error.
 */
class ProblemRepositoryImpl
    @Inject
    constructor(
        private val problemDao: ProblemDao,
        private val problemObservationDao: ProblemObservationDao,
        private val gardenDao: GardenDao,
        private val areaDao: AreaDao,
        private val growingSpaceDao: GrowingSpaceDao,
        private val plantInstanceDao: PlantInstanceDao,
        private val observationDao: ObservationDao,
    ) : ProblemRepository {
        override fun observeProblemsInGarden(
            gardenId: String,
            includeArchived: Boolean,
        ): Flow<List<Problem>> {
            val source =
                if (includeArchived) {
                    problemDao.observeAllForGarden(gardenId)
                } else {
                    problemDao.observeActiveForGarden(gardenId)
                }
            return source.map { rows -> rows.map { it.toDomain() } }
        }

        override fun observeProblemsForPlantInstance(
            plantInstanceId: String,
            includeArchived: Boolean,
        ): Flow<List<Problem>> {
            val source =
                if (includeArchived) {
                    problemDao.observeAllForPlantInstance(plantInstanceId)
                } else {
                    problemDao.observeActiveForPlantInstance(plantInstanceId)
                }
            return source.map { rows -> rows.map { it.toDomain() } }
        }

        override fun observeProblemsInGrowingSpace(
            growingSpaceId: String,
            includeArchived: Boolean,
        ): Flow<List<Problem>> {
            val source =
                if (includeArchived) {
                    problemDao.observeAllForGrowingSpace(growingSpaceId)
                } else {
                    problemDao.observeActiveForGrowingSpace(growingSpaceId)
                }
            return source.map { rows -> rows.map { it.toDomain() } }
        }

        override fun observeProblem(id: String): Flow<Problem?> = problemDao.observeById(id).map { it?.toDomain() }

        override suspend fun getProblem(id: String): Problem? = problemDao.getById(id)?.toDomain()

        override suspend fun insert(problem: Problem) {
            requireGardenExists(problem.gardenId)
            problem.areaId?.let { requireAreaInGarden(it, problem.gardenId) }
            problem.growingSpaceId?.let { requireGrowingSpaceInGarden(it, problem.gardenId) }
            problem.plantInstanceId?.let { requirePlantInstanceInGarden(it, problem.gardenId) }
            try {
                problemDao.insert(problem.toEntity())
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "problem",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
            }
        }

        override suspend fun update(problem: Problem) {
            requireGardenExists(problem.gardenId)
            problem.areaId?.let { requireAreaInGarden(it, problem.gardenId) }
            problem.growingSpaceId?.let { requireGrowingSpaceInGarden(it, problem.gardenId) }
            problem.plantInstanceId?.let { requirePlantInstanceInGarden(it, problem.gardenId) }
            val existing =
                problemDao.getById(problem.id)
                    ?: throw NotFoundError("Problem", problem.id)
            if (existing.garden_id != problem.gardenId && problemObservationDao.countForProblem(problem.id) > 0) {
                throw ValidationError(
                    field = "garden_id",
                    reason = "Cannot move problem ${problem.id} to another garden while observations are linked",
                )
            }
            try {
                val rows = problemDao.update(problem.toEntity())
                if (rows == 0) {
                    throw NotFoundError("Problem", problem.id)
                }
            } catch (e: SQLiteConstraintException) {
                throw ValidationError(
                    field = "problem",
                    reason = e.message ?: "constraint violation",
                    cause = e,
                )
            }
        }

        override suspend fun updateStatus(
            id: String,
            status: ProblemStatus,
            updatedAt: Long,
        ) {
            if (!problemDao.updateStatusAtomic(id, status, updatedAt)) {
                throw NotFoundError("Problem", id)
            }
        }

        override suspend fun archive(
            id: String,
            archivedAt: Long,
        ) {
            val rows = problemDao.updateRecordStatus(id, RecordStatus.ARCHIVED, archivedAt)
            if (rows == 0) {
                throw NotFoundError("Problem", id)
            }
        }

        override suspend fun restore(
            id: String,
            restoredAt: Long,
        ) {
            val rows = problemDao.updateRecordStatus(id, RecordStatus.ACTIVE, restoredAt)
            if (rows == 0) {
                throw NotFoundError("Problem", id)
            }
        }

        override fun observeLinkedObservations(problemId: String): Flow<List<ProblemObservation>> =
            problemObservationDao
                .observeForProblem(problemId)
                .map { rows -> rows.map { it.toDomain() } }

        override fun observeLinkedProblems(observationId: String): Flow<List<ProblemObservation>> =
            problemObservationDao
                .observeForObservation(observationId)
                .map { rows -> rows.map { it.toDomain() } }

        override suspend fun linkObservation(
            problemId: String,
            observationId: String,
            evidenceDirection: ProblemEvidenceDirection?,
            notes: String?,
        ) {
            val problem = requireProblemExists(problemId)
            val observation = requireObservationExists(observationId)
            if (problem.garden_id != observation.garden_id) {
                throw ValidationError(
                    field = "observation_id",
                    reason = "Observation $observationId belongs to a different garden than problem $problemId",
                )
            }
            problemObservationDao.upsert(
                ProblemObservationEntity(
                    problem_id = problemId,
                    observation_id = observationId,
                    evidence_direction = evidenceDirection,
                    notes = notes,
                ),
            )
        }

        override suspend fun unlinkObservation(
            problemId: String,
            observationId: String,
        ) {
            problemObservationDao.delete(problemId, observationId)
        }

        private suspend fun requireGardenExists(gardenId: String) {
            gardenDao.getById(gardenId)
                ?: throw ValidationError(
                    field = "garden_id",
                    reason = "Garden does not exist: $gardenId",
                )
        }

        private suspend fun requireAreaInGarden(
            areaId: String,
            gardenId: String,
        ) {
            val area =
                areaDao.getById(areaId)
                    ?: throw ValidationError(
                        field = "area_id",
                        reason = "Area does not exist: $areaId",
                    )
            if (area.garden_id != gardenId) {
                throw ValidationError(
                    field = "area_id",
                    reason = "Area $areaId belongs to a different garden",
                )
            }
        }

        private suspend fun requireGrowingSpaceInGarden(
            growingSpaceId: String,
            gardenId: String,
        ) {
            val space =
                growingSpaceDao.getById(growingSpaceId)
                    ?: throw ValidationError(
                        field = "growing_space_id",
                        reason = "GrowingSpace does not exist: $growingSpaceId",
                    )
            if (space.garden_id != gardenId) {
                throw ValidationError(
                    field = "growing_space_id",
                    reason = "GrowingSpace $growingSpaceId belongs to a different garden",
                )
            }
        }

        private suspend fun requirePlantInstanceInGarden(
            plantInstanceId: String,
            gardenId: String,
        ) {
            val instance =
                plantInstanceDao.getById(plantInstanceId)
                    ?: throw ValidationError(
                        field = "plant_instance_id",
                        reason = "PlantInstance does not exist: $plantInstanceId",
                    )
            if (instance.garden_id != gardenId) {
                throw ValidationError(
                    field = "plant_instance_id",
                    reason = "PlantInstance $plantInstanceId belongs to a different garden",
                )
            }
        }

        private suspend fun requireProblemExists(problemId: String) =
            problemDao.getById(problemId)
                ?: throw ValidationError(
                    field = "problem_id",
                    reason = "Problem does not exist: $problemId",
                )

        private suspend fun requireObservationExists(observationId: String) =
            observationDao.getById(observationId)
                ?: throw ValidationError(
                    field = "observation_id",
                    reason = "Observation does not exist: $observationId",
                )
    }
