package com.mytuin.gardenplanner.ui.activity

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.Garden
import com.mytuin.gardenplanner.domain.model.garden.GrowingSpace
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.NewActivity
import com.mytuin.gardenplanner.domain.model.garden.NewHarvest
import com.mytuin.gardenplanner.domain.model.garden.NewHarvestLoss
import com.mytuin.gardenplanner.domain.model.garden.NewObservation
import com.mytuin.gardenplanner.domain.model.garden.ObservationStructuredValues
import com.mytuin.gardenplanner.domain.model.garden.PlantInstance
import com.mytuin.gardenplanner.domain.model.garden.resolvedZoneId
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.domain.usecases.activity.ArchiveActivity
import com.mytuin.gardenplanner.domain.usecases.activity.CreateActivity
import com.mytuin.gardenplanner.domain.usecases.garden.ObserveActiveGarden
import com.mytuin.gardenplanner.domain.usecases.harvest.ArchiveHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.CreateHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.CreateHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.harvest.DeleteHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.observation.ArchiveObservation
import com.mytuin.gardenplanner.domain.usecases.observation.CreateObservation
import com.mytuin.gardenplanner.domain.validation.NumberInputParser
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.FeedingMethod
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PruningMethod
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import com.mytuin.gardenplanner.domain.vocabulary.SoilDrainage
import com.mytuin.gardenplanner.domain.vocabulary.SoilWorkMethod
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class QuickLogDisplayUnit(
    val canonicalUnit: QuantityUnit,
    val id: String,
    val label: String,
    private val convertToCanonical: (Double) -> Double,
) {
    LITRE(QuantityUnit.LITRE, "litre", "litre", { it }),
    MILLILITRE(QuantityUnit.MILLILITRE, "millilitre", "millilitre", { it }),
    US_GALLON(QuantityUnit.LITRE, "gallon", "gal (US)", { UnitConverter.gallonsToLitres(it) }),
    KILOGRAM(QuantityUnit.KILOGRAM, "kilogram", "kilogram", { it }),
    GRAM(QuantityUnit.GRAM, "gram", "gram", { it }),
    POUND(QuantityUnit.KILOGRAM, "pound", "lb", { UnitConverter.poundsToKg(it) }),
    OUNCE(QuantityUnit.GRAM, "ounce", "oz", { UnitConverter.ouncesToGrams(it) }),
    COUNT(QuantityUnit.COUNT, "count", "count", { it }),
    CONTAINER(QuantityUnit.CONTAINER, "container", "container", { it }),
    BASKET(QuantityUnit.BASKET, "basket", "basket", { it }),
    BUNCH(QuantityUnit.BUNCH, "bunch", "bunch", { it }),
    ;

    fun toCanonicalValue(raw: Double): Double = convertToCanonical(raw)

    companion object {
        fun fromCanonicalUnit(unit: QuantityUnit): QuickLogDisplayUnit? =
            when (unit) {
                QuantityUnit.LITRE -> LITRE
                QuantityUnit.MILLILITRE -> MILLILITRE
                QuantityUnit.KILOGRAM -> KILOGRAM
                QuantityUnit.GRAM -> GRAM
                QuantityUnit.COUNT -> COUNT
                QuantityUnit.CONTAINER -> CONTAINER
                QuantityUnit.BASKET -> BASKET
                QuantityUnit.BUNCH -> BUNCH
                else -> null
            }
    }
}

