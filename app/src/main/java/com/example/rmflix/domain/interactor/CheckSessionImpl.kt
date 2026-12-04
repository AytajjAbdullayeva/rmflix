package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.AuthenticationAccountDomainModel
import com.example.rmflix.domain.model.SessionStatusDomainModel
import com.example.rmflix.domain.repository.AuthenticationRepository
import javax.inject.Inject

internal class CheckSessionImpl @Inject constructor(
    private val repository: AuthenticationRepository
) : CheckSession {
    override suspend fun invoke(): SessionStatusDomainModel =
        when (val account = repository.readAuthenticationAccount()) {
            AuthenticationAccountDomainModel.Absent -> SessionStatusDomainModel.NoAccount
            AuthenticationAccountDomainModel.Unavailable -> SessionStatusDomainModel.Unavailable
            is AuthenticationAccountDomainModel.Available ->
                if (account.sessionActive) SessionStatusDomainModel.Active else SessionStatusDomainModel.Inactive
        }
}
