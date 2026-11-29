package com.mytuin.gardenplanner.ui.activity

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.display.UnitConverter
import com.mytuin.gardenplanner.domain.display.UnitSystem
import com.mytuin.gardenplanner.domain.error.DomainError
import com.mytuin.gardenplanner.domain.model.garden.ActivityDetail
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.repository.DisplayPreferencesRepository
import com.mytuin.gardenplanner.domain.repository.GrowingSpaceRepository
import com.mytuin.gardenplanner.domain.repository.PlantInstanceRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import com.mytuin.gardenplanner.domain.usecases.activity.UpdateActivity
import com.mytuin.gardenplanner.domain.usecases.activity.UpdateActivityInput
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvest
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvestInput
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvestLoss
import com.mytuin.gardenplanner.domain.usecases.harvest.UpdateHarvestLossInput
import com.mytuin.gardenplanner.domain.usecases.measurement.UpdateMeasurement
import com.mytuin.gardenplanner.domain.usecases.measurement.UpdateMeasurementInput
import com.mytuin.gardenplanner.domain.usecases.observation.UpdateObservation
import com.mytuin.gardenplanner.domain.usecases.observation.UpdateObservationInput
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.Confidence
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossCause
import com.mytuin.gardenplanner.domain.vocabulary.HarvestLossSeverity
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.MeasurementProperty
import com.mytuin.gardenplanner.domain.vocabulary.ObservationType
import com.mytuin.gardenplanner.domain.vocabulary.QuantityUnit
import com.mytuin.gardenplanner.domain.vocabulary.RecordStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class EditLogViewModel
    @Inject
    constructor(
        private val updateActivity: UpdateActivity,
        private val updateObservation: UpdateObservation,
        private val updateHarvest: UpdateHarvest,
        private val updateHarvestLoss: UpdateHarvestLoss,
        private val updateMeasurement: UpdateMeasurement,
        private val growingSpaceRepository: GrowingSpaceRepository,
        private val plantInstanceRepository: PlantInstanceRepository,
        private val plantRepository: PlantRepository,
        private val displayPreferencesRepository: DisplayPreferencesRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(EditLogUiState())
        val uiState: StateFlow<EditLogUiState> = _uiState.asStateFlow()

        fun initialize(record: EditableLogRecord) {
            viewModelScope.launch {
                val unitSystem = displayPreferencesRepository.preferences.firstOrNull()?.unitSystem ?: UnitSystem.DEFAULT
                val gardenId = gardenIdFor(record)
                val spaces = growingSpaceRepository.observeGrowingSpacesInGarden(gardenId).firstOrNull().orEmpty()
                val instances =
                    plantInstanceRepository
                        .observePlantInstancesInGarden(gardenId)
                        .firstOrNull()
                        .orEmpty()
                        .filter { it.status == RecordStatus.ACTIVE }
                val plants =
                    plantRepository
                        .observePlants()
                        .firstOrNull()
                        .orEmpty()
                        .associateBy { it.id }
                val labels =
                    instances.associate { inst ->
                        val plantName = plants[inst.plantId]?.canonicalName
                        inst.id to (inst.name ?: plantName ?: inst.id)
                    }
                _uiState.value =
                    initialStateFor(record, unitSystem, spaces, instances, labels)
            }
        }

        fun setRecordDate(date: LocalDate) = updateWithMaterialCheck { it.copy(recordDate = date) }

        fun selectSpace(spaceId: String?) = updateWithMaterialCheck { it.copy(selectedSpaceId = spaceId) }

        fun selectPlantInstance(plantId: String?) = updateWithMaterialCheck { it.copy(selectedPlantInstanceId = plantId) }

        fun setActivityType(type: ActivityType) = updateWithMaterialCheck { it.copy(activityType = type) }

        fun setObservationType(type: ObservationType) = updateWithMaterialCheck { it.copy(observationType = type) }

        fun setMeasurementProperty(property: MeasurementProperty) {
            val defaultUnit = defaultUnitForProperty(property)
            updateWithMaterialCheck {
                it.copy(
                    measurementProperty = property,
                    selectedUnit = defaultUnit,
                    selectedDisplayUnit = null,
                )
            }
        }

        fun setConfidence(confidence: Confidence) = updateWithMaterialCheck { it.copy(confidence = confidence) }

        fun setQuantityText(text: String) =
            updateWithMaterialCheck { it.copy(quantityText = text, errorMessage = null, errorMessageRes = null) }

        fun setDisplayUnit(option: QuickLogDisplayUnit?) =
            updateWithMaterialCheck {
                it.copy(selectedDisplayUnit = option, selectedUnit = option?.canonicalUnit)
            }

        fun setHarvestSize(size: HarvestSizeCategory?) = updateWithMaterialCheck { it.copy(harvestSizeCategory = size) }

        fun setLossCause(cause: HarvestLossCause) = updateWithMaterialCheck { it.copy(lossCause = cause) }

        fun setLossSeverity(severity: HarvestLossSeverity) = updateWithMaterialCheck { it.copy(lossSeverity = severity) }

        fun setNotes(notes: String) {
            _uiState.update { it.copy(notes = notes) }
        }

        fun setCorrectionReason(reason: String) {
            _uiState.update { it.copy(correctionReason = reason) }
        }

        fun save(onSaved: () -> Unit) {
            val state = _uiState.value
            val source = state.source ?: return
            val errorRes = validateState(source, state)
            if (errorRes != null) {
                _uiState.update { it.copy(errorMessageRes = errorRes, errorMessage = null) }
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(isSaving = true, errorMessage = null, errorMessageRes = null) }
                try {
                    persistEdit(source, state)
                    _uiState.update { it.copy(isSaving = false) }
                    onSaved()
                } catch (e: DomainError) {
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message) }
                } catch (e: IllegalArgumentException) {
                    _uiState.update { it.copy(isSaving = false, errorMessage = e.message) }
                }
            }
        }

        @StringRes
        private fun validateState(
            source: EditableLogRecord,
            state: EditLogUiState,
        ): Int? {
            val trimmed = state.quantityText.trim()
            val requiresValue =
                source !is EditableLogRecord.ObservationRecord &&
                    (source !is EditableLogRecord.ActivityRecord || trimmed.isNotEmpty())
            if (!requiresValue) return null
            val parsed = trimmed.toDoubleOrNull()
            return when {
                parsed == null || !parsed.isFinite() -> R.string.soil_error_invalid_number
                source !is EditableLogRecord.MeasurementRecord && parsed <= 0.0 -> R.string.quick_log_error_quantity_positive
                source is EditableLogRecord.MeasurementRecord &&
                    state.measurementProperty == MeasurementProperty.PH &&
                    (parsed < MIN_PH || parsed > MAX_PH) -> R.string.soil_error_invalid_ph
                else -> null
            }
        }

        private suspend fun persistEdit(
            source: EditableLogRecord,
            state: EditLogUiState,
        ) {
            val reason = state.correctionReason.trim().ifBlank { null }
            val notes = state.notes.trim().ifBlank { null }
            when (source) {
                is EditableLogRecord.ActivityRecord -> persistActivity(source, state, notes, reason)
                is EditableLogRecord.ObservationRecord -> persistObservation(source, state, notes, reason)
                is EditableLogRecord.MeasurementRecord -> persistMeasurement(source, state, notes, reason)
                is EditableLogRecord.HarvestRecord -> persistHarvest(source, state, notes, reason)
                is EditableLogRecord.HarvestLossRecord -> persistLoss(source, state, notes, reason)
            }
        }

        private suspend fun persistActivity(
            source: EditableLogRecord.ActivityRecord,
            state: EditLogUiState,
            notes: String?,
            reason: String?,
        ) {
            val qty = convertedQuantity(state)
            val unit = if (qty != null) state.selectedDisplayUnit?.canonicalUnit ?: state.selectedUnit ?: QuantityUnit.COUNT else null
            val detail =
                if (source.activity.activityType == state.activityType) {
                    source.activity.detail
                } else {
                    defaultDetailForType(state.activityType)
                }
            val occurredMillis =
                if (state.recordDate == epochToLocalDate(source.activity.occurredAt)) {
                    source.activity.occurredAt
                } else {
                    state.recordDate
                        .atTime(NOON_HOUR, 0)
                        .atZone(ZoneOffset.UTC)
                        .toInstant()
                        .toEpochMilli()
                }
            updateActivity(
                UpdateActivityInput(
                    id = source.activity.id,
                    activityType = state.activityType,
                    occurredAt = occurredMillis,
                    detail = detail,
                    quantity = qty,
                    unit = unit,
                    areaId = source.activity.areaId,
                    growingSpaceId = state.selectedSpaceId,
                    spatialObjectId = source.activity.spatialObjectId,
                    plantInstanceId = state.selectedPlantInstanceId,
                    planId = source.activity.planId,
                    notes = notes,
                    correctionReason = reason,
                ),
            )
        }

        private suspend fun persistObservation(
            source: EditableLogRecord.ObservationRecord,
            state: EditLogUiState,
            notes: String?,
            reason: String?,
        ) {
            val observedMillis =
                if (state.recordDate == epochToLocalDate(source.observation.observedAt)) {
                    source.observation.observedAt
                } else {
                    state.recordDate
                        .atTime(NOON_HOUR, 0)
                        .atZone(ZoneOffset.UTC)
                        .toInstant()
                        .toEpochMilli()
                }
            updateObservation(
                UpdateObservationInput(
                    id = source.observation.id,
                    observedAt = observedMillis,
                    observationType = state.observationType,
                    confidence = state.confidence,
                    areaId = source.observation.areaId,
                    growingSpaceId = state.selectedSpaceId,
                    spatialObjectId = source.observation.spatialObjectId,
                    plantInstanceId = state.selectedPlantInstanceId,
                    structuredValues = source.observation.structuredValues,
                    notes = notes,
                    correctionReason = reason,
                ),
            )
        }

        private suspend fun persistMeasurement(
            source: EditableLogRecord.MeasurementRecord,
            state: EditLogUiState,
            notes: String?,
            reason: String?,
        ) {
            val raw = state.quantityText.trim().toDouble()
            val canonicalUnit = state.selectedUnit ?: source.measurement.unit
            val canonicalVal =
                if (state.unitSystem == UnitSystem.IMPERIAL && canonicalUnit == QuantityUnit.CELSIUS) {
                    UnitConverter.fahrenheitToCelsius(raw)
                } else {
                    raw
                }
            val knownDate = KnownDate(state.recordDate, source.measurement.measuredAt.time)
            updateMeasurement(
                UpdateMeasurementInput(
                    id = source.measurement.id,
                    property = state.measurementProperty,
                    value = canonicalVal,
                    unit = canonicalUnit,
                    measuredAt = knownDate,
                    confidence = state.confidence,
                    areaId = source.measurement.areaId,
                    growingSpaceId = state.selectedSpaceId,
                    spatialObjectId = source.measurement.spatialObjectId,
                    plantInstanceId = state.selectedPlantInstanceId,
                    notes = notes,
                    correctionReason = reason,
                ),
            )
        }

        private suspend fun persistHarvest(
            source: EditableLogRecord.HarvestRecord,
            state: EditLogUiState,
            notes: String?,
            reason: String?,
        ) {
            val qty = requireNotNull(convertedQuantity(state))
            val unit = state.selectedDisplayUnit?.canonicalUnit ?: state.selectedUnit ?: source.harvest.unit
            updateHarvest(
                UpdateHarvestInput(
                    id = source.harvest.id,
                    date = KnownDate(state.recordDate, source.harvest.date.time),
                    quantity = qty,
                    unit = unit,
                    sizeCategory = state.harvestSizeCategory,
                    plantInstanceId = state.selectedPlantInstanceId,
                    growingSpaceId = state.selectedSpaceId,
                    notes = notes,
                    correctionReason = reason,
                ),
            )
        }

        private suspend fun persistLoss(
            source: EditableLogRecord.HarvestLossRecord,
            state: EditLogUiState,
            notes: String?,
            reason: String?,
        ) {
            val qty = requireNotNull(convertedQuantity(state))
            val unit = state.selectedDisplayUnit?.canonicalUnit ?: state.selectedUnit ?: source.loss.unit
            updateHarvestLoss(
                UpdateHarvestLossInput(
                    id = source.loss.id,
                    date = KnownDate(state.recordDate, source.loss.date.time),
                    quantity = qty,
                    unit = unit,
                    cause = state.lossCause,
                    severity = state.lossSeverity,
                    plantInstanceId = state.selectedPlantInstanceId,
                    growingSpaceId = state.selectedSpaceId,
                    notes = notes,
                    correctionReason = reason,
                ),
            )
        }

        private fun updateWithMaterialCheck(transform: (EditLogUiState) -> EditLogUiState) {
            _uiState.update { state ->
                val next = transform(state)
                next.copy(hasMaterialChange = computeMaterialChange(next))
            }
        }

        private fun computeMaterialChange(state: EditLogUiState): Boolean =
            when (val source = state.source) {
                is EditableLogRecord.ActivityRecord -> isActivityChanged(state, source.activity)
                is EditableLogRecord.ObservationRecord -> isObservationChanged(state, source.observation)
                is EditableLogRecord.MeasurementRecord -> isMeasurementChanged(state, source.measurement)
                is EditableLogRecord.HarvestRecord -> isHarvestChanged(state, source.harvest)
                is EditableLogRecord.HarvestLossRecord -> isHarvestLossChanged(state, source.loss)
                null -> false
            }

        private fun isActivityChanged(
            state: EditLogUiState,
            act: com.mytuin.gardenplanner.domain.model.garden.Activity,
        ): Boolean =
            state.recordDate != epochToLocalDate(act.occurredAt) ||
                state.activityType != act.activityType ||
                state.selectedSpaceId != act.growingSpaceId ||
                state.selectedPlantInstanceId != act.plantInstanceId ||
                convertedQuantity(state) != act.quantity

        private fun isObservationChanged(
            state: EditLogUiState,
            obs: com.mytuin.gardenplanner.domain.model.garden.Observation,
        ): Boolean =
            state.recordDate != epochToLocalDate(obs.observedAt) ||
                state.observationType != obs.observationType ||
                state.confidence != obs.confidence ||
                state.selectedSpaceId != obs.growingSpaceId ||
                state.selectedPlantInstanceId != obs.plantInstanceId

        private fun isMeasurementChanged(
            state: EditLogUiState,
            meas: com.mytuin.gardenplanner.domain.model.garden.Measurement,
        ): Boolean =
            state.recordDate != meas.measuredAt.date ||
                state.measurementProperty != meas.property ||
                state.confidence != meas.confidence ||
                state.selectedSpaceId != meas.growingSpaceId ||
                state.selectedPlantInstanceId != meas.plantInstanceId ||
                state.quantityText.trim().toDoubleOrNull() != displayNumericValue(meas.value, meas.unit, state.unitSystem)

        private fun isHarvestChanged(
            state: EditLogUiState,
            har: com.mytuin.gardenplanner.domain.model.garden.Harvest,
        ): Boolean =
            state.recordDate != har.date.date ||
                state.harvestSizeCategory != har.sizeCategory ||
                state.selectedSpaceId != har.growingSpaceId ||
                state.selectedPlantInstanceId != har.plantInstanceId ||
                convertedQuantity(state) != har.quantity

        private fun isHarvestLossChanged(
            state: EditLogUiState,
            loss: com.mytuin.gardenplanner.domain.model.garden.HarvestLoss,
        ): Boolean =
            state.recordDate != loss.date.date ||
                state.lossCause != (loss.cause ?: HarvestLossCause.PEST) ||
                state.lossSeverity != (loss.severity ?: HarvestLossSeverity.MODERATE) ||
                state.selectedSpaceId != loss.growingSpaceId ||
                state.selectedPlantInstanceId != loss.plantInstanceId ||
                convertedQuantity(state) != loss.quantity

        private fun initialStateFor(
            record: EditableLogRecord,
            unitSystem: UnitSystem,
            spaces: List<com.mytuin.gardenplanner.domain.model.garden.GrowingSpace>,
            instances: List<com.mytuin.gardenplanner.domain.model.garden.PlantInstance>,
            labels: Map<String, String>,
        ): EditLogUiState {
            val base =
                EditLogUiState(
                    source = record,
                    growingSpaces = spaces,
                    plantInstances = instances,
                    plantLabels = labels,
                    unitSystem = unitSystem,
                )
            return when (record) {
                is EditableLogRecord.ActivityRecord -> initialActivityState(base, record.activity, unitSystem)
                is EditableLogRecord.ObservationRecord -> initialObservationState(base, record.observation)
                is EditableLogRecord.MeasurementRecord -> initialMeasurementState(base, record.measurement, unitSystem)
                is EditableLogRecord.HarvestRecord -> initialHarvestState(base, record.harvest, unitSystem)
                is EditableLogRecord.HarvestLossRecord -> initialLossState(base, record.loss, unitSystem)
            }
        }

        private fun initialActivityState(
            base: EditLogUiState,
            act: com.mytuin.gardenplanner.domain.model.garden.Activity,
            unitSystem: UnitSystem,
        ): EditLogUiState {
            val (displayQty, displayOpt) = displayQuantityAndUnit(act.quantity, act.unit, unitSystem)
            return base.copy(
                recordDate = epochToLocalDate(act.occurredAt),
                selectedSpaceId = act.growingSpaceId,
                selectedPlantInstanceId = act.plantInstanceId,
                activityType = act.activityType,
                quantityText = displayQty,
                selectedDisplayUnit = displayOpt,
                selectedUnit = displayOpt?.canonicalUnit ?: act.unit,
                notes = act.notes.orEmpty(),
            )
        }

        private fun initialObservationState(
            base: EditLogUiState,
            obs: com.mytuin.gardenplanner.domain.model.garden.Observation,
        ): EditLogUiState =
            base.copy(
                recordDate = epochToLocalDate(obs.observedAt),
                selectedSpaceId = obs.growingSpaceId,
                selectedPlantInstanceId = obs.plantInstanceId,
                observationType = obs.observationType,
                confidence = obs.confidence,
                notes = obs.notes.orEmpty(),
            )

        private fun initialMeasurementState(
            base: EditLogUiState,
            meas: com.mytuin.gardenplanner.domain.model.garden.Measurement,
            unitSystem: UnitSystem,
        ): EditLogUiState {
            val shown = displayNumericValue(meas.value, meas.unit, unitSystem)
            return base.copy(
                recordDate = meas.measuredAt.date,
                selectedSpaceId = meas.growingSpaceId,
                selectedPlantInstanceId = meas.plantInstanceId,
                measurementProperty = meas.property,
                confidence = meas.confidence,
                quantityText = formatNumeric(shown),
                selectedUnit = meas.unit,
                notes = meas.notes.orEmpty(),
            )
        }

        private fun initialHarvestState(
            base: EditLogUiState,
            har: com.mytuin.gardenplanner.domain.model.garden.Harvest,
            unitSystem: UnitSystem,
        ): EditLogUiState {
            val (displayQty, displayOpt) = displayQuantityAndUnit(har.quantity, har.unit, unitSystem)
            return base.copy(
                recordDate = har.date.date,
                selectedSpaceId = har.growingSpaceId,
                selectedPlantInstanceId = har.plantInstanceId,
                quantityText = displayQty,
                selectedDisplayUnit = displayOpt,
                selectedUnit = displayOpt?.canonicalUnit ?: har.unit,
                harvestSizeCategory = har.sizeCategory,
                notes = har.notes.orEmpty(),
            )
        }

        private fun initialLossState(
            base: EditLogUiState,
            loss: com.mytuin.gardenplanner.domain.model.garden.HarvestLoss,
            unitSystem: UnitSystem,
        ): EditLogUiState {
            val (displayQty, displayOpt) = displayQuantityAndUnit(loss.quantity, loss.unit, unitSystem)
            return base.copy(
                recordDate = loss.date.date,
                selectedSpaceId = loss.growingSpaceId,
                selectedPlantInstanceId = loss.plantInstanceId,
                quantityText = displayQty,
                selectedDisplayUnit = displayOpt,
                selectedUnit = displayOpt?.canonicalUnit ?: loss.unit,
                lossCause = loss.cause ?: HarvestLossCause.PEST,
                lossSeverity = loss.severity ?: HarvestLossSeverity.MODERATE,
                notes = loss.notes.orEmpty(),
            )
        }

        private fun displayQuantityAndUnit(
            canonicalQty: Double?,
            canonicalUnit: QuantityUnit?,
            unitSystem: UnitSystem,
        ): Pair<String, QuickLogDisplayUnit?> {
            if (canonicalQty == null || canonicalUnit == null) return "" to null
            return if (unitSystem == UnitSystem.IMPERIAL) {
                when (canonicalUnit) {
                    QuantityUnit.LITRE -> formatNumeric(UnitConverter.litresToGallons(canonicalQty)) to QuickLogDisplayUnit.US_GALLON
                    QuantityUnit.KILOGRAM -> formatNumeric(UnitConverter.kgToPounds(canonicalQty)) to QuickLogDisplayUnit.POUND
                    QuantityUnit.GRAM -> formatNumeric(UnitConverter.gramsToOunces(canonicalQty)) to QuickLogDisplayUnit.OUNCE
                    else -> formatNumeric(canonicalQty) to QuickLogDisplayUnit.fromCanonicalUnit(canonicalUnit)
                }
            } else {
                formatNumeric(canonicalQty) to QuickLogDisplayUnit.fromCanonicalUnit(canonicalUnit)
            }
        }

        private fun displayNumericValue(
            canonicalValue: Double,
            canonicalUnit: QuantityUnit,
            unitSystem: UnitSystem,
        ): Double =
            if (unitSystem == UnitSystem.IMPERIAL && canonicalUnit == QuantityUnit.CELSIUS) {
                UnitConverter.celsiusToFahrenheit(canonicalValue)
            } else {
                canonicalValue
            }

        private fun convertedQuantity(state: EditLogUiState): Double? {
            val raw =
                state.quantityText
                    .trim()
                    .toDoubleOrNull()
                    ?.takeIf { it.isFinite() && it > 0.0 } ?: return null
            return state.selectedDisplayUnit?.toCanonicalValue(raw) ?: raw
        }

        private fun defaultDetailForType(type: ActivityType): ActivityDetail =
            when (type) {
                ActivityType.PLANTING -> ActivityDetail.Planting(null)
                ActivityType.WATERING -> ActivityDetail.Watering(null)
                ActivityType.FEEDING -> ActivityDetail.Feeding(null)
                ActivityType.PRUNING -> ActivityDetail.Pruning(null)
                ActivityType.SOIL_WORK -> ActivityDetail.SoilWork(null)
                else -> ActivityDetail.Plain
            }

        private fun defaultUnitForProperty(property: MeasurementProperty): QuantityUnit =
            when (property) {
                MeasurementProperty.PH -> QuantityUnit.PH
                MeasurementProperty.TEMPERATURE -> QuantityUnit.CELSIUS
                MeasurementProperty.MOISTURE, MeasurementProperty.HUMIDITY, MeasurementProperty.ORGANIC_MATTER -> QuantityUnit.PERCENT
                MeasurementProperty.SUNLIGHT_HOURS -> QuantityUnit.HOUR
                MeasurementProperty.DRAINAGE_TIME -> QuantityUnit.MINUTE
                MeasurementProperty.RAINFALL -> QuantityUnit.MILLIMETRES
                else -> QuantityUnit.COUNT
            }

        private fun gardenIdFor(record: EditableLogRecord): String =
            when (record) {
                is EditableLogRecord.ActivityRecord -> record.activity.gardenId
                is EditableLogRecord.ObservationRecord -> record.observation.gardenId
                is EditableLogRecord.MeasurementRecord -> record.measurement.gardenId
                is EditableLogRecord.HarvestRecord -> record.harvest.gardenId
                is EditableLogRecord.HarvestLossRecord -> record.loss.gardenId
            }

        private fun epochToLocalDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

        private fun formatNumeric(value: Double): String = "%.2f".format(Locale.US, value).trimEnd('0').trimEnd('.')

        private companion object {
            const val NOON_HOUR = 12
            const val MIN_PH = 0.0
            const val MAX_PH = 14.0
        }
    }
