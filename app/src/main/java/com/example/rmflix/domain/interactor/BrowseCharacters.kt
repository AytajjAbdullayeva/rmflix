package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.domain.model.CharacterPageDomainModel

internal interface BrowseCharacters {
    suspend operator fun invoke(cursor: CharacterPageCursorDomainModel): CharacterPageDomainModel
}
