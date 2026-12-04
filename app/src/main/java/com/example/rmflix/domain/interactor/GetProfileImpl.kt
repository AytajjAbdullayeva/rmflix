package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.ProfileDomainModel
import com.example.rmflix.domain.repository.ProfileRepository
import javax.inject.Inject

internal class GetProfileImpl @Inject constructor(
    private val repository: ProfileRepository
) : GetProfile {
    override suspend fun invoke(): ProfileDomainModel? = repository.readProfile()
}
