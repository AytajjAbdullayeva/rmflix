package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.LoginResultDomainModel

internal interface LogIn {
    suspend operator fun invoke(email: String, password: String): LoginResultDomainModel
}
