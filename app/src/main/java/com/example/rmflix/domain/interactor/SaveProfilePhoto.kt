package com.example.rmflix.domain.interactor

internal interface SaveProfilePhoto {
    suspend operator fun invoke(source: String): String?
}
