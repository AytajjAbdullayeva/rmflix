package com.example.rmflix.presentation.registration

internal data class RegistrationState(
    val name: String = "",
    val surname: String = "",
    val age: String = "",
    val email: String = "",
    val password: String = "",
    val fieldErrors: Map<RegistrationField, String> = emptyMap(),
    val saveError: String? = null,
    val accountAlreadyExists: Boolean = false,
    val isSubmitting: Boolean = false,
    val isRegistered: Boolean = false
) {
    val canSubmit: Boolean get() = !isSubmitting && !isRegistered

    override fun toString(): String =
        "RegistrationState(isSubmitting=$isSubmitting, isRegistered=$isRegistered)"
}

internal enum class RegistrationField {
    Name, Surname, Age, Email, Password
}

internal sealed interface RegistrationAction {
    class Edit(val field: RegistrationField, val value: String) : RegistrationAction
    data object Submit : RegistrationAction
    data object OpenLogin : RegistrationAction
}

internal sealed interface RegistrationEffect {
    data object OpenLogin : RegistrationEffect
}
