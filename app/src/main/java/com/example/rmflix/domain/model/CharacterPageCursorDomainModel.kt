package com.example.rmflix.domain.model

internal enum class CharacterStatusDomainModel { Alive, Dead, Unknown }

internal data class CharacterPageCursorDomainModel(
    val page: Int = 1,
    val name: String? = null,
    val status: CharacterStatusDomainModel? = null
)
