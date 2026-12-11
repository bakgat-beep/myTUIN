package com.mytuin.gardenplanner.domain.usecases.recommendation

import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.model.garden.Experiment
import com.mytuin.gardenplanner.domain.model.garden.ExperimentLink
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.Harvest
import com.mytuin.gardenplanner.domain.model.garden.HarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.Measurement
import com.mytuin.gardenplanner.domain.model.garden.Plan
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.Problem
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.model.plant.Plant
import com.mytuin.gardenplanner.domain.model.recommendation.Recommendation
import com.mytuin.gardenplanner.domain.model.recommendation.UserDecision
import com.mytuin.gardenplanner.domain.recommendations.PersonalFinding
import com.mytuin.gardenplanner.domain.recommendations.PersonalFindingsEngine
import com.mytuin.gardenplanner.domain.recommendations.PersonalFindingsInput
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.ExperimentRepository
import com.mytuin.gardenplanner.domain.repository.GardenRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.HarvestLossRepository
import com.mytuin.gardenplanner.domain.repository.HarvestRepository
import com.mytuin.gardenplanner.domain.repository.MeasurementRepository
import com.mytuin.gardenplanner.domain.repository.PlanRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.repository.ProblemRepository
import com.mytuin.gardenplanner.domain.repository.RecommendationRepository
import com.mytuin.gardenplanner.domain.repository.UserDecisionRepository
import com.mytuin.gardenplanner.domain.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveGardenFindings
    @Inject
    constructor(
        private val gardenRepository: GardenRepository,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantRepository: PlantRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val harvestRepository: HarvestRepository,
        private val harvestLossRepository: HarvestLossRepository,
        private val measurementRepository: MeasurementRepository,
        private val problemRepository: ProblemRepository,
        private val experimentRepository: ExperimentRepository,
        private val recommendationRepository: RecommendationRepository,
        private val userDecisionRepository: UserDecisionRepository,
        private val planRepository: PlanRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val clock: Clock,
    ) {
        fun observeFindingsInGarden(gardenId: String): Flow<List<PersonalFinding>> =
            gardenRepository.observeGarden(gardenId).flatMapLatest { garden ->
                if (garden == null) {
                    flowOf(emptyList())
                } else {
                    observeForResolvedGarden(garden)
                }
            }

        private fun observeForResolvedGarden(garden: Garden): Flow<List<PersonalFinding>> =
            combine(
                observeCropRecords(garden.id),
                observeConditionAndTrials(garden.id),
                observePlanningRecords(garden.id),
            ) { crops, conds, planning ->
                PersonalFindingsEngine.derive(
                    PersonalFindingsInput(
                        gardenId = garden.id,
                        gardenName = garden.name,
                        zoneId = garden.resolvedZoneId(),
                        unitSystem = conds.unitSystem,
                        spaces = crops.spaces,
                        plants = crops.plants,
                        plantInstances = crops.instances,
                        harvests = crops.harvests,
                        harvestLosses = crops.losses,
                        measurements = conds.measurements,
                        problems = conds.problems,
                        experiments = conds.experiments,
                        experimentLinks = conds.experimentLinks,
                        recommendations = planning.recommendations,
                        userDecisions = planning.userDecisions,
                        plans = planning.plans,
                        nowMillis = clock.nowMillis(),
                    ),
                )
            }

        private fun observeCropRecords(gardenId: String): Flow<CropBundle> =
            combine(
                growingSpaceRepository.observeGrowingSpacesInGarden(gardenId, includeArchived = false),
                plantRepository.observePlants(),
                plantInstanceRepository.observePlantInstancesInGarden(gardenId, includeArchived = true),
                harvestRepository.observeHarvestsInGarden(gardenId),
                harvestLossRepository.observeHarvestLossesInGarden(gardenId),
            ) { spaces, plants, instances, harvests, losses ->
                CropBundle(spaces, plants, instances, harvests, losses)
            }

        private fun observeConditionAndTrials(gardenId: String): Flow<ConditionAndTrialBundle> {
            val experimentsWithLinksFlow =
                experimentRepository.observeExperimentsInGarden(gardenId).flatMapLatest { experiments ->
                    if (experiments.isEmpty()) {
                        flowOf(emptyList<Experiment>() to emptyMap())
                    } else {
                        combine(
                            experiments.map { exp ->
                                experimentRepository.observeLinksForExperiment(exp.id).map { links -> exp.id to links }
                            },
                        ) { pairs ->
                            experiments to pairs.toMap()
                        }
                    }
                }
            return combine(
                measurementRepository.observeMeasurementsInGarden(gardenId),
                problemRepository.observeProblemsInGarden(gardenId),
                experimentsWithLinksFlow,
                displayPreferencesRepository.preferences,
            ) { measurements, problems, (experiments, links), prefs ->
                ConditionAndTrialBundle(measurements, problems, experiments, links, prefs.unitSystem)
            }
        }

        private fun observePlanningRecords(gardenId: String): Flow<PlanningBundle> =
            combine(
                recommendationRepository.observeRecommendationsInGarden(gardenId),
                userDecisionRepository.observeUserDecisionsInGarden(gardenId),
                planRepository.observePlansInGarden(gardenId, includeArchived = true),
            ) { recs, decisions, plans ->
                PlanningBundle(recs, decisions, plans)
            }

        private data class CropBundle(
            val spaces: List<GrowingSpace>,
            val plants: List<Plant>,
            val instances: List<PlantInstance>,
            val harvests: List<Harvest>,
            val losses: List<HarvestLoss>,
        )

        private data class ConditionAndTrialBundle(
            val measurements: List<Measurement>,
            val problems: List<Problem>,
            val experiments: List<Experiment>,
            val experimentLinks: Map<String, List<ExperimentLink>>,
            val unitSystem: UnitSystem,
        )

        private data class PlanningBundle(
            val recommendations: List<Recommendation>,
            val userDecisions: List<UserDecision>,
            val plans: List<Plan>,
        )
    }
