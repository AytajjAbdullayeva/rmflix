package com.example.rmflix.presentation.reducer

import com.example.rmflix.domain.model.ProfileDomainModel
import com.example.rmflix.presentation.profile.ProfileState

internal class ProfileReducer {
    fun loading(state: ProfileState) = state.copy(loading = true, error = null)

    fun loaded(state: ProfileState, profile: ProfileDomainModel?) = state.copy(
        loading = false,
        profile = profile,
        error = if (profile == null) "Could not load your profile." else null
    )

    fun savingPhoto(state: ProfileState) = state.copy(savingPhoto = true, error = null)

    fun photoSaved(state: ProfileState, path: String?) = state.copy(
        savingPhoto = false,
        profile = if (path == null) state.profile else state.profile?.copy(photoPath = path),
        error = if (path == null) "Could not save the profile photo. Try again." else null
    )

    fun passwordVisibility(state: ProfileState, visible: Boolean) = state.copy(passwordVisible = visible)

    fun confirmLogout(state: ProfileState, visible: Boolean) = state.copy(confirmLogout = visible)

    fun removingAccount(state: ProfileState) = state.copy(
        removingAccount = true,
        confirmLogout = false,
        passwordVisible = false,
        error = null
    )

    fun removed(state: ProfileState) = state.copy(profile = null, removalFailed = false)

    fun removalFailed(state: ProfileState) = state.copy(
        removingAccount = false,
        removalFailed = true,
        profile = null,
        error = "Could not finish logging out. Try again."
    )
}
