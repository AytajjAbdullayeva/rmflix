package com.example.rmflix.presentation.reducer

import com.example.rmflix.domain.model.LoginResultDomainModel
import com.example.rmflix.extensions.limitInputLength
import com.example.rmflix.presentation.login.LoginState
import com.example.rmflix.presentation.mapper.toEmailError
import com.example.rmflix.presentation.mapper.toPasswordError
import com.example.rmflix.presentation.mapper.toSubmitError

internal class LoginReducer {
    fun editEmail(state: LoginState, value: String) =
        state.copy(email = value.limitInputLength(), emailError = null, submitError = null)

    fun editPassword(state: LoginState, value: String) =
        state.copy(password = value.limitInputLength(), passwordError = null, submitError = null)

    fun submitting(state: LoginState) =
        state.copy(isSubmitting = true, emailError = null, passwordError = null, submitError = null)

    fun complete(state: LoginState, result: LoginResultDomainModel): LoginState = when (result) {
        is LoginResultDomainModel.Invalid -> state.copy(
            isSubmitting = false,
            emailError = result.toEmailError(),
            passwordError = result.toPasswordError()
        )
        LoginResultDomainModel.SignedIn -> state.copy(isSubmitting = false, isSignedIn = true, password = "")
        else -> state.copy(isSubmitting = false, submitError = result.toSubmitError())
    }

    fun leaveForRegistration(state: LoginState) =
        state.copy(password = "", passwordError = null, submitError = null)
}
