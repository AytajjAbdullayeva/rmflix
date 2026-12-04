package com.example.rmflix.data.repository

import com.example.rmflix.data.local.LocalAccountDataSource
import com.example.rmflix.domain.model.AccountCreationDomainModel
import com.example.rmflix.domain.model.AuthenticationAccountDomainModel
import com.example.rmflix.domain.model.NewAccountDomainModel
import com.example.rmflix.domain.model.ProfileDomainModel
import com.example.rmflix.domain.repository.AccountRepository
import com.example.rmflix.domain.repository.AuthenticationRepository
import com.example.rmflix.domain.repository.ProfileRepository
import com.example.rmflix.exception.LocalStorageException
import com.example.rmflix.mapper.toLocalAccount
import com.example.rmflix.mapper.toAuthenticationAccount
import com.example.rmflix.mapper.toProfile
import javax.inject.Inject

internal class LocalAccountRepository @Inject constructor(
    private val dataSource: LocalAccountDataSource
) : AccountRepository, AuthenticationRepository, ProfileRepository {
    override suspend fun createAccount(account: NewAccountDomainModel): AccountCreationDomainModel =
        try {
            if (dataSource.createAccount(account.toLocalAccount())) AccountCreationDomainModel.Saved
            else AccountCreationDomainModel.AlreadyExists
        } catch (_: LocalStorageException) {
            AccountCreationDomainModel.StorageFailure
        }

    override suspend fun readAuthenticationAccount(): AuthenticationAccountDomainModel =
        try {
            dataSource.readAccount()?.toAuthenticationAccount() ?: AuthenticationAccountDomainModel.Absent
        } catch (_: LocalStorageException) {
            AuthenticationAccountDomainModel.Unavailable
        }

    override suspend fun activateSession(): Boolean = try {
        dataSource.writeSession(active = true)
        true
    } catch (_: LocalStorageException) {
        false
    }

    override suspend fun readProfile(): ProfileDomainModel? = try {
        dataSource.readProfile().toProfile()
    } catch (_: LocalStorageException) {
        null
    }

    override suspend fun replacePhoto(source: String): String? = try {
        dataSource.replacePhoto(source)
    } catch (_: LocalStorageException) {
        null
    }

    override suspend fun removeAccount(): Boolean = try {
        dataSource.removeAccount()
        true
    } catch (_: LocalStorageException) {
        false
    }
}
