package com.example.rmflix.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rmflix.domain.interactor.LogIn
import com.example.rmflix.domain.model.LoginResultDomainModel
import com.example.rmflix.presentation.reducer.LoginReducer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
internal class LoginViewModel @Inject constructor(
    private val logIn: LogIn,
    private val reducer: LoginReducer
) : ViewModel() {
    private val mutableState = MutableStateFlow(LoginState())
    val state = mutableState.asStateFlow()

    private val mutableEffects = MutableSharedFlow<LoginEffect>(replay = 1)
    val effects = mutableEffects.asSharedFlow()

    fun onAction(action: LoginAction) {
        when (action) {
            is LoginAction.EditEmail -> editEmail(action.value)
            is LoginAction.EditPassword -> editPassword(action.value)
            LoginAction.Submit -> submit()
            LoginAction.CreateAccount -> createAccount()
            LoginAction.EffectHandled -> clearEffect()
        }
    }

    private fun editEmail(value: String) {
        val current = mutableState.value
        if (current.canSubmit) mutableState.value = reducer.editEmail(current, value)
    }

    private fun editPassword(value: String) {
        val current = mutableState.value
        if (current.canSubmit) mutableState.value = reducer.editPassword(current, value)
    }

    private fun submit() {
        val current = mutableState.value
        if (!current.canSubmit) return
        mutableState.value = reducer.submitting(current)
        viewModelScope.launch {
            val result = logIn(current.email, current.password)
            mutableState.value = reducer.complete(mutableState.value, result)
            if (result == LoginResultDomainModel.SignedIn) mutableEffects.emit(LoginEffect.OpenMain)
        }
    }

    private fun createAccount() {
        val current = mutableState.value
        if (!current.canSubmit) return
        mutableState.value = reducer.leaveForRegistration(current)
        mutableEffects.tryEmit(LoginEffect.OpenRegistration)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun clearEffect() {
        mutableEffects.resetReplayCache()
    }
}
