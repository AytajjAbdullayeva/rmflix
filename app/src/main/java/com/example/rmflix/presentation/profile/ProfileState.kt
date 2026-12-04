package com.example.rmflix.presentation.profile

import com.example.rmflix.domain.model.ProfileDomainModel

internal data class ProfileState(
    val profile: ProfileDomainModel? = null,
    val loading: Boolean = true,
    val savingPhoto: Boolean = false,
    val removingAccount: Boolean = false,
    val removalFailed: Boolean = false,
    val passwordVisible: Boolean = false,
    val confirmLogout: Boolean = false,
    val error: String? = null
) {
    val busy: Boolean get() = loading || savingPhoto || removingAccount
    val canEdit: Boolean get() = !busy && !removalFailed && profile != null
}

internal sealed interface ProfileAction {
    data object RetryLoad : ProfileAction
    data object PickPhoto : ProfileAction
    class PhotoSelected(val source: String?) : ProfileAction
    data object TogglePassword : ProfileAction
    data object HidePassword : ProfileAction
    data object RequestLogout : ProfileAction
    data object CancelLogout : ProfileAction
    data object ConfirmLogout : ProfileAction
    data object EffectHandled : ProfileAction
}

internal sealed interface ProfileEffect {
    data object OpenPhotoPicker : ProfileEffect
    data object OpenRegistration : ProfileEffect
}
