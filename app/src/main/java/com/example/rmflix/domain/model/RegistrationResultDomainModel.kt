package com.example.rmflix.domain.model

internal enum class RegistrationFieldDomainModel {
    Name, Surname, Age, Email, Password
}

internal enum class AccountCreationDomainModel {
    Saved, AlreadyExists, StorageFailure
}

internal sealed interface RegistrationResultDomainModel {
    data class Invalid(val fields: Set<RegistrationFieldDomainModel>) : RegistrationResultDomainModel
    data class Finished(val creation: AccountCreationDomainModel) : RegistrationResultDomainModel
}
