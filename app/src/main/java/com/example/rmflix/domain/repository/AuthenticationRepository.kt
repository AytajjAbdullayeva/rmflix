package com.example.rmflix.domain.repository

import com.example.rmflix.domain.model.AuthenticationAccountDomainModel

internal interface AuthenticationRepository {
    suspend fun readAuthenticationAccount(): AuthenticationAccountDomainModel
    suspend fun activateSession(): Boolean
}
