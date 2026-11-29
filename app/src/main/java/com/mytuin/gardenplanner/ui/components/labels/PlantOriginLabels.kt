package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R
import com.mytuin.gardenplanner.domain.vocabulary.DataOrigin

@StringRes
fun dataOriginLabelRes(origin: DataOrigin): Int =
    when (origin) {
        DataOrigin.BUILT_IN -> R.string.origin_built_in
        DataOrigin.USER_CREATED,
        DataOrigin.USER_OBSERVED,
        DataOrigin.USER_MEASURED,
        -> R.string.origin_user_created
        DataOrigin.USER_IMPORTED -> R.string.origin_user_imported
        DataOrigin.EXTERNAL_DATASET -> R.string.origin_external_dataset
        DataOrigin.COMMUNITY_CONTRIBUTED -> R.string.origin_community
        DataOrigin.CURATED,
        DataOrigin.SYSTEM_DERIVED,
        DataOrigin.SYSTEM_INFERRED,
        -> R.string.origin_curated
    }
