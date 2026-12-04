package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.ProfileDomainModel

internal interface GetProfile {
    suspend operator fun invoke(): ProfileDomainModel?
}
