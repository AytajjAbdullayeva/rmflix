package com.example.rmflix.domain.model

internal data class CharacterPageDomainModel(
    val characters: List<CharacterDomainModel>,
    val next: CharacterPageCursorDomainModel?
)
