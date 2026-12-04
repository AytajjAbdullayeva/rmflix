package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.RegistrationInputDomainModel
import com.example.rmflix.domain.model.RegistrationResultDomainModel

internal interface RegisterAccount {
    suspend operator fun invoke(input: RegistrationInputDomainModel): RegistrationResultDomainModel
}
