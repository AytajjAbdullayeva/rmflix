package com.example.rmflix.presentation.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rmflix.domain.interactor.BrowseCharacters
import com.example.rmflix.domain.model.CharacterFilterDomainModel
import com.example.rmflix.domain.model.CharacterOrderDomainModel
import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.exception.CharacterPageException
import com.example.rmflix.extensions.limitInputLength
import com.example.rmflix.presentation.reducer.HomeReducer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

@HiltViewModel
internal class HomeViewModel @Inject constructor(
    private val browse: BrowseCharacters,
    private val reducer: HomeReducer,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val mutableState = MutableStateFlow(HomeState(
        query = savedState.get<String>(QUERY_KEY).orEmpty().limitInputLength(),
        filter = CharacterFilterDomainModel.entries.firstOrNull { it.name == savedState.get<String>(FILTER_KEY) }
            ?: CharacterFilterDomainModel.All,
        order = CharacterOrderDomainModel.entries.firstOrNull { it.name == savedState.get<String>(ORDER_KEY) }
            ?: CharacterOrderDomainModel.AliveFirst
    ))
    val state = mutableState.asStateFlow()
    private val mutableEffects = MutableSharedFlow<HomeEffect>(extraBufferCapacity = 1)
    val effects = mutableEffects.asSharedFlow()

    init {
        collectRequests()
    }

    fun onAction(action: HomeAction) {
        when (action) {
            is HomeAction.EditQuery -> updateControls(reducer.controlsChanged(state.value, query = action.value))
            is HomeAction.SelectFilter -> updateControls(reducer.controlsChanged(state.value, filter = action.filter))
            is HomeAction.SelectOrder -> updateControls(reducer.controlsChanged(state.value, order = action.order))
            is HomeAction.LoadMore -> loadMore(action.cursor)
            is HomeAction.Retry -> retry(action.cursor)
            is HomeAction.OpenCharacter -> mutableState.value = reducer.openCharacter(state.value, action.id)
            HomeAction.DismissCharacter -> mutableState.value = reducer.dismissCharacter(state.value)
        }
    }

    private fun updateControls(updated: HomeState) {
        savedState[QUERY_KEY] = updated.query
        savedState[FILTER_KEY] = updated.filter.name
        savedState[ORDER_KEY] = updated.order.name
        mutableState.value = updated
    }

    private fun loadMore(cursor: CharacterPageCursorDomainModel) {
        val current = state.value
        if (current.request == HomeRequest.Idle && current.next == cursor) {
            mutableState.value = reducer.loading(current, cursor, initial = false)
        }
    }

    private fun retry(cursor: CharacterPageCursorDomainModel) {
        val failed = state.value.request as? HomeRequest.Failed ?: return
        if (failed.cursor == cursor) mutableState.value = reducer.loading(state.value, cursor, failed.initial)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun collectRequests() {
        viewModelScope.launch {
            var pageJob: Job? = null
            state.map { it.request }.distinctUntilChanged()
                .transformLatest<HomeRequest, HomeRequest.Loading> { request ->
                    pageJob?.cancel()
                    if (request is HomeRequest.Loading) {
                        if (request.debounce) delay(QUERY_DEBOUNCE_MS)
                        emit(request)
                    }
                }
                .collect { request ->
                    pageJob = launch { fetch(request) }
                }
        }
    }

    private suspend fun fetch(request: HomeRequest.Loading) {
        val selection = state.value.browse
        var cursor = request.cursor
        while (state.value.request === request) {
            val page = try {
                browse(cursor)
            } catch (failure: CharacterPageException) {
                currentCoroutineContext().ensureActive()
                if (state.value.request === request) {
                    mutableState.value = reducer.failed(state.value, failure, request.initial)
                }
                return
            }
            currentCoroutineContext().ensureActive()
            if (state.value.request !== request) return
            val next = page.next ?: selection.nextGroup(cursor)
            if (page.characters.isNotEmpty() || next == null) {
                mutableState.value = reducer.loaded(state.value, page.copy(next = next))
                if (!request.initial && next == null) mutableEffects.tryEmit(HomeEffect.ShowEndOfResults)
                return
            }
            cursor = next
        }
    }

    companion object {
        const val QUERY_KEY = "home_query"
        const val FILTER_KEY = "home_filter"
        const val ORDER_KEY = "home_order"
        private const val QUERY_DEBOUNCE_MS = 300L
    }
}