enum class ObservationQuickFinding(
    @StringRes val labelRes: Int,
    val noteTag: String,
    val types: Set<ObservationType>,
) {
    MOIST(R.string.quick_log_finding_moist, "Moist soil", setOf(ObservationType.SOIL, ObservationType.WATER)),
    DRY(R.string.quick_log_finding_dry, "Dry soil", setOf(ObservationType.SOIL, ObservationType.WATER)),
    POOLING(R.string.quick_log_finding_pooling, "Water pooling", setOf(ObservationType.SOIL, ObservationType.WATER)),
    COMPACTED(R.string.quick_log_finding_compacted, "Compacted", setOf(ObservationType.SOIL)),
    COMPOST_RICH(R.string.quick_log_finding_compost_rich, "Rich organic matter", setOf(ObservationType.SOIL)),
    DRAINAGE_SLOW(R.string.quick_log_finding_drainage_slow, "Slow drainage", setOf(ObservationType.SOIL, ObservationType.WATER)),
    RUNOFF(R.string.quick_log_finding_runoff, "Surface runoff", setOf(ObservationType.WATER)),
    NEW_GROWTH(R.string.quick_log_finding_new_growth, "New growth", setOf(ObservationType.PLANT, ObservationType.GENERAL)),
    FLOWERING(R.string.quick_log_finding_flowering, "Flowering", setOf(ObservationType.PLANT, ObservationType.GENERAL)),
    FRUITING(R.string.quick_log_finding_fruiting, "Fruiting", setOf(ObservationType.PLANT, ObservationType.GENERAL)),
    HEALTHY(R.string.quick_log_finding_healthy, "Healthy appearance", setOf(ObservationType.PLANT, ObservationType.GENERAL)),
    WILTING(R.string.quick_log_finding_wilting, "Wilting", setOf(ObservationType.PLANT, ObservationType.WATER)),
    LEAF_DAMAGE(R.string.quick_log_finding_leaf_damage, "Leaf damage", setOf(ObservationType.PLANT, ObservationType.PEST)),
    PESTS_SEEN(R.string.quick_log_finding_pests_seen, "Pests spotted", setOf(ObservationType.PEST, ObservationType.GENERAL)),
    FUNGAL_SPOTS(R.string.quick_log_finding_fungal_spots, "Spots or mildew", setOf(ObservationType.DISEASE, ObservationType.PLANT)),
    FROST_STRESS(
        R.string.quick_log_finding_frost_stress,
        "Frost or cold stress",
        setOf(ObservationType.PLANT, ObservationType.GENERAL, ObservationType.DISEASE),
    ),
    ;

    companion object {
        fun forType(type: ObservationType): List<ObservationQuickFinding> = entries.filter { type in it.types }
    }
}

sealed interface QuickLogMode {
    data object Water : QuickLogMode

    data object Harvest : QuickLogMode

    data object HarvestLoss : QuickLogMode

    data object Observe : QuickLogMode

    data class GeneralActivity(
        val activityType: ActivityType,
    ) : QuickLogMode
}

data class QuickLogSavedResult(
    val mode: QuickLogMode,
    val recordId: String?,
    val spaceId: String? = null,
    val plantInstanceId: String? = null,
    val linkedPlanId: String? = null,
    val areaId: String? = null,
)

