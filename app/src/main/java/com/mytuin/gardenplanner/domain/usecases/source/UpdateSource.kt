package com.mytuin.gardenplanner.domain.usecases.source

import com.mytuin.gardenplanner.domain.error.NotFoundError
import com.mytuin.gardenplanner.domain.error.ValidationError
import com.mytuin.gardenplanner.domain.model.garden.KnownDate
import com.mytuin.gardenplanner.domain.model.garden.Source
import com.mytuin.gardenplanner.domain.repository.SourceRepository
import com.mytuin.gardenplanner.domain.vocabulary.GeographicScope
import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import com.mytuin.gardenplanner.domain.vocabulary.SourceStatus
import com.mytuin.gardenplanner.domain.vocabulary.SourceType
import javax.inject.Inject

data class UpdateSourceInput(
    val id: String,
    val sourceType: SourceType,
    val status: SourceStatus,
    val title: String?,
    val authorOrOrganisation: String?,
    val publicationDate: KnownDate? = null,
    val accessDate: KnownDate? = null,
    val url: String? = null,
    val geographicScope: GeographicScope? = null,
    val hemisphere: Hemisphere? = null,
    val context: String? = null,
    val notes: String? = null,
)

/**
 * Updates editable metadata fields of a [Source] while preserving its
 * immutable [Source.id] and [Source.createdAt] (SC8 (a)).
 */
class UpdateSource
    @Inject
    constructor(
        private val repository: SourceRepository,
    ) {
        suspend operator fun invoke(input: UpdateSourceInput): Source {
            val cleanTitle = input.title?.trim()?.takeIf { it.isNotEmpty() }
            val cleanAuthor = input.authorOrOrganisation?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanTitle == null && cleanAuthor == null) {
                throw ValidationError(
                    field = "title",
                    reason = "Source requires at least a title or an author/organisation.",
                )
            }
            val existing =
                repository.getSource(input.id)
                    ?: throw NotFoundError("Source", input.id)
            val updated =
                existing.copy(
                    sourceType = input.sourceType,
                    status = input.status,
                    title = cleanTitle,
                    authorOrOrganisation = cleanAuthor,
                    publicationDate = input.publicationDate,
                    accessDate = input.accessDate,
                    url = input.url?.trim()?.takeIf { it.isNotEmpty() },
                    geographicScope = input.geographicScope,
                    hemisphere = input.hemisphere,
                    context = input.context?.trim()?.takeIf { it.isNotEmpty() },
                    notes = input.notes?.trim()?.takeIf { it.isNotEmpty() },
                )
            repository.update(updated)
            return updated
        }
    }
