package com.example.rmflix.data.repository

import com.example.rmflix.data.remote.CharacterRemoteSource
import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.domain.model.CharacterPageDomainModel
import com.example.rmflix.domain.repository.CharacterRepository
import com.example.rmflix.exception.NetworkException
import com.example.rmflix.mapper.toCharacterFailure
import com.example.rmflix.mapper.toDataQuery
import com.example.rmflix.mapper.toDomainPage
import javax.inject.Inject

internal class RemoteCharacterRepository @Inject constructor(
    private val source: CharacterRemoteSource
) : CharacterRepository {
    override suspend fun fetchPage(cursor: CharacterPageCursorDomainModel): CharacterPageDomainModel =
        try {
            source.fetch(cursor.toDataQuery()).toDomainPage(cursor)
        } catch (failure: NetworkException) {
            throw failure.toCharacterFailure(cursor)
        }
}
