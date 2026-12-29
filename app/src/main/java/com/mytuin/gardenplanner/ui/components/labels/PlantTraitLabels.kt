package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.DroughtTolerance
import com.mytuin.gardenplanner.domain.vocabulary.FertilityRequirement
import com.mytuin.gardenplanner.domain.vocabulary.GrowthHabit
import com.mytuin.gardenplanner.domain.vocabulary.GrowthRate
import com.mytuin.gardenplanner.domain.vocabulary.HeatTolerance
import com.mytuin.gardenplanner.domain.vocabulary.MaintenanceDemand
import com.mytuin.gardenplanner.domain.vocabulary.MaturityClassification
import com.mytuin.gardenplanner.domain.vocabulary.PlantNoteKind
import com.mytuin.gardenplanner.domain.vocabulary.PollinationRequirement
import com.mytuin.gardenplanner.domain.vocabulary.SalinityTolerance
import com.mytuin.gardenplanner.domain.vocabulary.ShadeTolerance
import com.mytuin.gardenplanner.domain.vocabulary.SupportRequirement
import com.mytuin.gardenplanner.domain.vocabulary.ToxicPart
import com.mytuin.gardenplanner.domain.vocabulary.Toxicity
import com.mytuin.gardenplanner.domain.vocabulary.WaterloggingTolerance

private val TOXICITY_LABELS: Map<Toxicity, Int> =
    mapOf(
        Toxicity.NON_TOXIC to R.string.toxicity_non_toxic,
        Toxicity.MILDLY_TOXIC to R.string.toxicity_mildly_toxic,
        Toxicity.TOXIC to R.string.toxicity_toxic,
        Toxicity.HIGHLY_TOXIC to R.string.toxicity_highly_toxic,
        Toxicity.UNKNOWN to R.string.vocab_common_unknown,
    )

private val TOXIC_PART_LABELS: Map<ToxicPart, Int> =
    mapOf(
        ToxicPart.LEAVES to R.string.toxic_part_leaves,
        ToxicPart.STEMS to R.string.toxic_part_stems,
        ToxicPart.ROOTS to R.string.toxic_part_roots,
        ToxicPart.FRUIT to R.string.toxic_part_fruit,
        ToxicPart.SEEDS to R.string.toxic_part_seeds,
        ToxicPart.FLOWERS to R.string.toxic_part_flowers,
        ToxicPart.SAP to R.string.toxic_part_sap,
        ToxicPart.BARK to R.string.toxic_part_bark,
        ToxicPart.WHOLE_PLANT to R.string.toxic_part_whole_plant,
        ToxicPart.UNKNOWN to R.string.vocab_common_unknown,
    )

private val PLANT_NOTE_KIND_LABELS: Map<PlantNoteKind, Int> =
    mapOf(
        PlantNoteKind.TRANSPLANTING_NOTES to R.string.plant_note_transplanting,
        PlantNoteKind.FEEDING to R.string.plant_note_feeding,
        PlantNoteKind.WATERING to R.string.plant_note_watering,
        PlantNoteKind.PRUNING to R.string.plant_note_pruning,
        PlantNoteKind.OTHER_MAINTENANCE to R.string.plant_note_other_maintenance,
        PlantNoteKind.HARVEST_INDICATORS to R.string.plant_note_harvest_indicators,
        PlantNoteKind.HARVEST_METHOD to R.string.plant_note_harvest_method,
        PlantNoteKind.STORAGE to R.string.plant_note_storage,
        PlantNoteKind.CULINARY_USES to R.string.plant_note_culinary_uses,
        PlantNoteKind.POLLINATION_NOTES to R.string.plant_note_pollination,
        PlantNoteKind.REGIONAL_NOTES to R.string.plant_note_regional,
        PlantNoteKind.CLIMATE_NOTES to R.string.plant_note_climate,
        PlantNoteKind.SAFETY_NOTES to R.string.plant_note_safety,
        PlantNoteKind.ROTATION_NOTES to R.string.plant_note_rotation,
    )

