package com.example.rmflix.domain.repository

import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.domain.model.CharacterPageDomainModel

internal interface CharacterRepository {
    suspend fun fetchPage(cursor: CharacterPageCursorDomainModel): CharacterPageDomainModel
}
