package com.example.rmflix.domain.model

internal sealed interface AuthenticationAccountDomainModel {
    data object Absent : AuthenticationAccountDomainModel
    data object Unavailable : AuthenticationAccountDomainModel

    class Available(
        val email: String,
        val password: String,
        val sessionActive: Boolean
    ) : AuthenticationAccountDomainModel
}
