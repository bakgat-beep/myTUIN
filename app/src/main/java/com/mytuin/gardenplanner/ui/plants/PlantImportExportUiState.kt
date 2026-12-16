package com.mytuin.gardenplanner.ui.plants

import androidx.annotation.StringRes
import com.mytuin.gardenplanner.domain.transfer.ImportConflictChoice
import com.mytuin.gardenplanner.domain.transfer.PlantImportPreview
import com.mytuin.gardenplanner.domain.transfer.PlantImportReport

sealed interface TransferMessage {
    data class Resource(
        @param:StringRes val resId: Int,
        val args: List<Any> = emptyList(),
    ) : TransferMessage

    data class Raw(
        val text: String,
    ) : TransferMessage
}

data class PlantImportExportUiState(
    val isBusy: Boolean = false,
    val preview: PlantImportPreview? = null,
    val conflictChoices: Map<String, ImportConflictChoice> = emptyMap(),
    val lastReport: PlantImportReport? = null,
    val statusMessage: TransferMessage? = null,
    val errorMessage: TransferMessage? = null,
)
