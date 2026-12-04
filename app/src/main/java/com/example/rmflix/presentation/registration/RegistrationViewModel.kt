package com.example.rmflix.presentation.registration

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rmflix.domain.interactor.RegisterAccount
import com.example.rmflix.domain.model.AccountCreationDomainModel
import com.example.rmflix.domain.model.RegistrationResultDomainModel
import com.example.rmflix.presentation.mapper.toFieldMessages
import com.example.rmflix.presentation.mapper.toRegistrationInput
import com.example.rmflix.presentation.mapper.toSaveMessage
import com.example.rmflix.presentation.reducer.RegistrationReducer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
internal class RegistrationViewModel @Inject constructor(
    private val registerAccount: RegisterAccount,
    private val reducer: RegistrationReducer
) : ViewModel() {
    private val mutableState = MutableStateFlow(RegistrationState())
    val state = mutableState.asStateFlow()

    // Keep success available through a lifecycle stop until navigation removes this destination.
    private val mutableEffects = MutableSharedFlow<RegistrationEffect>(replay = 1)
    val effects = mutableEffects.asSharedFlow()

    fun onAction(action: RegistrationAction) {
        when (action) {
            is RegistrationAction.Edit -> edit(action)
            RegistrationAction.Submit -> submit()
            RegistrationAction.OpenLogin -> openLogin()
        }
    }

    private fun edit(action: RegistrationAction.Edit) {
        val current = mutableState.value
        if (current.canSubmit) mutableState.value = reducer.edit(current, action)
    }

    private fun openLogin() {
        val current = state.value
        if (!current.accountAlreadyExists) return
        mutableState.value = reducer.leavingForLogin(current)
        mutableEffects.tryEmit(RegistrationEffect.OpenLogin)
    }

    private fun submit() {
        val current = mutableState.value
        if (!current.canSubmit) return
        mutableState.value = reducer.submitting(current)
        viewModelScope.launch {
            when (val result = registerAccount(current.toRegistrationInput())) {
                is RegistrationResultDomainModel.Invalid ->
                    mutableState.value = reducer.invalid(mutableState.value, result.fields.toFieldMessages())
                is RegistrationResultDomainModel.Finished -> {
                    val error = result.creation.toSaveMessage()
                    if (error == null) {
                        mutableState.value = reducer.saved(mutableState.value)
                        mutableEffects.emit(RegistrationEffect.OpenLogin)
                    } else {
                        mutableState.value = reducer.failed(
                            mutableState.value,
                            error,
                            accountAlreadyExists = result.creation == AccountCreationDomainModel.AlreadyExists
                        )
                    }
                }
            }
        }
    }
}
