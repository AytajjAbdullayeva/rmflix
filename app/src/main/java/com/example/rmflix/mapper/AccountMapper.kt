package com.example.rmflix.mapper

import com.example.rmflix.data.model.LocalAccountDataModel
import com.example.rmflix.data.model.LocalProfileDataModel
import com.example.rmflix.domain.model.AuthenticationAccountDomainModel
import com.example.rmflix.domain.model.NewAccountDomainModel
import com.example.rmflix.domain.model.ProfileDomainModel

internal fun NewAccountDomainModel.toLocalAccount() =
    LocalAccountDataModel(name = name, surname = surname, age = age, email = email, password = password)

internal fun LocalAccountDataModel.toAuthenticationAccount() =
    AuthenticationAccountDomainModel.Available(email, password, sessionActive)

internal fun LocalProfileDataModel.toProfile() =
    ProfileDomainModel(account.name, account.surname, account.age, account.email, account.password, photoPath)
