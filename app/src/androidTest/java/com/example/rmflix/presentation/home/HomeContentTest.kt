package com.example.rmflix.presentation.home

import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.rmflix.domain.model.CharacterDomainModel
import com.example.rmflix.domain.model.CharacterFilterDomainModel
import com.example.rmflix.domain.model.CharacterOrderDomainModel
import com.example.rmflix.domain.model.CharacterPageCursorDomainModel
import com.example.rmflix.presentation.activity.AuthenticationActivity
import com.example.rmflix.presentation.reducer.HomeReducer
import com.example.rmflix.presentation.theme.RMflixTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeContentTest {
    @get:Rule
    val compose = createAndroidComposeRule<AuthenticationActivity>()

    private fun setHomeContent(content: @Composable () -> Unit) {
        compose.activityRule.scenario.onActivity { it.setContent(content = content) }
    }

    private fun pressBack() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    @Test
    fun gridAdaptsAndPageActionsMatchTheVisibleFooter() {
        val next = CharacterPageCursorDomainModel(page = 2)
        val populated = HomeState(
            characters = listOf(
                CharacterDomainModel(1, null, "Rick", "Alive", null, null, null, null),
                CharacterDomainModel(2, "unavailable-image", null, null, null, null, null, null)
            ),
            next = next,
            request = HomeRequest.Idle
        )
        val state = mutableStateOf(populated)
        val width = mutableStateOf(360.dp)
        val actions = mutableListOf<HomeAction>()
        setHomeContent {
            RMflixTheme {
                Box(Modifier.width(width.value)) {
                    HomeContent(state.value) { actions.add(it) }
                }
            }
        }
        val first = compose.onNodeWithTag("home-character-1")
        val second = compose.onNodeWithTag("home-character-2")
        assertEquals(first.fetchSemanticsNode().boundsInRoot.top, second.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("Unknown name").assertIsDisplayed()
        compose.onNodeWithText("Unknown").assertIsDisplayed()

        compose.runOnIdle { width.value = 235.dp }
        assertTrue(second.fetchSemanticsNode().boundsInRoot.top > first.fetchSemanticsNode().boundsInRoot.top)
        compose.runOnIdle { width.value = 360.dp }
        compose.onNodeWithText("Load more").performClick()
        compose.runOnIdle {
            assertEquals(listOf(HomeAction.LoadMore(next)), actions)
            state.value = populated.copy(request = HomeRequest.Loading(next, initial = false))
        }

        compose.onNodeWithTag("home-append-loading").assertIsDisplayed()
        first.assertIsDisplayed()
        compose.runOnIdle { state.value = populated.copy(request = HomeRequest.Failed(next, false, "Timed out.")) }
        compose.onNodeWithText("Timed out.").assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick()
        compose.runOnIdle {
            assertEquals(listOf(HomeAction.LoadMore(next), HomeAction.Retry(next)), actions)
            state.value = populated.copy(next = null)
        }
        compose.onNodeWithText("Load more").assertDoesNotExist()
        first.assertIsDisplayed()
    }

    @Test
    fun initialLoadingFailureAndEmptyAreDistinct() {
        val first = CharacterPageCursorDomainModel()
        val state = mutableStateOf(HomeState())
        setHomeContent { RMflixTheme { HomeContent(state.value, onAction = {}) } }
        compose.onNodeWithTag("home-initial-loading").assertIsDisplayed()
        compose.runOnIdle { state.value = HomeState(request = HomeRequest.Failed(first, true, "Timed out.")) }
        compose.onNodeWithText("Timed out.").assertIsDisplayed()
        compose.onNodeWithText("Retry").assertIsDisplayed()
        compose.runOnIdle { state.value = HomeState(request = HomeRequest.Idle) }
        compose.onNodeWithText("No characters found.").assertIsDisplayed()
        compose.onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun searchStatusAndOrderAreSeparateControls() {
        val state = mutableStateOf(HomeState(request = HomeRequest.Idle))
        val reducer = HomeReducer()
        setHomeContent {
            RMflixTheme {
                HomeContent(state.value) { action ->
                    state.value = when (action) {
                        is HomeAction.EditQuery -> reducer.controlsChanged(state.value, query = action.value)
                        is HomeAction.SelectFilter -> reducer.controlsChanged(state.value, filter = action.filter)
                        is HomeAction.SelectOrder -> reducer.controlsChanged(state.value, order = action.order)
                        else -> state.value
                    }
                }
            }
        }

        compose.onNodeWithTag("home-search").performTextInput("Rick")
        compose.onNodeWithText("Status: All").performClick()
        compose.onNodeWithText("Dead").performClick()
        compose.onNodeWithText("Order: Alive first").performClick()
        compose.onNodeWithText("Dead first").performClick()
        compose.onNodeWithText("Status: Dead").assertIsDisplayed()
        compose.onNodeWithText("Order: Dead first").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals("Rick", state.value.query)
            assertEquals(CharacterFilterDomainModel.Dead, state.value.filter)
            assertEquals(CharacterOrderDomainModel.DeadFirst, state.value.order)
        }
    }

    @Test
    fun backClosesDetailsAndKeepsTheScrolledFilteredGrid() {
        val first = CharacterDomainModel(17, null, "Fixture Rick", "Dead", "Human", "Male", "Earth", "Mars")
        val second = CharacterDomainModel(18, "", " ", null, "", null, " ", null)
        val state = mutableStateOf(
            HomeState(
                query = "Rick",
                filter = CharacterFilterDomainModel.Dead,
                order = CharacterOrderDomainModel.DeadFirst,
                characters = (1..16).map { first.copy(id = it, name = "Rick $it") } + listOf(first, second),
                next = CharacterPageCursorDomainModel(page = 2),
                request = HomeRequest.Idle
            )
        )
        val reducer = HomeReducer()
        val width = mutableStateOf(360.dp)
        setHomeContent {
            RMflixTheme {
                Box(Modifier.requiredWidth(width.value)) {
                    HomeContent(state.value) { action ->
                        state.value = when (action) {
                            is HomeAction.OpenCharacter -> reducer.openCharacter(state.value, action.id)
                            HomeAction.DismissCharacter -> reducer.dismissCharacter(state.value)
                            else -> error("Unexpected Home action: $action")
                        }
                    }
                }
            }
        }

        compose.onNodeWithTag("home-character-grid").performScrollToIndex(16)
        val card = compose.onNodeWithTag("home-character-17")
        val originalTop = card.fetchSemanticsNode().boundsInRoot.top
        card.assertHasClickAction().performTouchInput {
            click(Offset(center.x, height * 0.2f))
        }
        compose.onNodeWithTag("character-details").assertIsDisplayed()
        compose.onNodeWithContentDescription("Portrait of Fixture Rick").assertIsDisplayed()
        for (text in listOf(
            "Fixture Rick", "Status: Dead", "Species: Human", "Gender: Male", "Origin: Earth",
            "Last known location: Mars"
        )) {
            compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag("character-details")))
                .performScrollTo().assertIsDisplayed()
        }

        compose.runOnIdle { width.value = 900.dp }
        compose.onNodeWithTag("character-details").assertIsDisplayed()
        compose.runOnIdle { width.value = 360.dp }
        pressBack()
        compose.onNodeWithTag("character-details").assertDoesNotExist()
        assertEquals(originalTop, card.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("Status: Dead").assertIsDisplayed()
        compose.onNodeWithText("Order: Dead first").assertIsDisplayed()
        compose.onNodeWithText("Rick").assertIsDisplayed()

        compose.onNodeWithTag("home-character-18").performClick()
        compose.onNodeWithContentDescription("Portrait of Unknown name").assertIsDisplayed()
        for (text in listOf(
            "Unknown name", "Status: Unknown", "Species: Unknown", "Gender: Unknown", "Origin: Unknown",
            "Last known location: Unknown"
        )) {
            compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag("character-details")))
                .performScrollTo().assertIsDisplayed()
        }
        pressBack()
        compose.onNodeWithTag("character-details").assertDoesNotExist()
    }
}
