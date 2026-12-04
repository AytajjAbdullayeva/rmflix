package com.example.rmflix.presentation.mapper

import com.example.rmflix.domain.model.AccountCreationDomainModel
import com.example.rmflix.domain.model.RegistrationFieldDomainModel
import com.example.rmflix.domain.model.RegistrationInputDomainModel
import com.example.rmflix.presentation.registration.RegistrationField
import com.example.rmflix.presentation.registration.RegistrationState

internal fun RegistrationState.toRegistrationInput() =
    RegistrationInputDomainModel(name, surname, age, email, password)

internal fun Set<RegistrationFieldDomainModel>.toFieldMessages(): Map<RegistrationField, String> =
    associate { field ->
        when (field) {
            RegistrationFieldDomainModel.Name -> RegistrationField.Name to "Enter your name."
            RegistrationFieldDomainModel.Surname -> RegistrationField.Surname to "Enter your surname."
            RegistrationFieldDomainModel.Age -> RegistrationField.Age to "Enter a valid age in years."
            RegistrationFieldDomainModel.Email -> RegistrationField.Email to "Enter a valid email address."
            RegistrationFieldDomainModel.Password -> RegistrationField.Password to "Enter at least 8 characters."
        }
    }

internal fun AccountCreationDomainModel.toSaveMessage(): String? = when (this) {
    AccountCreationDomainModel.Saved -> null
    AccountCreationDomainModel.AlreadyExists -> "An account already exists on this device. Log in."
    AccountCreationDomainModel.StorageFailure -> "Could not save your account. Try again."
}
