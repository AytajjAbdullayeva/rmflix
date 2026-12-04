package com.example.rmflix.domain.interactor

internal interface LogOut {
    suspend operator fun invoke(): Boolean
}
