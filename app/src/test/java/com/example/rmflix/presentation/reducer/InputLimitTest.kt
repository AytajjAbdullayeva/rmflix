package com.example.rmflix.presentation.reducer

import com.example.rmflix.presentation.home.HomeState
import com.example.rmflix.presentation.login.LoginState
import com.example.rmflix.presentation.registration.RegistrationAction
import com.example.rmflix.presentation.registration.RegistrationField
import com.example.rmflix.presentation.registration.RegistrationState
import org.junit.Assert.assertEquals
import org.junit.Test

class InputLimitTest {
    private val limit = "a".repeat(199) + "😀"
    private val overLimit = limit + "extra"

    @Test
    fun registrationCapsTextWithoutSplittingEmojiAndKeepsThreeAgeDigits() {
        val reducer = RegistrationReducer()
        val state = RegistrationField.entries.fold(RegistrationState()) { current, field ->
            reducer.edit(current, RegistrationAction.Edit(field, overLimit))
        }

        assertEquals(listOf(limit, limit, limit, limit),
            listOf(state.name, state.surname, state.email, state.password))
        assertEquals("", state.age)
        val age = reducer.edit(state, RegistrationAction.Edit(RegistrationField.Age, "a1234"))
        assertEquals("123", age.age)
    }

    @Test
    fun loginCapsBothFieldsAndPreservesPasswordWhitespaceWithinTheLimit() {
        val reducer = LoginReducer()
        val state = reducer.editPassword(reducer.editEmail(LoginState(), overLimit), overLimit)
        val spacedPassword = " " + "a".repeat(198) + " "

        assertEquals(limit, state.email)
        assertEquals(limit, state.password)
        assertEquals(spacedPassword, reducer.editPassword(state, spacedPassword).password)
    }

    @Test
    fun homeCapsTheQueryBeforeBuildingItsRequest() {
        val state = HomeReducer().controlsChanged(HomeState(), query = overLimit)

        assertEquals(limit, state.query)
        assertEquals(limit, state.browse.firstCursor.name)
    }
}
