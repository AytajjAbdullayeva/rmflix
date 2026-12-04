package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.repository.ProfileRepository
import javax.inject.Inject

internal class LogOutImpl @Inject constructor(
    private val repository: ProfileRepository
) : LogOut {
    override suspend fun invoke(): Boolean = repository.removeAccount()
}
