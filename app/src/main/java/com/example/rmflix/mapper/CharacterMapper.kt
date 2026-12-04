package com.example.rmflix.mapper

import com.example.rmflix.data.model.CharacterDataModel
import com.example.rmflix.data.model.CharacterPageDataModel
import com.example.rmflix.data.model.CharacterPageQueryDataModel
import com.example.rmflix.data.model.response.CharacterPageResponse
import com.example.rmflix.data.model.response.CharacterResponse
import com.example.rmflix.domain.model.CharacterDomainModel
import com.example.rmflix.domain.model.CharacterFailureDomainModel
import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.domain.model.CharacterPageDomainModel
import com.example.rmflix.exception.CharacterPageException
import com.example.rmflix.exception.NetworkException
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal fun CharacterPageCursorDomainModel.toDataQuery() =
    CharacterPageQueryDataModel(page, name, status?.name?.lowercase())

internal fun CharacterPageResponse.toDataPage(currentPage: Int): CharacterPageDataModel {
    val pageInfo = info ?: throw NetworkException(NetworkException.Kind.Decoding)
    val entries = results ?: throw NetworkException(NetworkException.Kind.Decoding)
    val next = pageInfo.next?.let { link ->
        link.toHttpUrlOrNull()?.queryParameter("page")?.toIntOrNull()?.takeIf { it > currentPage }
            ?: throw NetworkException(NetworkException.Kind.Decoding)
    }
    return CharacterPageDataModel(entries.map { entry ->
        entry?.toDataCharacter() ?: throw NetworkException(NetworkException.Kind.Decoding)
    }, next)
}

private fun CharacterResponse.toDataCharacter() = CharacterDataModel(
    id?.takeIf { it > 0 } ?: throw NetworkException(NetworkException.Kind.Decoding),
    image, name, status, species, gender, origin?.name, location?.name
)

internal fun CharacterPageDataModel.toDomainPage(cursor: CharacterPageCursorDomainModel) =
    CharacterPageDomainModel(characters.map { it.toDomainCharacter() }, nextPage?.let { cursor.copy(page = it) })

private fun CharacterDataModel.toDomainCharacter() =
    CharacterDomainModel(id, image, name, status, species, gender, origin, location)

internal fun NetworkException.toCharacterFailure(cursor: CharacterPageCursorDomainModel): CharacterPageException {
    val domainKind = when (kind) {
        NetworkException.Kind.Http -> CharacterFailureDomainModel.Http
        NetworkException.Kind.Connection -> CharacterFailureDomainModel.Connection
        NetworkException.Kind.Tls -> CharacterFailureDomainModel.Tls
        NetworkException.Kind.Timeout -> CharacterFailureDomainModel.Timeout
        NetworkException.Kind.Decoding -> CharacterFailureDomainModel.Decoding
    }
    return CharacterPageException(cursor, domainKind, httpStatus)
}
