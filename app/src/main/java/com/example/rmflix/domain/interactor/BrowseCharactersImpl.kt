package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.domain.repository.CharacterRepository
import javax.inject.Inject

internal class BrowseCharactersImpl @Inject constructor(
    private val repository: CharacterRepository
) : BrowseCharacters {
    override suspend fun invoke(cursor: CharacterPageCursorDomainModel) = repository.fetchPage(cursor)
}
