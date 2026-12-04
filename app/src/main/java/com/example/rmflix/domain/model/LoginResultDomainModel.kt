package com.example.rmflix.domain.model

internal sealed interface LoginResultDomainModel {
    data class Invalid(val invalidEmail: Boolean, val missingPassword: Boolean) : LoginResultDomainModel
    data object IncorrectCredentials : LoginResultDomainModel
    data object StorageFailure : LoginResultDomainModel
    data object SignedIn : LoginResultDomainModel
}
