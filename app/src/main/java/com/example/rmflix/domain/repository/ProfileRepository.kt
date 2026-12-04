package com.example.rmflix.domain.repository

import com.example.rmflix.domain.model.ProfileDomainModel

internal interface ProfileRepository {
    suspend fun readProfile(): ProfileDomainModel?
    suspend fun replacePhoto(source: String): String?
    suspend fun removeAccount(): Boolean
}
