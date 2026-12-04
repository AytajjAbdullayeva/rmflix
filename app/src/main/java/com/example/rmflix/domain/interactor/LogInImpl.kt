package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.AuthenticationAccountDomainModel
import com.example.rmflix.domain.model.LoginResultDomainModel
import com.example.rmflix.domain.repository.AuthenticationRepository
import com.example.rmflix.domain.validation.isValidEmail
import javax.inject.Inject

internal class LogInImpl @Inject constructor(
    private val repository: AuthenticationRepository
) : LogIn {
    override suspend fun invoke(email: String, password: String): LoginResultDomainModel {
        val normalizedEmail = email.trim()
        val invalidEmail = !normalizedEmail.isValidEmail()
        val missingPassword = password.isEmpty()
        if (invalidEmail || missingPassword) {
            return LoginResultDomainModel.Invalid(invalidEmail, missingPassword)
        }
        return when (val account = repository.readAuthenticationAccount()) {
            AuthenticationAccountDomainModel.Absent -> LoginResultDomainModel.IncorrectCredentials
            AuthenticationAccountDomainModel.Unavailable -> LoginResultDomainModel.StorageFailure
            is AuthenticationAccountDomainModel.Available -> {
                if (account.email != normalizedEmail || account.password != password) {
                    return LoginResultDomainModel.IncorrectCredentials
                }
                if (repository.activateSession()) LoginResultDomainModel.SignedIn
                else LoginResultDomainModel.StorageFailure
            }
        }
    }
}
