package com.mytuin.gardenplanner.ui.activity

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.ActivityType
import com.mytuin.gardenplanner.domain.vocabulary.FeedingMethod
import com.mytuin.gardenplanner.domain.vocabulary.HarvestSizeCategory
import com.mytuin.gardenplanner.domain.vocabulary.InterventionType
import com.mytuin.gardenplanner.domain.vocabulary.PlantingMethod
import com.mytuin.gardenplanner.domain.vocabulary.PreservationMethod
import com.mytuin.gardenplanner.domain.vocabulary.PruningMethod
import com.mytuin.gardenplanner.domain.vocabulary.SoilWorkMethod
import com.mytuin.gardenplanner.domain.vocabulary.VocabularyValue
import com.mytuin.gardenplanner.domain.vocabulary.WateringMethod
import com.mytuin.gardenplanner.ui.components.labels.feedingMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.harvestSizeCategoryLabelRes
import com.mytuin.gardenplanner.ui.components.labels.interventionTypeLabelRes
import com.mytuin.gardenplanner.ui.components.labels.plantingMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.preservationMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.pruningMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.soilWorkMethodLabelRes
import com.mytuin.gardenplanner.ui.components.labels.wateringMethodLabelRes
import com.mytuin.gardenplanner.ui.theme.Spacing

@Suppress("LongParameterList")
@Composable
fun ActivityMethodSelectorSection(
    activityType: ActivityType,
    plantingMethod: PlantingMethod?,
    wateringMethod: WateringMethod?,
    feedingMethod: FeedingMethod?,
    pruningMethod: PruningMethod?,
    soilWorkMethod: SoilWorkMethod?,
    interventionType: InterventionType?,
    onSelectPlantingMethod: (PlantingMethod?) -> Unit,
    onSelectWateringMethod: (WateringMethod?) -> Unit,
    onSelectFeedingMethod: (FeedingMethod?) -> Unit,
    onSelectPruningMethod: (PruningMethod?) -> Unit,
    onSelectSoilWorkMethod: (SoilWorkMethod?) -> Unit,
    onSelectInterventionType: (InterventionType?) -> Unit,
    testTagPrefix: String,
) {
    when (activityType) {
        ActivityType.PLANTING ->
            VocabularyMethodChipGroup(
                titleRes = R.string.quick_log_method_label,
                options = PlantingMethod.entries.filter { it != PlantingMethod.UNKNOWN },
                selected = plantingMethod,
                labelRes = ::plantingMethodLabelRes,
                onSelect = onSelectPlantingMethod,
                testTagPrefix = testTagPrefix,
            )
        ActivityType.WATERING ->
            VocabularyMethodChipGroup(
                titleRes = R.string.quick_log_method_label,
                options = WateringMethod.entries.filter { it != WateringMethod.UNKNOWN },
                selected = wateringMethod,
                labelRes = ::wateringMethodLabelRes,
                onSelect = onSelectWateringMethod,
                testTagPrefix = testTagPrefix,
            )
        ActivityType.FEEDING ->
            VocabularyMethodChipGroup(
                titleRes = R.string.quick_log_method_label,
                options = FeedingMethod.entries.filter { it != FeedingMethod.UNKNOWN },
                selected = feedingMethod,
                labelRes = ::feedingMethodLabelRes,
                onSelect = onSelectFeedingMethod,
                testTagPrefix = testTagPrefix,
            )
        ActivityType.PRUNING ->
            VocabularyMethodChipGroup(
                titleRes = R.string.quick_log_method_label,
                options = PruningMethod.entries.filter { it != PruningMethod.UNKNOWN },
                selected = pruningMethod,
                labelRes = ::pruningMethodLabelRes,
                onSelect = onSelectPruningMethod,
                testTagPrefix = testTagPrefix,
            )
        ActivityType.SOIL_WORK ->
            VocabularyMethodChipGroup(
                titleRes = R.string.quick_log_method_label,
                options = SoilWorkMethod.entries.filter { it != SoilWorkMethod.UNKNOWN },
                selected = soilWorkMethod,
                labelRes = ::soilWorkMethodLabelRes,
                onSelect = onSelectSoilWorkMethod,
                testTagPrefix = testTagPrefix,
            )
        ActivityType.INTERVENTION ->
            VocabularyMethodChipGroup(
                titleRes = R.string.quick_log_method_label,
                options = InterventionType.entries.filter { it != InterventionType.UNKNOWN },
                selected = interventionType,
                labelRes = ::interventionTypeLabelRes,
                onSelect = onSelectInterventionType,
                testTagPrefix = testTagPrefix,
            )
        else -> Unit
    }
}

@Composable
fun HarvestSizeSelectorSection(
    selectedSize: HarvestSizeCategory?,
    onSelectSize: (HarvestSizeCategory?) -> Unit,
    testTagPrefix: String,
) {
    VocabularyMethodChipGroup(
        titleRes = R.string.quick_log_harvest_size_label,
        options = HarvestSizeCategory.entries,
        selected = selectedSize,
        labelRes = ::harvestSizeCategoryLabelRes,
        onSelect = onSelectSize,
        testTagPrefix = testTagPrefix,
    )
}

@Composable
fun HarvestPreservationSelectorSection(
    selectedMethod: PreservationMethod?,
    onSelectMethod: (PreservationMethod?) -> Unit,
    testTagPrefix: String,
) {
    VocabularyMethodChipGroup(
        titleRes = R.string.quick_log_harvest_preservation_label,
        options = PreservationMethod.entries.filter { it != PreservationMethod.UNKNOWN },
        selected = selectedMethod,
        labelRes = ::preservationMethodLabelRes,
        onSelect = onSelectMethod,
        testTagPrefix = testTagPrefix,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T : VocabularyValue> VocabularyMethodChipGroup(
    @StringRes titleRes: Int,
    options: List<T>,
    selected: T?,
    labelRes: (T) -> Int,
    onSelect: (T?) -> Unit,
    testTagPrefix: String,
) {
    Text(text = stringResource(titleRes), style = MaterialTheme.typography.labelMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        options.forEach { option ->
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(if (selected == option) null else option) },
                label = { Text(stringResource(labelRes(option))) },
                modifier = Modifier.testTag("${testTagPrefix}_${option.id}"),
            )
        }
    }
}