private val GROWTH_HABIT_LABELS: Map<GrowthHabit, Int> =
    mapOf(
        GrowthHabit.UPRIGHT to R.string.habit_upright,
        GrowthHabit.SPREADING to R.string.habit_spreading,
        GrowthHabit.BUSHY to R.string.habit_bushy,
        GrowthHabit.CLUMPING to R.string.habit_clumping,
        GrowthHabit.ROSETTE to R.string.habit_rosette,
        GrowthHabit.TRAILING to R.string.habit_trailing,
        GrowthHabit.CLIMBING to R.string.habit_climbing,
        GrowthHabit.VINING to R.string.habit_vining,
        GrowthHabit.TWINING to R.string.habit_twining,
        GrowthHabit.CREEPING to R.string.habit_creeping,
        GrowthHabit.PROSTRATE to R.string.habit_prostrate,
        GrowthHabit.MOUNDING to R.string.habit_mounding,
        GrowthHabit.TUFTED to R.string.habit_tufted,
        GrowthHabit.TREE to R.string.habit_tree,
        GrowthHabit.SHRUB to R.string.habit_shrub,
        GrowthHabit.SUBSHRUB to R.string.habit_subshrub,
        GrowthHabit.UNKNOWN to R.string.vocab_common_unknown,
    )

@StringRes
fun toxicityLabelRes(toxicity: Toxicity): Int = TOXICITY_LABELS[toxicity] ?: R.string.vocab_common_unknown

@StringRes
fun toxicPartLabelRes(part: ToxicPart): Int = TOXIC_PART_LABELS[part] ?: R.string.vocab_common_unknown

@StringRes
fun plantNoteKindLabelRes(kind: PlantNoteKind): Int = PLANT_NOTE_KIND_LABELS[kind] ?: R.string.vocab_common_other

@StringRes
fun growthHabitLabelRes(habit: GrowthHabit): Int = GROWTH_HABIT_LABELS[habit] ?: R.string.vocab_common_unknown

