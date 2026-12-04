package com.example.rmflix.presentation.home

import com.example.rmflix.domain.model.CharacterDomainModel
import com.example.rmflix.domain.model.CharacterBrowseDomainModel
import com.example.rmflix.domain.model.CharacterFilterDomainModel
import com.example.rmflix.domain.model.CharacterOrderDomainModel
import com.example.rmflix.domain.model.CharacterPageCursorDomainModel

internal data class HomeState(
    val query: String = "",
    val filter: CharacterFilterDomainModel = CharacterFilterDomainModel.All,
    val order: CharacterOrderDomainModel = CharacterOrderDomainModel.AliveFirst,
    val characters: List<CharacterDomainModel> = emptyList(),
    val next: CharacterPageCursorDomainModel? = null,
    val request: HomeRequest = HomeRequest.Loading(
        CharacterBrowseDomainModel(query, filter, order).firstCursor, initial = true
    ),
    val selectedCharacter: CharacterDomainModel? = null
) {
    val browse = CharacterBrowseDomainModel(query, filter, order)
}

internal sealed interface HomeRequest {
    data object Idle : HomeRequest
    class Loading(
        val cursor: CharacterPageCursorDomainModel,
        val initial: Boolean,
        val debounce: Boolean = false
    ) : HomeRequest
    data class Failed(
        val cursor: CharacterPageCursorDomainModel,
        val initial: Boolean,
        val message: String
    ) : HomeRequest
}

internal sealed interface HomeAction {
    data class EditQuery(val value: String) : HomeAction
    data class SelectFilter(val filter: CharacterFilterDomainModel) : HomeAction
    data class SelectOrder(val order: CharacterOrderDomainModel) : HomeAction
    data class LoadMore(val cursor: CharacterPageCursorDomainModel) : HomeAction
    data class Retry(val cursor: CharacterPageCursorDomainModel) : HomeAction
    data class OpenCharacter(val id: Int) : HomeAction
    data object DismissCharacter : HomeAction
}

internal sealed interface HomeEffect {
    data object ShowEndOfResults : HomeEffect
}
