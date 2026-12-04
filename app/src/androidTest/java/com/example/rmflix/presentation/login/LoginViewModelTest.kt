package com.example.rmflix.presentation.login

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.rmflix.domain.interactor.LogIn
import com.example.rmflix.domain.model.LoginResultDomainModel
import com.example.rmflix.presentation.reducer.LoginReducer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginViewModelTest {
    @Test
    fun repeatedTapsStartOneSaveAndFailureKeepsInputForRetry() = runBlocking(Dispatchers.Main) {
        val writes = Channel<CompletableDeferred<LoginResultDomainModel>>(Channel.UNLIMITED)
        val viewModel = LoginViewModel(object : LogIn {
            override suspend fun invoke(email: String, password: String): LoginResultDomainModel {
                val result = CompletableDeferred<LoginResultDomainModel>()
                writes.send(result)
                return result.await()
            }
        }, LoginReducer())

        viewModel.onAction(LoginAction.EditEmail("demo@example.test"))
        viewModel.onAction(LoginAction.EditPassword("  demo-pass  "))
        withTimeout(5_000) {
            viewModel.onAction(LoginAction.Submit)
            viewModel.onAction(LoginAction.Submit)
            val first = writes.receive()
            assertTrue(writes.tryReceive().isFailure)
            assertTrue(viewModel.state.value.isSubmitting)
            first.complete(LoginResultDomainModel.StorageFailure)
            val failed = viewModel.state.first { !it.isSubmitting }
            assertEquals("Could not log in. Try again.", failed.submitError)
            assertEquals("  demo-pass  ", failed.password)

            viewModel.onAction(LoginAction.Submit)
            writes.receive().complete(LoginResultDomainModel.SignedIn)
            assertEquals(LoginEffect.OpenMain, viewModel.effects.first())
            assertEquals("", viewModel.state.value.password)
            viewModel.onAction(LoginAction.EffectHandled)
            assertTrue(viewModel.effects.replayCache.isEmpty())
        }
    }
}
