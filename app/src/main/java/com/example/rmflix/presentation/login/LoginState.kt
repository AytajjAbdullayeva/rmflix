package com.example.rmflix.presentation.login

internal data class LoginState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val submitError: String? = null,
    val isSubmitting: Boolean = false,
    val isSignedIn: Boolean = false
) {
    val canSubmit: Boolean get() = !isSubmitting && !isSignedIn

    override fun toString(): String =
        "LoginState(isSubmitting=$isSubmitting, isSignedIn=$isSignedIn)"
}

internal sealed interface LoginAction {
    class EditEmail(val value: String) : LoginAction
    class EditPassword(val value: String) : LoginAction
    data object Submit : LoginAction
    data object CreateAccount : LoginAction
    data object EffectHandled : LoginAction
}

internal sealed interface LoginEffect {
    data object OpenMain : LoginEffect
    data object OpenRegistration : LoginEffect
}