data class QuickLogUiState(
    val mode: QuickLogMode = QuickLogMode.Water,
    val currentGarden: Garden? = null,
    val growingSpaces: List<GrowingSpace> = emptyList(),
    val plantInstances: List<PlantInstance> = emptyList(),
    val plantLabels: Map<String, String> = emptyMap(),
    val selectedAreaId: String? = null,
    val selectedSpaceId: String? = null,
    val selectedPlantInstanceId: String? = null,
    val linkedPlanId: String? = null,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val quantity: String = "",
    val selectedUnit: QuantityUnit? = null,
    val selectedDisplayUnit: QuickLogDisplayUnit? = null,
    val recordDate: LocalDate = LocalDate.EPOCH,
    val notes: String = "",
    val observationType: ObservationType = ObservationType.GENERAL,
    val observationFindings: Set<ObservationQuickFinding> = emptySet(),
    val observationConfidence: Confidence = Confidence.NOT_ASSESSED,
    val harvestSizeCategory: HarvestSizeCategory? = null,
    val harvestPreservationMethod: PreservationMethod? = null,
    val plantingMethod: PlantingMethod? = null,
    val wateringMethod: WateringMethod? = null,
    val feedingMethod: FeedingMethod? = null,
    val pruningMethod: PruningMethod? = null,
    val soilWorkMethod: SoilWorkMethod? = null,
    val interventionType: InterventionType? = null,
    val lossCause: HarvestLossCause = HarvestLossCause.PEST,
    val lossSeverity: HarvestLossSeverity = HarvestLossSeverity.MODERATE,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class QuickLogViewModel
    @Inject
    constructor(
        private val observeActiveGarden: ObserveActiveGarden,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantRepository: PlantRepository,
        private val createActivity: CreateActivity,
        private val createHarvest: CreateHarvest,
        private val createHarvestLoss: CreateHarvestLoss,
        private val createObservation: CreateObservation,
        private val archiveActivity: ArchiveActivity,
        private val archiveObservation: ArchiveObservation,
        private val archiveHarvest: ArchiveHarvest,
        private val deleteHarvestLoss: DeleteHarvestLoss,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(QuickLogUiState(recordDate = todayForGarden(null)))
        val uiState: StateFlow<QuickLogUiState> = _uiState.asStateFlow()

        init {
            observeUnitPreferences()
            loadData()
        }

        private fun todayForGarden(garden: Garden?): LocalDate =
            Instant.ofEpochMilli(clock.nowMillis()).atZone(garden.resolvedZoneId()).toLocalDate()

        private fun observeUnitPreferences() {
            viewModelScope.launch {
                displayPreferencesRepository.preferences.collect { prefs ->
                    _uiState.update { state ->
                        val switched = state.unitSystem != prefs.unitSystem
                        if (!switched) {
                            state
                        } else {
                            val refreshedUnit = defaultDisplayUnitForMode(state.mode, prefs.unitSystem)
                            state.copy(
                                unitSystem = prefs.unitSystem,
                                selectedDisplayUnit = refreshedUnit,
                                selectedUnit = refreshedUnit?.canonicalUnit,
                                quantity = defaultWaterQuantity(state.mode, prefs.unitSystem, state.quantity),
                            )
                        }
                    }
                }
            }
        }

        private fun loadData() {
            viewModelScope.launch {
                observeActiveGarden()
                    .flatMapLatest { garden ->
                        if (garden == null) {
                            flowOf(QuickLogLoadedData(null, emptyList(), emptyList(), emptyMap()))
                        } else {
                            combine(
                                growingSpaceRepository.observeGrowingSpacesInGarden(garden.id),
                                plantInstanceRepository.observePlantInstancesInGarden(garden.id),
                                plantRepository.observePlants(),
                            ) { spaces, instances, plants ->
                                val plantsById = plants.associateBy { it.id }
                                val activeInstances = instances.filter { it.status == RecordStatus.ACTIVE }
                                val labels =
                                    activeInstances.associate { instance ->
                                        val canonical = plantsById[instance.plantId]?.canonicalName
                                        instance.id to (instance.name ?: canonical ?: "Crop #${instance.id.takeLast(ID_SUFFIX_CHARS)}")
                                    }
                                QuickLogLoadedData(garden, spaces, activeInstances, labels)
                            }
                        }
                    }.collect { loaded ->
                        _uiState.update { state ->
                            state.copy(
                                currentGarden = loaded.garden,
                                growingSpaces = loaded.spaces,
                                plantInstances = loaded.instances,
                                plantLabels = loaded.labels,
                            )
                        }
                    }
            }
        }

        fun prefill(
            mode: QuickLogMode,
            spaceId: String?,
            plantInstanceId: String?,
            planId: String? = null,
            areaId: String? = null,
        ) {
            setMode(mode)
            _uiState.update {
                it.copy(
                    selectedAreaId = areaId,
                    selectedSpaceId = spaceId,
                    selectedPlantInstanceId = plantInstanceId,
                    linkedPlanId = planId,
                )
            }
        }

        fun setMode(mode: QuickLogMode) {
            val unitSystem = _uiState.value.unitSystem
            val defaultOption = defaultDisplayUnitForMode(mode, unitSystem)
            _uiState.update {
                it.copy(
                    mode = mode,
                    selectedAreaId = null,
                    linkedPlanId = null,
                    selectedDisplayUnit = defaultOption,
                    selectedUnit = defaultOption?.canonicalUnit,
                    quantity =
                        if (mode is QuickLogMode.Water) {
                            if (unitSystem == UnitSystem.IMPERIAL) "1.5" else "5.0"
                        } else {
                            ""
                        },
                    recordDate = todayForGarden(it.currentGarden),
                    harvestSizeCategory = null,
                    harvestPreservationMethod = null,
                    plantingMethod = null,
                    wateringMethod = null,
                    feedingMethod = null,
                    pruningMethod = null,
                    soilWorkMethod = null,
                    interventionType = null,
                    observationFindings = emptySet(),
                    observationConfidence = Confidence.NOT_ASSESSED,
                    errorMessage = null,
                    errorMessageRes = null,
                )
            }
        }

        private fun defaultWaterQuantity(
            mode: QuickLogMode,
            unitSystem: UnitSystem,
            current: String,
        ): String =
            if (mode is QuickLogMode.Water && current in DEFAULT_WATER_STRINGS) {
                if (unitSystem == UnitSystem.IMPERIAL) "1.5" else "5.0"
            } else {
                current
            }

        private fun defaultDisplayUnitForMode(
            mode: QuickLogMode,
            unitSystem: UnitSystem,
        ): QuickLogDisplayUnit? =
            when (mode) {
                QuickLogMode.Water ->
                    if (unitSystem == UnitSystem.IMPERIAL) QuickLogDisplayUnit.US_GALLON else QuickLogDisplayUnit.LITRE
                QuickLogMode.Harvest, QuickLogMode.HarvestLoss ->
                    if (unitSystem == UnitSystem.IMPERIAL) QuickLogDisplayUnit.POUND else QuickLogDisplayUnit.KILOGRAM
                is QuickLogMode.GeneralActivity ->
                    when (mode.activityType) {
                        ActivityType.WATERING ->
                            if (unitSystem == UnitSystem.IMPERIAL) QuickLogDisplayUnit.US_GALLON else QuickLogDisplayUnit.LITRE
                        ActivityType.FEEDING ->
                            if (unitSystem == UnitSystem.IMPERIAL) QuickLogDisplayUnit.OUNCE else QuickLogDisplayUnit.GRAM
                        ActivityType.PRUNING -> QuickLogDisplayUnit.COUNT
                        else -> null
                    }
                QuickLogMode.Observe -> null
            }

        fun selectGrowingSpace(spaceId: String?) {
            _uiState.update { it.copy(selectedSpaceId = spaceId) }
        }

        fun selectPlantInstance(instanceId: String?) {
            _uiState.update { state ->
                val resolvedSpaceId =
                    if (instanceId != null && state.selectedSpaceId == null) {
                        state.plantInstances.firstOrNull { it.id == instanceId }?.growingSpaceId
                    } else {
                        state.selectedSpaceId
                    }
                state.copy(selectedPlantInstanceId = instanceId, selectedSpaceId = resolvedSpaceId)
            }
        }

        fun setQuantity(quantity: String) {
            _uiState.update { it.copy(quantity = quantity, errorMessage = null, errorMessageRes = null) }
        }

        fun setUnit(unit: QuantityUnit?) {
            _uiState.update {
                it.copy(
                    selectedUnit = unit,
                    selectedDisplayUnit = unit?.let(QuickLogDisplayUnit::fromCanonicalUnit),
                )
            }
        }

        fun setDisplayUnit(option: QuickLogDisplayUnit?) {
            _uiState.update {
                it.copy(
                    selectedDisplayUnit = option,
                    selectedUnit = option?.canonicalUnit,
                )
            }
        }

        fun setRecordDate(date: LocalDate) {
            _uiState.update { it.copy(recordDate = date) }
        }

        fun setNotes(notes: String) {
            _uiState.update { it.copy(notes = notes) }
        }

        fun setObservationType(type: ObservationType) {
            _uiState.update { it.copy(observationType = type, observationFindings = emptySet()) }
        }

        fun toggleObservationFinding(finding: ObservationQuickFinding) {
            _uiState.update { state ->
                val updated =
                    if (finding in state.observationFindings) {
                        state.observationFindings - finding
                    } else {
                        state.observationFindings + finding
                    }
                state.copy(observationFindings = updated)
            }
        }

        fun setObservationConfidence(confidence: Confidence) {
            _uiState.update { it.copy(observationConfidence = confidence) }
        }

        fun setHarvestSizeCategory(category: HarvestSizeCategory?) {
            _uiState.update { it.copy(harvestSizeCategory = category) }
        }

        fun setHarvestPreservationMethod(method: PreservationMethod?) {
            _uiState.update { it.copy(harvestPreservationMethod = method) }
        }

        fun setPlantingMethod(method: PlantingMethod?) {
            _uiState.update { it.copy(plantingMethod = method) }
        }

        fun setWateringMethod(method: WateringMethod?) {
            _uiState.update { it.copy(wateringMethod = method) }
        }

        fun setFeedingMethod(method: FeedingMethod?) {
            _uiState.update { it.copy(feedingMethod = method) }
        }

        fun setPruningMethod(method: PruningMethod?) {
            _uiState.update { it.copy(pruningMethod = method) }
        }

        fun setSoilWorkMethod(method: SoilWorkMethod?) {
            _uiState.update { it.copy(soilWorkMethod = method) }
        }

        fun setInterventionType(type: InterventionType?) {
            _uiState.update { it.copy(interventionType = type) }
        }

        fun setLossCause(cause: HarvestLossCause) {
            _uiState.update { it.copy(lossCause = cause) }
        }

        fun setLossSeverity(severity: HarvestLossSeverity) {
            _uiState.update { it.copy(lossSeverity = severity) }
        }

        fun save(onSuccess: () -> Unit) {
            saveWithResult { onSuccess() }
        }

        fun saveWithResult(onSuccess: (QuickLogSavedResult) -> Unit) {
            val state = _uiState.value
            if (state.isSaving) return
            val garden = state.currentGarden ?: return setNoGardenError()
            val validationErrorRes = validateQuantity(state)
            if (validationErrorRes != null) {
                setQuantityValidationError(validationErrorRes)
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    val savedId = persistQuickLog(garden.id, state)
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            notes = "",
                            observationFindings = emptySet(),
                            harvestSizeCategory = null,
                            harvestPreservationMethod = null,
                            plantingMethod = null,
                            wateringMethod = null,
                            feedingMethod = null,
                            pruningMethod = null,
                            soilWorkMethod = null,
                            interventionType = null,
                        )
                    }
                    onSuccess(
                        QuickLogSavedResult(
                            mode = state.mode,
                            recordId = savedId,
                            spaceId = state.selectedSpaceId,
                            plantInstanceId = state.selectedPlantInstanceId,
                            linkedPlanId = state.linkedPlanId,
                            areaId = state.selectedAreaId,
                        ),
                    )
                } catch (e: DomainError) {
                    setSaveFailureError(e.message)
                } catch (e: IllegalArgumentException) {
                    setSaveFailureError(e.message)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to save quick log entry", e)
                    setSaveFailureError(null)
                }
            }
        }

        private fun setNoGardenError() {
            _uiState.update {
                it.copy(
                    errorMessage = "No active garden found.",
                    errorMessageRes = R.string.quick_log_error_no_garden,
                )
            }
        }

        private fun setQuantityValidationError(
            @StringRes validationErrorRes: Int,
        ) {
            _uiState.update {
                it.copy(
                    errorMessageRes = validationErrorRes,
                    errorMessage =
                        if (validationErrorRes == R.string.quick_log_error_quantity_required) {
                            "Enter a quantity greater than zero."
                        } else {
                            "Quantity must be a positive number."
                        },
                )
            }
        }

        private fun setSaveFailureError(message: String?) {
            _uiState.update {
                it.copy(
                    isSaving = false,
                    errorMessage = message ?: "Failed to save record.",
                    errorMessageRes = if (message == null) R.string.quick_log_error_save_failed else null,
                )
            }
        }

        fun undoSavedRecord(result: QuickLogSavedResult) {
            val id = result.recordId ?: return
            viewModelScope.launch {
                try {
                    when (result.mode) {
                        QuickLogMode.Water, is QuickLogMode.GeneralActivity -> archiveActivity(id)
                        QuickLogMode.Observe -> archiveObservation(id)
                        QuickLogMode.Harvest -> archiveHarvest(id)
                        QuickLogMode.HarvestLoss -> deleteHarvestLoss(id)
                    }
                } catch (e: DomainError) {
                    Log.w(TAG, "Failed to undo quick log entry $id", e)
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Failed to undo quick log entry $id", e)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "Failed to undo quick log entry $id", e)
                }
            }
        }

        @StringRes
        private fun validateQuantity(state: QuickLogUiState): Int? {
            if (state.mode == QuickLogMode.Observe) return null
            val trimmed = state.quantity.trim()
            val requiresQuantity = state.mode == QuickLogMode.Harvest || state.mode == QuickLogMode.HarvestLoss
            if (trimmed.isEmpty()) {
                return if (requiresQuantity) R.string.quick_log_error_quantity_required else null
            }
            val parsed = NumberInputParser.parsePositiveDouble(state.quantity)
            return if (parsed == null) {
                R.string.quick_log_error_quantity_positive
            } else {
                null
            }
        }

        private suspend fun persistQuickLog(
            gardenId: String,
            state: QuickLogUiState,
        ): String? {
            val zone = state.currentGarden.resolvedZoneId()
            val nowMillis = clock.nowMillis()
            val zoned = Instant.ofEpochMilli(nowMillis).atZone(zone)
            val today = zoned.toLocalDate()
            val chosenDate = if (state.recordDate == LocalDate.EPOCH) today else state.recordDate
            val effectiveMillis =
                if (chosenDate == today) {
                    nowMillis
                } else {
                    chosenDate
                        .atTime(NOON_HOUR, 0)
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli()
                }
            val knownDate =
                if (chosenDate == today) {
                    KnownDate(date = today, time = zoned.toLocalTime())
                } else {
                    KnownDate(date = chosenDate, time = null)
                }
            return when (val mode = state.mode) {
                QuickLogMode.Water -> saveWatering(gardenId, state, effectiveMillis)
                QuickLogMode.Harvest -> saveHarvest(gardenId, state, knownDate)
                QuickLogMode.HarvestLoss -> saveHarvestLoss(gardenId, state, knownDate)
                QuickLogMode.Observe -> saveObservation(gardenId, state, effectiveMillis)
                is QuickLogMode.GeneralActivity -> saveGeneralActivity(gardenId, mode, state, effectiveMillis)
            }
        }

        private fun convertedQuantity(state: QuickLogUiState): Double? {
            val raw = NumberInputParser.parsePositiveDouble(state.quantity) ?: return null
            return state.selectedDisplayUnit?.toCanonicalValue(raw) ?: raw
        }

        private suspend fun saveWatering(
            gardenId: String,
            state: QuickLogUiState,
            occurredAtMillis: Long,
        ): String =
            createActivity(
                NewActivity(
                    gardenId = gardenId,
                    activityType = ActivityType.WATERING,
                    occurredAt = occurredAtMillis,
                    areaId = state.selectedAreaId,
                    growingSpaceId = state.selectedSpaceId,
                    plantInstanceId = state.selectedPlantInstanceId,
                    planId = state.linkedPlanId,
                    quantity = convertedQuantity(state),
                    unit = state.selectedDisplayUnit?.canonicalUnit ?: state.selectedUnit ?: QuantityUnit.LITRE,
                    detail = ActivityDetail.Watering(method = state.wateringMethod),
                    notes = state.notes.ifBlank { null },
                ),
            )

        private suspend fun saveHarvest(
            gardenId: String,
            state: QuickLogUiState,
            date: KnownDate,
        ): String =
            createHarvest(
                NewHarvest(
                    gardenId = gardenId,
                    date = date,
                    quantity = requireNotNull(convertedQuantity(state)),
                    unit = state.selectedDisplayUnit?.canonicalUnit ?: state.selectedUnit ?: QuantityUnit.COUNT,
                    plantInstanceId = state.selectedPlantInstanceId,
                    growingSpaceId = state.selectedSpaceId,
                    sizeCategory = state.harvestSizeCategory,
                    preservationMethod = state.harvestPreservationMethod,
                    notes = state.notes.ifBlank { null },
                ),
            )

        private suspend fun saveHarvestLoss(
            gardenId: String,
            state: QuickLogUiState,
            date: KnownDate,
        ): String =
            createHarvestLoss(
                NewHarvestLoss(
                    gardenId = gardenId,
                    date = date,
                    quantity = requireNotNull(convertedQuantity(state)),
                    unit = state.selectedDisplayUnit?.canonicalUnit ?: state.selectedUnit ?: QuantityUnit.COUNT,
                    cause = state.lossCause,
                    severity = state.lossSeverity,
                    plantInstanceId = state.selectedPlantInstanceId,
                    growingSpaceId = state.selectedSpaceId,
                    notes = state.notes.ifBlank { null },
                ),
            )

        private suspend fun saveObservation(
            gardenId: String,
            state: QuickLogUiState,
            observedAtMillis: Long,
        ): String {
            val findingsText = state.observationFindings.joinToString(", ") { it.noteTag }
            val userNotes = state.notes.trim()
            val combinedNotes =
                listOf(findingsText, userNotes)
                    .filter { it.isNotEmpty() }
                    .joinToString(" · ")
                    .ifBlank { null }
            val structured = buildObservationStructuredValues(state.observationFindings)
            return createObservation(
                NewObservation(
                    gardenId = gardenId,
                    observedAt = observedAtMillis,
                    observationType = state.observationType,
                    confidence = state.observationConfidence,
                    areaId = state.selectedAreaId,
                    growingSpaceId = state.selectedSpaceId,
                    plantInstanceId = state.selectedPlantInstanceId,
                    structuredValues = structured.toJsonString(),
                    notes = combinedNotes,
                ),
            )
        }

        private fun buildObservationStructuredValues(findings: Set<ObservationQuickFinding>): ObservationStructuredValues =
            ObservationStructuredValues(
                soilDrainage =
                    when {
                        ObservationQuickFinding.POOLING in findings -> SoilDrainage.VERY_SLOW
                        ObservationQuickFinding.DRAINAGE_SLOW in findings -> SoilDrainage.SLOW
                        else -> null
                    },
                soilFertility =
                    if (ObservationQuickFinding.COMPOST_RICH in findings) FertilityRequirement.HIGH else null,
                frostRisk =
                    if (ObservationQuickFinding.FROST_STRESS in findings) true else null,
                findings = findings.map { it.name.lowercase() },
            )

        private suspend fun saveGeneralActivity(
            gardenId: String,
            mode: QuickLogMode.GeneralActivity,
            state: QuickLogUiState,
            occurredAtMillis: Long,
        ): String {
            val detail =
                when (mode.activityType) {
                    ActivityType.PLANTING -> ActivityDetail.Planting(method = state.plantingMethod)
                    ActivityType.WATERING -> ActivityDetail.Watering(method = state.wateringMethod)
                    ActivityType.FEEDING -> ActivityDetail.Feeding(method = state.feedingMethod)
                    ActivityType.PRUNING -> ActivityDetail.Pruning(method = state.pruningMethod)
                    ActivityType.SOIL_WORK -> ActivityDetail.SoilWork(method = state.soilWorkMethod)
                    ActivityType.INTERVENTION -> ActivityDetail.Intervention(method = state.interventionType)
                    else -> ActivityDetail.Plain
                }
            return createActivity(
                NewActivity(
                    gardenId = gardenId,
                    activityType = mode.activityType,
                    occurredAt = occurredAtMillis,
                    areaId = state.selectedAreaId,
                    growingSpaceId = state.selectedSpaceId,
                    plantInstanceId = state.selectedPlantInstanceId,
                    planId = state.linkedPlanId,
                    quantity = convertedQuantity(state),
                    unit = state.selectedDisplayUnit?.canonicalUnit ?: state.selectedUnit,
                    detail = detail,
                    notes = state.notes.ifBlank { null },
                ),
            )
        }

        private data class QuickLogLoadedData(
            val garden: Garden?,
            val spaces: List<GrowingSpace>,
            val instances: List<PlantInstance>,
            val labels: Map<String, String>,
        )

        private companion object {
            const val TAG = "QuickLogViewModel"
            const val ID_SUFFIX_CHARS = 4
            const val NOON_HOUR = 12
            val DEFAULT_WATER_STRINGS = setOf("", "5.0", "1.5")
        }
    }
