package com.example.rmflix.presentation.reducer

import com.example.rmflix.domain.validation.MAX_AGE_DIGITS
import com.example.rmflix.extensions.limitInputLength
import com.example.rmflix.presentation.registration.RegistrationAction
import com.example.rmflix.presentation.registration.RegistrationField
import com.example.rmflix.presentation.registration.RegistrationState

internal class RegistrationReducer {
    fun edit(state: RegistrationState, action: RegistrationAction.Edit): RegistrationState {
        val value = action.value.limitInputLength()
        val edited = when (action.field) {
            RegistrationField.Name -> state.copy(name = value)
            RegistrationField.Surname -> state.copy(surname = value)
            RegistrationField.Age -> state.copy(
                age = action.value.filter { it in '0'..'9' }.take(MAX_AGE_DIGITS)
            )
            RegistrationField.Email -> state.copy(email = value)
            RegistrationField.Password -> state.copy(password = value)
        }
        return edited.copy(fieldErrors = edited.fieldErrors - action.field, saveError = null)
    }

    fun submitting(state: RegistrationState) =
        state.copy(isSubmitting = true, fieldErrors = emptyMap(), saveError = null, accountAlreadyExists = false)

    fun invalid(state: RegistrationState, errors: Map<RegistrationField, String>) =
        state.copy(isSubmitting = false, fieldErrors = errors)

    fun saved(state: RegistrationState) =
        state.copy(isSubmitting = false, isRegistered = true, password = "")

    fun failed(state: RegistrationState, message: String, accountAlreadyExists: Boolean) =
        state.copy(isSubmitting = false, saveError = message, accountAlreadyExists = accountAlreadyExists)

    fun leavingForLogin(state: RegistrationState) =
        state.copy(password = "", accountAlreadyExists = false)
}
