package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.AuthenticationAccountDomainModel
import com.example.rmflix.domain.model.LoginResultDomainModel
import com.example.rmflix.domain.model.SessionStatusDomainModel
import com.example.rmflix.domain.repository.AuthenticationRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LogInTest {
    private val email = "demo@example.test"
    private val password = "  demo-pass  "
    private var stored: AuthenticationAccountDomainModel =
        AuthenticationAccountDomainModel.Available(email, password, sessionActive = false)
    private var reads = 0
    private var activations = 0
    private var writeSucceeds = true
    private val repository = object : AuthenticationRepository {
        override suspend fun readAuthenticationAccount(): AuthenticationAccountDomainModel {
            reads++
            return stored
        }

        override suspend fun activateSession(): Boolean {
            activations++
            if (writeSucceeds) {
                stored = AuthenticationAccountDomainModel.Available(email, password, sessionActive = true)
            }
            return writeSucceeds
        }
    }
    private val login = LogInImpl(repository)
    private val check = CheckSessionImpl(repository)

    @Test
    fun validatesBothFieldsBeforeReadingStorage() = runBlocking {
        assertEquals(LoginResultDomainModel.Invalid(true, true), login("bad@", ""))
        assertEquals(0, reads)
        assertEquals(0, activations)
    }

    @Test
    fun trimsEmailButComparesPasswordVerbatim() = runBlocking {
        assertEquals(LoginResultDomainModel.IncorrectCredentials, login(email, password.trim()))
        assertEquals(LoginResultDomainModel.IncorrectCredentials, login("other@example.test", password))
        assertEquals(0, activations)
        assertEquals(LoginResultDomainModel.SignedIn, login(" $email ", password))
        assertEquals(1, activations)
        assertEquals(SessionStatusDomainModel.Active, check())
    }

    @Test
    fun failedSessionWriteDoesNotSignInAndCanBeRetried() = runBlocking {
        writeSucceeds = false
        assertEquals(LoginResultDomainModel.StorageFailure, login(email, password))
        assertEquals(SessionStatusDomainModel.Inactive, check())
        writeSucceeds = true
        assertEquals(LoginResultDomainModel.SignedIn, login(email, password))
        assertEquals(SessionStatusDomainModel.Active, check())
    }

    @Test
    fun absentAndUnreadableAccountsNeverOpenAnActiveSession() = runBlocking {
        stored = AuthenticationAccountDomainModel.Absent
        assertEquals(SessionStatusDomainModel.NoAccount, check())
        assertEquals(LoginResultDomainModel.IncorrectCredentials, login(email, password))
        stored = AuthenticationAccountDomainModel.Unavailable
        assertEquals(SessionStatusDomainModel.Unavailable, check())
        assertEquals(LoginResultDomainModel.StorageFailure, login(email, password))
        assertEquals(0, activations)
    }
}
