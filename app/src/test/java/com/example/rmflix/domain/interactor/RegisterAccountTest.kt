package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.AccountCreationDomainModel
import com.example.rmflix.domain.model.NewAccountDomainModel
import com.example.rmflix.domain.model.RegistrationFieldDomainModel
import com.example.rmflix.domain.model.RegistrationInputDomainModel
import com.example.rmflix.domain.model.RegistrationResultDomainModel
import com.example.rmflix.domain.repository.AccountRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RegisterAccountTest {
    private val saved = mutableListOf<NewAccountDomainModel>()
    private val register = RegisterAccountImpl(object : AccountRepository {
        override suspend fun createAccount(account: NewAccountDomainModel): AccountCreationDomainModel {
            saved += account
            return AccountCreationDomainModel.Saved
        }
    })

    @Test
    fun reportsAllFieldErrorsAndDoesNotSave() = runBlocking {
        val result = register(RegistrationInputDomainModel(" ", "", "2147483648", "bad@", "        "))
        assertEquals(
            RegistrationResultDomainModel.Invalid(RegistrationFieldDomainModel.entries.toSet()),
            result
        )
        assertTrue(saved.isEmpty())
    }

    @Test
    fun rejectsInvalidAgesEmailsAndPasswords() = runBlocking {
        for (age in listOf("", "0", "-1", "1.5", "+2", "1000", "0001", "2147483648")) {
            assertInvalid(RegistrationFieldDomainModel.Age, input(age = age))
        }
        for (email in listOf("", "missing-at.test", "demo@", "demo@bad", "demo..x@example.test")) {
            assertInvalid(RegistrationFieldDomainModel.Email, input(email = email))
        }
        for (password in listOf("", "        ", "short")) {
            assertInvalid(RegistrationFieldDomainModel.Password, input(password = password))
        }
        assertTrue(saved.isEmpty())
    }

    @Test
    fun trimsProfileFieldsAndPreservesPasswordExactly() = runBlocking {
        assertEquals(
            RegistrationResultDomainModel.Finished(AccountCreationDomainModel.Saved),
            register(input())
        )
        val account = saved.single()
        assertEquals("Jamie", account.name)
        assertEquals("Taylor", account.surname)
        assertEquals(24, account.age)
        assertEquals("Dummy@example.test", account.email)
        assertEquals("  test-pass  ", account.password)
    }

    @Test
    fun countsUnicodeCodePointsAndPreservesPasswordWhitespace() = runBlocking {
        val emoji = "\uD83D\uDE42"
        assertInvalid(RegistrationFieldDomainModel.Password, input(password = emoji.repeat(4)))
        assertInvalid(RegistrationFieldDomainModel.Password, input(password = "1234567"))
        assertTrue(saved.isEmpty())

        val passwords = listOf(emoji.repeat(8), " " + emoji.repeat(6) + " ")
        for (password in passwords) {
            assertEquals(
                RegistrationResultDomainModel.Finished(AccountCreationDomainModel.Saved),
                register(input(password = password))
            )
        }
        assertEquals(passwords, saved.map { it.password })
    }

    private suspend fun assertInvalid(field: RegistrationFieldDomainModel, input: RegistrationInputDomainModel) {
        assertEquals(RegistrationResultDomainModel.Invalid(setOf(field)), register(input))
    }

    @Test
    fun enforcesTheDomainLabelLengthLimit() = runBlocking {
        val maxLabel = "a".repeat(63)
        assertInvalid(RegistrationFieldDomainModel.Email, input(email = "demo@${maxLabel}a.test"))
        val validEmail = "demo@sub.$maxLabel.test"
        assertEquals(
            RegistrationResultDomainModel.Finished(AccountCreationDomainModel.Saved),
            register(input(email = " $validEmail "))
        )
        assertEquals(validEmail, saved.single().email)
    }

    private fun input(age: String = "24", email: String = " Dummy@example.test ", password: String = "  test-pass  ") =
        RegistrationInputDomainModel(" Jamie ", " Taylor ", age, email, password)
}
