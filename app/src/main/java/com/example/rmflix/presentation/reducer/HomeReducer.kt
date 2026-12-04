package com.example.rmflix.presentation.reducer

import com.example.rmflix.domain.model.CharacterFilterDomainModel
import com.example.rmflix.domain.model.CharacterOrderDomainModel
import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.domain.model.CharacterPageDomainModel
import com.example.rmflix.exception.CharacterPageException
import com.example.rmflix.extensions.limitInputLength
import com.example.rmflix.presentation.home.HomeRequest
import com.example.rmflix.presentation.home.HomeState
import com.example.rmflix.presentation.mapper.toHomeMessage

internal class HomeReducer {
    fun controlsChanged(
        state: HomeState,
        query: String = state.query,
        filter: CharacterFilterDomainModel = state.filter,
        order: CharacterOrderDomainModel = state.order
    ): HomeState {
        val updated = state.copy(query = query.limitInputLength(), filter = filter, order = order)
        if (updated.browse == state.browse) return updated
        return updated.copy(
            characters = emptyList(),
            next = null,
            selectedCharacter = null,
            request = HomeRequest.Loading(
                updated.browse.firstCursor,
                initial = true,
                debounce = updated.browse.name != state.browse.name
            )
        )
    }

    fun openCharacter(state: HomeState, id: Int): HomeState {
        val character = state.characters.firstOrNull { it.id == id } ?: return state
        return state.copy(selectedCharacter = character)
    }

    fun dismissCharacter(state: HomeState) = state.copy(selectedCharacter = null)

    fun loading(state: HomeState, cursor: CharacterPageCursorDomainModel, initial: Boolean) =
        state.copy(request = HomeRequest.Loading(cursor, initial))

    fun loaded(state: HomeState, page: CharacterPageDomainModel) = state.copy(
        characters = (state.characters + page.characters).distinctBy { it.id },
        next = page.next,
        request = HomeRequest.Idle
    )

    fun failed(state: HomeState, failure: CharacterPageException, initial: Boolean) = state.copy(
        request = HomeRequest.Failed(failure.failedCursor, initial, failure.kind.toHomeMessage())
    )
}