@StringRes
fun growthRateLabelRes(rate: GrowthRate): Int =
    when (rate) {
        GrowthRate.SLOW -> R.string.growth_rate_slow
        GrowthRate.MODERATE -> R.string.trait_level_moderate
        GrowthRate.FAST -> R.string.growth_rate_fast
        GrowthRate.VARIABLE -> R.string.growth_rate_variable
        GrowthRate.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun supportRequirementLabelRes(req: SupportRequirement): Int =
    when (req) {
        SupportRequirement.NONE -> R.string.support_none
        SupportRequirement.OPTIONAL -> R.string.support_optional
        SupportRequirement.RECOMMENDED -> R.string.support_recommended
        SupportRequirement.REQUIRED -> R.string.support_required
        SupportRequirement.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun shadeToleranceLabelRes(value: ShadeTolerance): Int =
    when (value) {
        ShadeTolerance.VERY_LOW -> R.string.trait_level_very_low
        ShadeTolerance.LOW -> R.string.trait_level_low
        ShadeTolerance.MODERATE -> R.string.trait_level_moderate
        ShadeTolerance.HIGH -> R.string.trait_level_high
        ShadeTolerance.VERY_HIGH -> R.string.trait_level_very_high
        ShadeTolerance.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun heatToleranceLabelRes(value: HeatTolerance): Int =
    when (value) {
        HeatTolerance.VERY_SENSITIVE -> R.string.trait_sens_very_sensitive
        HeatTolerance.SENSITIVE -> R.string.trait_sens_sensitive
        HeatTolerance.MODERATE -> R.string.trait_level_moderate
        HeatTolerance.TOLERANT -> R.string.trait_sens_tolerant
        HeatTolerance.VERY_TOLERANT -> R.string.trait_sens_very_tolerant
        HeatTolerance.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun droughtToleranceLabelRes(value: DroughtTolerance): Int =
    when (value) {
        DroughtTolerance.VERY_LOW -> R.string.trait_level_very_low
        DroughtTolerance.LOW -> R.string.trait_level_low
        DroughtTolerance.MODERATE -> R.string.trait_level_moderate
        DroughtTolerance.HIGH -> R.string.trait_level_high
        DroughtTolerance.VERY_HIGH -> R.string.trait_level_very_high
        DroughtTolerance.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun salinityToleranceLabelRes(value: SalinityTolerance): Int =
    when (value) {
        SalinityTolerance.VERY_SENSITIVE -> R.string.trait_sens_very_sensitive
        SalinityTolerance.SENSITIVE -> R.string.trait_sens_sensitive
        SalinityTolerance.MODERATE -> R.string.trait_level_moderate
        SalinityTolerance.TOLERANT -> R.string.trait_sens_tolerant
        SalinityTolerance.VERY_TOLERANT -> R.string.trait_sens_very_tolerant
        SalinityTolerance.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun waterloggingToleranceLabelRes(value: WaterloggingTolerance): Int =
    when (value) {
        WaterloggingTolerance.VERY_LOW -> R.string.trait_level_very_low
        WaterloggingTolerance.LOW -> R.string.trait_level_low
        WaterloggingTolerance.MODERATE -> R.string.trait_level_moderate
        WaterloggingTolerance.HIGH -> R.string.trait_level_high
        WaterloggingTolerance.VERY_HIGH -> R.string.trait_level_very_high
        WaterloggingTolerance.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun maturityLabelRes(value: MaturityClassification): Int =
    when (value) {
        MaturityClassification.EARLY -> R.string.maturity_early
        MaturityClassification.MID_SEASON -> R.string.maturity_mid_season
        MaturityClassification.LATE -> R.string.maturity_late
        MaturityClassification.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun maintenanceDemandLabelRes(value: MaintenanceDemand): Int =
    when (value) {
        MaintenanceDemand.LOW -> R.string.trait_level_low
        MaintenanceDemand.MODERATE -> R.string.trait_level_moderate
        MaintenanceDemand.HIGH -> R.string.trait_level_high
        MaintenanceDemand.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun pollinationRequirementLabelRes(value: PollinationRequirement): Int =
    when (value) {
        PollinationRequirement.SELF_FERTILE -> R.string.pollination_self_fertile
        PollinationRequirement.PARTIALLY_SELF_FERTILE -> R.string.pollination_partially_self
        PollinationRequirement.CROSS_POLLINATION_REQUIRED -> R.string.pollination_cross_required
        PollinationRequirement.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun fertilityRequirementLabelRes(value: FertilityRequirement): Int =
    when (value) {
        FertilityRequirement.VERY_LOW -> R.string.trait_level_very_low
        FertilityRequirement.LOW -> R.string.trait_level_low
        FertilityRequirement.MODERATE -> R.string.trait_level_moderate
        FertilityRequirement.HIGH -> R.string.trait_level_high
        FertilityRequirement.VERY_HIGH -> R.string.trait_level_very_high
        FertilityRequirement.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun plantRoleLabelRes(role: com.mytuin.gardenplanner.domain.vocabulary.PlantRole): Int =
    when (role) {
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.FOOD_CROP -> R.string.plant_role_food_crop
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.FRUIT_CROP -> R.string.plant_role_fruit_crop
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.HERB -> R.string.plant_role_herb
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.LEAFY_GREEN -> R.string.plant_role_leafy_green
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.ROOT_CROP -> R.string.plant_role_root_crop
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.BULB_CROP -> R.string.plant_role_bulb_crop
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.TUBER_CROP -> R.string.plant_role_tuber_crop
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.LEGUME -> R.string.plant_role_legume
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.GRAIN_CROP -> R.string.plant_role_grain_crop
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.COVER_CROP -> R.string.plant_role_cover_crop
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.GREEN_MANURE -> R.string.plant_role_green_manure
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.ORNAMENTAL -> R.string.plant_role_ornamental
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.POLLINATOR_SUPPORT -> R.string.plant_role_pollinator_support
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.WILDLIFE_SUPPORT -> R.string.plant_role_wildlife_support
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.MEDICINAL -> R.string.plant_role_medicinal
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.AROMATIC -> R.string.plant_role_aromatic
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.CULINARY -> R.string.plant_role_culinary
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.NITROGEN_FIXER -> R.string.plant_role_nitrogen_fixer
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.COMPANION -> R.string.plant_role_companion
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.HEDGE -> R.string.plant_role_hedge
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.SCREENING -> R.string.plant_role_screening
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.WINDBREAK -> R.string.plant_role_windbreak
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.GROUND_COVER -> R.string.plant_role_ground_cover
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.SOIL_IMPROVEMENT -> R.string.plant_role_soil_improvement
        com.mytuin.gardenplanner.domain.vocabulary.PlantRole.UNKNOWN -> R.string.vocab_common_unknown
    }

@StringRes
fun foodProductionCategoryLabelRes(category: com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory): Int =
    when (category) {
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.FRUIT -> R.string.food_part_fruit
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.LEAF -> R.string.food_part_leaf
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.STEM -> R.string.food_part_stem
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.FLOWER -> R.string.food_part_flower
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.ROOT -> R.string.food_part_root
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.BULB -> R.string.food_part_bulb
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.TUBER -> R.string.food_part_tuber
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.SEED -> R.string.food_part_seed
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.GRAIN -> R.string.food_part_grain
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.POD -> R.string.food_part_pod
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.SHOOT -> R.string.food_part_shoot
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.WHOLE_PLANT -> R.string.food_part_whole_plant
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.MULTIPLE -> R.string.food_part_multiple
        com.mytuin.gardenplanner.domain.vocabulary.FoodProductionCategory.UNKNOWN -> R.string.vocab_common_unknown
    }
