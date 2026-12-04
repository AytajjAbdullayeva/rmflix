package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.SessionStatusDomainModel

internal interface CheckSession {
    suspend operator fun invoke(): SessionStatusDomainModel
}
