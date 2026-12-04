package com.example.rmflix.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rmflix.domain.interactor.GetProfile
import com.example.rmflix.domain.interactor.LogOut
import com.example.rmflix.domain.interactor.SaveProfilePhoto
import com.example.rmflix.presentation.reducer.ProfileReducer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
internal class ProfileViewModel @Inject constructor(
    private val getProfile: GetProfile,
    private val savePhoto: SaveProfilePhoto,
    private val logOut: LogOut,
    private val reducer: ProfileReducer
) : ViewModel() {
    private val mutableState = MutableStateFlow(ProfileState())
    val state = mutableState.asStateFlow()
    private val mutableEffects = MutableSharedFlow<ProfileEffect>(replay = 1)
    val effects = mutableEffects.asSharedFlow()

    init {
        load()
    }

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.RetryLoad -> if (!state.value.busy) load()
            ProfileAction.PickPhoto -> pickPhoto()
            is ProfileAction.PhotoSelected -> replacePhoto(action.source)
            ProfileAction.TogglePassword -> togglePassword()
            ProfileAction.HidePassword -> hidePassword()
            ProfileAction.RequestLogout -> requestLogout()
            ProfileAction.CancelLogout -> dismissLogout()
            ProfileAction.ConfirmLogout -> removeAccount()
            ProfileAction.EffectHandled -> clearEffect()
        }
    }

    private fun load() {
        mutableState.value = reducer.loading(state.value)
        viewModelScope.launch {
            mutableState.value = reducer.loaded(state.value, getProfile())
        }
    }

    private fun pickPhoto() {
        if (state.value.canEdit) mutableEffects.tryEmit(ProfileEffect.OpenPhotoPicker)
    }

    private fun replacePhoto(source: String?) {
        if (source == null || !state.value.canEdit) return
        mutableState.value = reducer.savingPhoto(state.value)
        viewModelScope.launch {
            mutableState.value = reducer.photoSaved(state.value, savePhoto(source))
        }
    }

    private fun togglePassword() {
        val current = state.value
        if (current.canEdit) mutableState.value = reducer.passwordVisibility(current, !current.passwordVisible)
    }

    private fun hidePassword() {
        mutableState.value = reducer.passwordVisibility(state.value, false)
    }

    private fun requestLogout() {
        val current = state.value
        if (current.canEdit || current.removalFailed) {
            mutableState.value = reducer.confirmLogout(current, true)
        }
    }

    private fun dismissLogout() {
        mutableState.value = reducer.confirmLogout(state.value, false)
    }

    private fun removeAccount() {
        val current = state.value
        if (!current.confirmLogout || current.busy) return
        mutableState.value = reducer.removingAccount(current)
        viewModelScope.launch {
            if (logOut()) {
                mutableState.value = reducer.removed(state.value)
                mutableEffects.emit(ProfileEffect.OpenRegistration)
            } else {
                mutableState.value = reducer.removalFailed(state.value)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun clearEffect() {
        mutableEffects.resetReplayCache()
    }
}
