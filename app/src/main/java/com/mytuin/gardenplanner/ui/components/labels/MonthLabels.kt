package com.mytuin.gardenplanner.ui.components.labels

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.R

private val MONTH_SHORT_LABELS: List<Int> =
    listOf(
        R.string.month_short_1,
        R.string.month_short_2,
        R.string.month_short_3,
        R.string.month_short_4,
        R.string.month_short_5,
        R.string.month_short_6,
        R.string.month_short_7,
        R.string.month_short_8,
        R.string.month_short_9,
        R.string.month_short_10,
        R.string.month_short_11,
        R.string.month_short_12,
    )

@StringRes
fun monthShortLabelRes(month: Int): Int? = MONTH_SHORT_LABELS.getOrNull(month - 1)
