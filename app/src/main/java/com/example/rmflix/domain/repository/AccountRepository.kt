package com.example.rmflix.domain.repository

import com.example.rmflix.domain.model.AccountCreationDomainModel
import com.example.rmflix.domain.model.NewAccountDomainModel

internal interface AccountRepository {
    suspend fun createAccount(account: NewAccountDomainModel): AccountCreationDomainModel
}
