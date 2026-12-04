package com.example.rmflix.data.model.response

internal data class CharacterResponse(
    val id: Int?,
    val image: String?,
    val name: String?,
    val status: String?,
    val species: String?,
    val gender: String?,
    val origin: PlaceResponse?,
    val location: PlaceResponse?
)

internal data class PlaceResponse(val name: String?)
