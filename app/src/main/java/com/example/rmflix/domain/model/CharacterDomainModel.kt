package com.example.rmflix.domain.model

internal data class CharacterDomainModel(
    val id: Int,
    val image: String?,
    val name: String?,
    val status: String?,
    val species: String?,
    val gender: String?,
    val origin: String?,
    val location: String?
)
