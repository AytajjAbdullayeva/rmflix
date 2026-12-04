package com.example.rmflix.presentation.mapper

import com.example.rmflix.domain.model.LoginResultDomainModel

internal fun LoginResultDomainModel.toSubmitError(): String? = when (this) {
    LoginResultDomainModel.IncorrectCredentials -> "Email or password is incorrect."
    LoginResultDomainModel.StorageFailure -> "Could not log in. Try again."
    else -> null
}

internal fun LoginResultDomainModel.Invalid.toEmailError(): String? =
    "Enter a valid email address.".takeIf { invalidEmail }

internal fun LoginResultDomainModel.Invalid.toPasswordError(): String? =
    "Enter your password.".takeIf { missingPassword }
