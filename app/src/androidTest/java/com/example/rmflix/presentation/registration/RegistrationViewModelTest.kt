package com.example.rmflix.presentation.registration

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.rmflix.domain.interactor.RegisterAccountImpl
import com.example.rmflix.domain.model.AccountCreationDomainModel
import com.example.rmflix.domain.model.NewAccountDomainModel
import com.example.rmflix.domain.repository.AccountRepository
import com.example.rmflix.presentation.reducer.RegistrationReducer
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
class RegistrationViewModelTest {
    @Test
    fun preventsConcurrentSavesAndRetainsInputForRetryAndDuplicate() = runBlocking(Dispatchers.Main) {
        val requests = Channel<CompletableDeferred<AccountCreationDomainModel>>(Channel.UNLIMITED)
        val repository = object : AccountRepository {
            override suspend fun createAccount(account: NewAccountDomainModel): AccountCreationDomainModel {
                val result = CompletableDeferred<AccountCreationDomainModel>()
                requests.send(result)
                return result.await()
            }
        }
        val viewModel = RegistrationViewModel(RegisterAccountImpl(repository), RegistrationReducer())
        val values = listOf("Jamie", "Taylor", "24", "dummy@example.test", "  demo-pass  ")
        RegistrationField.entries.zip(values).forEach { (field, value) ->
            viewModel.onAction(RegistrationAction.Edit(field, value))
        }

        withTimeout(5_000) {
            viewModel.onAction(RegistrationAction.Submit)
            viewModel.onAction(RegistrationAction.Submit)
            val first = requests.receive()
            assertTrue(viewModel.state.value.isSubmitting)
            assertTrue(requests.tryReceive().isFailure)
            first.complete(AccountCreationDomainModel.StorageFailure)
            val failed = viewModel.state.first { !it.isSubmitting }
            assertEquals("Could not save your account. Try again.", failed.saveError)
            assertEquals("  demo-pass  ", failed.password)
            assertEquals("dummy@example.test", failed.email)

            viewModel.onAction(RegistrationAction.Submit)
            requests.receive().complete(AccountCreationDomainModel.AlreadyExists)
            assertEquals(
                "An account already exists on this device. Log in.",
                viewModel.state.first { !it.isSubmitting }.saveError
            )

            viewModel.onAction(RegistrationAction.Submit)
            requests.receive().complete(AccountCreationDomainModel.Saved)
            assertEquals(RegistrationEffect.OpenLogin, viewModel.effects.first())
            assertTrue(viewModel.state.value.isRegistered)
            assertEquals("", viewModel.state.value.password)
        }
    }
}
