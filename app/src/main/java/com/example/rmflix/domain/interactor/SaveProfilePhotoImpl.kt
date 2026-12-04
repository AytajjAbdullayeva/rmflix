package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.repository.ProfileRepository
import javax.inject.Inject

internal class SaveProfilePhotoImpl @Inject constructor(
    private val repository: ProfileRepository
) : SaveProfilePhoto {
    override suspend fun invoke(source: String): String? = repository.replacePhoto(source)
}
