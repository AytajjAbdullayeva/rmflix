package com.example.rmflix.domain.model

internal data class ProfileDomainModel(
    val name: String,
    val surname: String,
    val age: Int,
    val email: String,
    val password: String,
    val photoPath: String?
) {
    override fun toString(): String = "ProfileDomainModel"
}
