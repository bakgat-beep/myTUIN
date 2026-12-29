package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.ui.components.PlantIconCategory
import com.mytuin.gardenplanner.ui.components.PlantIconKind

@StringRes
fun plantIconCategoryLabelRes(category: PlantIconCategory): Int =
    when (category) {
        PlantIconCategory.ALL -> R.string.plant_icon_category_all
        PlantIconCategory.FRUITING_VEGGIE -> R.string.plant_icon_category_fruiting
        PlantIconCategory.ROOT_TUBER -> R.string.plant_icon_category_roots
        PlantIconCategory.LEAFY_BRASSICA -> R.string.plant_icon_category_leafy
        PlantIconCategory.ALLIUM_LEGUME -> R.string.plant_icon_category_alliums_legumes
        PlantIconCategory.HERB -> R.string.plant_icon_category_herbs
        PlantIconCategory.FRUIT_FLOWER_OTHER -> R.string.plant_icon_category_fruits_flowers
    }

@StringRes
fun plantIconLabelRes(kind: PlantIconKind): Int =
    when (kind) {
        PlantIconKind.TOMATO -> R.string.plant_icon_tomato
        PlantIconKind.BELL_PEPPER -> R.string.plant_icon_bell_pepper
        PlantIconKind.CHILI_PEPPER -> R.string.plant_icon_chili_pepper
        PlantIconKind.EGGPLANT -> R.string.plant_icon_eggplant
        PlantIconKind.CUCUMBER -> R.string.plant_icon_cucumber
        PlantIconKind.ZUCCHINI -> R.string.plant_icon_zucchini
        PlantIconKind.PUMPKIN -> R.string.plant_icon_pumpkin
        PlantIconKind.CORN -> R.string.plant_icon_corn
        PlantIconKind.CARROT -> R.string.plant_icon_carrot
        PlantIconKind.POTATO -> R.string.plant_icon_potato
        PlantIconKind.BEETROOT -> R.string.plant_icon_beetroot
        PlantIconKind.RADISH -> R.string.plant_icon_radish
        PlantIconKind.TURNIP -> R.string.plant_icon_turnip
        PlantIconKind.GINGER -> R.string.plant_icon_ginger
        PlantIconKind.LETTUCE -> R.string.plant_icon_lettuce
        PlantIconKind.SPINACH -> R.string.plant_icon_spinach
        PlantIconKind.CABBAGE -> R.string.plant_icon_cabbage
        PlantIconKind.BRASSICA -> R.string.plant_icon_brassica
        PlantIconKind.KALE -> R.string.plant_icon_kale
        PlantIconKind.CELERY -> R.string.plant_icon_celery
        PlantIconKind.ONION_GARLIC -> R.string.plant_icon_onion_garlic
        PlantIconKind.LEEK -> R.string.plant_icon_leek
        PlantIconKind.PEA -> R.string.plant_icon_pea
        PlantIconKind.BEAN -> R.string.plant_icon_bean
        PlantIconKind.BASIL -> R.string.plant_icon_basil
        PlantIconKind.MINT -> R.string.plant_icon_mint
        PlantIconKind.ROSEMARY -> R.string.plant_icon_rosemary
        PlantIconKind.PARSLEY -> R.string.plant_icon_parsley
        PlantIconKind.LAVENDER -> R.string.plant_icon_lavender
        PlantIconKind.STRAWBERRY -> R.string.plant_icon_strawberry
        PlantIconKind.CITRUS -> R.string.plant_icon_citrus
        PlantIconKind.GRAPE -> R.string.plant_icon_grape
        PlantIconKind.FLOWER -> R.string.plant_icon_flower
        PlantIconKind.GENERIC -> R.string.plant_icon_generic
    }
