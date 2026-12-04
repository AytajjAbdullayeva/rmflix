package com.example.rmflix.presentation.home

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.enableSavedStateHandles
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.savedstate.SavedState
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.savedState
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.rmflix.domain.interactor.BrowseCharacters
import com.example.rmflix.domain.model.CharacterDomainModel
import com.example.rmflix.domain.model.CharacterFailureDomainModel
import com.example.rmflix.domain.model.CharacterFilterDomainModel
import com.example.rmflix.domain.model.CharacterOrderDomainModel
import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.domain.model.CharacterPageDomainModel
import com.example.rmflix.domain.model.CharacterStatusDomainModel
import com.example.rmflix.exception.CharacterPageException
import com.example.rmflix.presentation.reducer.HomeReducer
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val models = mutableListOf<HomeViewModel>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        models.forEach { it.viewModelScope.cancel() }
        dispatcher.scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    @Test
    fun detailsKeepTheActivePageRequestAndReuseLoadedCharacters() = runTest(dispatcher) {
        val fixture = Fixture()
        val model = fixture.model()
        runCurrent()
        val next = cursor(Alive, 2)
        fixture.take(cursor(Alive)).loaded(1, 2, next = next)
        runCurrent()
        val initial = model.state.value

        model.onAction(HomeAction.OpenCharacter(3))
        assertSame(initial, model.state.value)
        model.onAction(HomeAction.OpenCharacter(2))
        runCurrent()
        assertEquals(initial.copy(selectedCharacter = initial.characters[1]), model.state.value)
        assertTrue(fixture.requests.isEmpty())

        model.onAction(HomeAction.DismissCharacter)
        runCurrent()
        assertEquals(initial, model.state.value)
        assertTrue(fixture.requests.isEmpty())

        model.onAction(HomeAction.LoadMore(next))
        runCurrent()
        val append = fixture.take(next)
        val loading = model.state.value.request
        model.onAction(HomeAction.OpenCharacter(1))
        runCurrent()
        assertSame(loading, model.state.value.request)
        assertTrue(fixture.requests.isEmpty())
        assertTrue(fixture.cancelled.isEmpty())
        append.loaded(3)
        runCurrent()
        assertEquals(listOf(1, 2, 3), model.ids())
        assertEquals(1, model.state.value.selectedCharacter?.id)
        model.onAction(HomeAction.DismissCharacter)
        runCurrent()
        assertNull(model.state.value.selectedCharacter)
        assertEquals(cursor(Dead), model.state.value.next)
        assertTrue(fixture.requests.isEmpty())
    }

    @Test
    fun aliveFirstExhaustsEachGroupAndRetriesTheExactBoundaryCursor() = runTest(dispatcher) {
        val fixture = Fixture()
        val model = fixture.model()
        val aliveOne = cursor(Alive)
        val aliveTwo = cursor(Alive, 2)
        val dead = cursor(Dead)
        val unknown = cursor(Unknown)

        runCurrent()
        fixture.take(aliveOne).loaded(2, 1, 2, next = aliveTwo)
        runCurrent()
        assertEquals(listOf(2, 1), model.ids())
        assertEquals(aliveTwo, model.state.value.next)

        repeat(2) { model.onAction(HomeAction.LoadMore(aliveTwo)) }
        runCurrent()
        val append = fixture.take(aliveTwo)
        assertTrue(fixture.requests.isEmpty())
        assertEquals(listOf(2, 1), model.ids())
        assertFalse((model.state.value.request as HomeRequest.Loading).initial)
        append.loaded(1, 3)
        runCurrent()
        assertEquals(dead, model.state.value.next)
        assertEquals(listOf(2, 1, 3), model.ids())
        assertTrue(fixture.requests.isEmpty())

        model.onAction(HomeAction.LoadMore(dead))
        runCurrent()
        fixture.take(dead).failed()
        runCurrent()
        assertEquals(HomeRequest.Failed(dead, false, "The character request timed out."), model.state.value.request)
        assertEquals(listOf(2, 1, 3), model.ids())
        model.onAction(HomeAction.Retry(unknown))
        runCurrent()
        assertTrue(fixture.requests.isEmpty())

        model.onAction(HomeAction.Retry(dead))
        runCurrent()
        fixture.take(dead).loaded(3, 4)
        runCurrent()
        assertEquals(unknown, model.state.value.next)
        model.onAction(HomeAction.LoadMore(unknown))
        runCurrent()
        fixture.take(unknown).loaded(5)
        runCurrent()
        assertEquals(listOf(2, 1, 3, 4, 5), model.ids())
        assertNull(model.state.value.next)
        model.onAction(HomeAction.LoadMore(unknown))
        runCurrent()
        assertTrue(fixture.requests.isEmpty())
    }

    @Test
    fun initialRetrySkipsEmptyGroupsAndFinishesOnlyAfterAllGroupsAreEmpty() = runTest(dispatcher) {
        val fixture = Fixture()
        val model = fixture.model()
        val alive = cursor(Alive)
        runCurrent()
        fixture.take(alive).failed()
        runCurrent()
        assertEquals(HomeRequest.Failed(alive, true, "The character request timed out."), model.state.value.request)
        model.onAction(HomeAction.Retry(alive))
        runCurrent()
        fixture.take(alive).loaded()
        runCurrent()
        assertTrue(model.state.value.request is HomeRequest.Loading)
        fixture.take(cursor(Dead)).loaded()
        runCurrent()
        assertTrue(model.state.value.request is HomeRequest.Loading)
        fixture.take(cursor(Unknown)).loaded()
        runCurrent()
        assertTrue(model.ids().isEmpty())
        assertNull(model.state.value.next)
        assertEquals(HomeRequest.Idle, model.state.value.request)
    }

    @Test
    fun nameDebouncesAndIgnoresWhitespaceDuplicatesAndLateResults() = runTest(dispatcher) {
        val original = cursor(Alive)
        val rick = cursor(Alive, name = "Rick")
        val fixture = Fixture(ignoresCancellation = setOf(original, rick))
        val model = fixture.model()
        runCurrent()
        val obsolete = fixture.take(original)

        model.onAction(HomeAction.EditQuery("Ri"))
        runCurrent()
        advanceTimeBy(200)
        model.onAction(HomeAction.EditQuery(" Rick "))
        runCurrent()
        advanceTimeBy(299)
        runCurrent()
        assertTrue(fixture.requests.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        val active = fixture.take(rick)

        obsolete.loaded(999, next = cursor(Alive, 2))
        runCurrent()
        assertTrue(model.ids().isEmpty())
        assertNull(model.state.value.next)
        model.onAction(HomeAction.EditQuery("Rick"))
        advanceTimeBy(300)
        runCurrent()
        assertTrue(fixture.requests.isEmpty())

        model.onAction(HomeAction.SelectFilter(CharacterFilterDomainModel.Dead))
        runCurrent()
        val deadRick = cursor(Dead, name = "Rick")
        val current = fixture.take(deadRick)
        active.failed()
        runCurrent()
        assertEquals(deadRick, (model.state.value.request as HomeRequest.Loading).cursor)
        current.loaded(4)
        runCurrent()
        assertEquals(listOf(4), model.ids())
        assertEquals(HomeRequest.Idle, model.state.value.request)

        model.onAction(HomeAction.EditQuery("   "))
        advanceTimeBy(300)
        runCurrent()
        fixture.take(cursor(Dead)).loaded(6)
        runCurrent()
        assertEquals(listOf(6), model.ids())
    }

    @Test
    fun singleFilterKeepsThePageAndAppliesNewOrderWhenReturningToAll() = runTest(dispatcher) {
        val fixture = Fixture()
        val model = fixture.model()
        runCurrent()
        fixture.take(cursor(Alive))
        model.onAction(HomeAction.SelectFilter(CharacterFilterDomainModel.Alive))
        runCurrent()
        assertEquals(listOf(cursor(Alive)), fixture.cancelled)
        val second = cursor(Alive, 2)
        fixture.take(cursor(Alive)).loaded(1, next = second)
        runCurrent()
        model.onAction(HomeAction.LoadMore(second))
        runCurrent()
        val append = fixture.take(second)
        model.onAction(HomeAction.SelectOrder(CharacterOrderDomainModel.DeadFirst))
        runCurrent()
        assertTrue(fixture.requests.isEmpty())
        assertEquals(listOf(1), model.ids())
        assertEquals(second, (model.state.value.request as HomeRequest.Loading).cursor)
        append.loaded(2)
        runCurrent()
        assertEquals(listOf(1, 2), model.ids())
        assertNull(model.state.value.next)
        model.onAction(HomeAction.SelectFilter(CharacterFilterDomainModel.All))
        runCurrent()
        fixture.take(cursor(Dead)).loaded(3)
        runCurrent()
        assertEquals(cursor(Alive), model.state.value.next)
    }

    @Test
    fun restoredControlsDriveRickDeadFirstThenAliveAndUnknown() = runTest(dispatcher) {
        val original = Fixture()
        val originalOwner = StateOwner()
        val originalModel = original.model(originalOwner)
        originalModel.onAction(HomeAction.EditQuery(" Rick "))
        originalModel.onAction(HomeAction.SelectFilter(CharacterFilterDomainModel.Dead))
        originalModel.onAction(HomeAction.SelectOrder(CharacterOrderDomainModel.DeadFirst))
        val snapshot = originalOwner.snapshot()
        originalOwner.viewModelStore.clear()
        runCurrent()

        val restored = Fixture()
        val restoredOwner = StateOwner(snapshot)
        val model = restored.model(restoredOwner)
        runCurrent()
        assertEquals(" Rick ", model.state.value.query)
        assertEquals(CharacterFilterDomainModel.Dead, model.state.value.filter)
        assertEquals(CharacterOrderDomainModel.DeadFirst, model.state.value.order)
        val deadOne = cursor(Dead, name = "Rick")
        restored.take(deadOne).loaded(4)
        runCurrent()
        assertNull(model.state.value.next)

        model.onAction(HomeAction.SelectFilter(CharacterFilterDomainModel.All))
        val allSnapshot = restoredOwner.snapshot()
        restoredOwner.viewModelStore.clear()
        runCurrent()
        val all = Fixture()
        val allModel = all.model(StateOwner(allSnapshot))
        runCurrent()
        val deadTwo = cursor(Dead, 2, "Rick")
        all.take(deadOne).loaded(4, next = deadTwo)
        runCurrent()
        assertEquals(deadTwo, allModel.state.value.next)
        allModel.onAction(HomeAction.LoadMore(deadTwo))
        runCurrent()
        all.take(deadTwo).loaded(5)
        runCurrent()
        val alive = cursor(Alive, name = "Rick")
        allModel.onAction(HomeAction.LoadMore(alive))
        runCurrent()
        all.take(alive).loaded(1)
        runCurrent()
        val unknown = cursor(Unknown, name = "Rick")
        allModel.onAction(HomeAction.LoadMore(unknown))
        runCurrent()
        all.take(unknown).loaded(7)
        runCurrent()
        assertEquals(listOf(4, 5, 1, 7), allModel.ids())
        assertNull(allModel.state.value.next)
    }

    private inner class Fixture(private val ignoresCancellation: Set<CharacterPageCursorDomainModel> = emptySet()) {
        val requests = ArrayDeque<Pending>()
        val cancelled = mutableListOf<CharacterPageCursorDomainModel>()

        private val browse = object : BrowseCharacters {
            override suspend fun invoke(cursor: CharacterPageCursorDomainModel): CharacterPageDomainModel {
                if (cursor in ignoresCancellation) {
                    return suspendCoroutine { continuation ->
                        requests.add(Pending(cursor, continuation::resumeWith))
                    }
                }
                val reply = CompletableDeferred<CharacterPageDomainModel>()
                requests.add(Pending(cursor) { result ->
                    result.fold(reply::complete, reply::completeExceptionally)
                })
                return try {
                    reply.await()
                } finally {
                    if (!currentCoroutineContext().isActive) cancelled.add(cursor)
                }
            }
        }

        fun model(owner: StateOwner? = null): HomeViewModel {
            val model = if (owner == null) {
                HomeViewModel(browse, HomeReducer(), SavedStateHandle())
            } else {
                val factory = viewModelFactory {
                    initializer { HomeViewModel(browse, HomeReducer(), createSavedStateHandle()) }
                }
                ViewModelProvider.create(owner, factory, owner.extras)[HomeViewModel::class]
            }
            return model.also(models::add)
        }

        fun take(expected: CharacterPageCursorDomainModel): Pending = requests.removeFirst().also {
            assertEquals(expected, it.cursor)
        }
    }

    private class StateOwner(restored: SavedState? = null) : SavedStateRegistryOwner, ViewModelStoreOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this)
        override val viewModelStore = ViewModelStore()
        private val controller = SavedStateRegistryController.create(this)
        override val savedStateRegistry = controller.savedStateRegistry
        val extras = MutableCreationExtras(CreationExtras.Empty).apply {
            this[androidx.lifecycle.SAVED_STATE_REGISTRY_OWNER_KEY] = this@StateOwner
            this[androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY] = this@StateOwner
        }

        init {
            controller.performAttach()
            enableSavedStateHandles()
            controller.performRestore(restored)
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        }

        fun snapshot(): SavedState = savedState().also(controller::performSave)
    }

    private data class Pending(
        val cursor: CharacterPageCursorDomainModel,
        val reply: (Result<CharacterPageDomainModel>) -> Unit
    ) {
        fun loaded(vararg ids: Int, next: CharacterPageCursorDomainModel? = null) {
            val characters = ids.map {
                CharacterDomainModel(it, null, "Character $it", cursor.status?.name, null, null, null, null)
            }
            reply(Result.success(CharacterPageDomainModel(characters, next)))
        }

        fun failed() = reply(Result.failure(CharacterPageException(cursor, CharacterFailureDomainModel.Timeout)))
    }

    private fun HomeViewModel.ids() = state.value.characters.map { it.id }

    private companion object {
        val Alive = CharacterStatusDomainModel.Alive
        val Dead = CharacterStatusDomainModel.Dead
        val Unknown = CharacterStatusDomainModel.Unknown

        fun cursor(status: CharacterStatusDomainModel, page: Int = 1, name: String? = null) =
            CharacterPageCursorDomainModel(page, name, status)
    }
}
