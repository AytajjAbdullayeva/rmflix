package com.example.rmflix.exception

import com.example.rmflix.domain.model.CharacterFailureDomainModel
import com.example.rmflix.domain.model.CharacterPageCursorDomainModel

internal class CharacterPageException(
    val failedCursor: CharacterPageCursorDomainModel,
    val kind: CharacterFailureDomainModel,
    val httpStatus: Int? = null
) : Exception("Character page request failed: $kind")
