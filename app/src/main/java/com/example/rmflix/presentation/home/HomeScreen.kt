package com.example.rmflix.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.rmflix.domain.model.CharacterDomainModel
import com.example.rmflix.domain.model.CharacterFilterDomainModel
import com.example.rmflix.domain.model.CharacterOrderDomainModel
import com.example.rmflix.presentation.theme.RMflixTheme

@Composable
internal fun HomeScreen(viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    HomeEffect.ShowEndOfResults -> snackbar.showSnackbar("You’ve reached the end.")
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        HomeContent(state, viewModel::onAction)
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
internal fun HomeContent(state: HomeState, onAction: (HomeAction) -> Unit) {
    Column(Modifier.fillMaxSize().imePadding().testTag("main-home-screen")) {
        HomeControls(state, onAction)
        Box(Modifier.weight(1f)) {
            HomeResults(state, onAction)
        }
    }
}

@Composable
private fun HomeControls(state: HomeState, onAction: (HomeAction) -> Unit) {
    val focus = LocalFocusManager.current
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = state.query,
            onValueChange = { onAction(HomeAction.EditQuery(it)) },
            label = { Text("Search by name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().testTag("home-search")
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeMenu(
                label = "Status",
                selected = state.filter,
                choices = CharacterFilterDomainModel.entries,
                title = { it.name },
                onSelect = { onAction(HomeAction.SelectFilter(it)) },
                modifier = Modifier.weight(1f)
            )
            HomeMenu(
                label = "Order",
                selected = state.order,
                choices = CharacterOrderDomainModel.entries,
                title = { if (it == CharacterOrderDomainModel.AliveFirst) "Alive first" else "Dead first" },
                onSelect = { onAction(HomeAction.SelectOrder(it)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun <T> HomeMenu(
    label: String,
    selected: T,
    choices: List<T>,
    title: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label: ${title(selected)}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(title(choice)) },
                    onClick = {
                        expanded = false
                        onSelect(choice)
                    }
                )
            }
        }
    }
}

@Composable
private fun HomeResults(state: HomeState, onAction: (HomeAction) -> Unit) {
    val focus = LocalFocusManager.current
    Box(Modifier.fillMaxSize()) {
        val request = state.request
        when {
            request is HomeRequest.Loading && request.initial -> {
                CenteredHomeStatus {
                    CircularProgressIndicator(Modifier.testTag("home-initial-loading"))
                    Text("Loading characters…")
                }
            }
            request is HomeRequest.Failed && request.initial -> {
                CenteredHomeStatus { RetryPage(request, onAction) }
            }
            state.characters.isEmpty() && state.next == null && request == HomeRequest.Idle -> {
                CenteredHomeStatus { Text("No characters found.") }
            }
            else -> {
                val gridState = rememberLazyGridState()
                var detailsGridIndex by rememberSaveable { mutableIntStateOf(0) }
                var detailsGridOffset by rememberSaveable { mutableIntStateOf(0) }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 145.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize().testTag("home-character-grid"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.characters, key = { it.id }) { character ->
                        CharacterCard(character) {
                            detailsGridIndex = gridState.firstVisibleItemIndex
                            detailsGridOffset = gridState.firstVisibleItemScrollOffset
                            focus.clearFocus()
                            onAction(HomeAction.OpenCharacter(character.id))
                        }
                    }
                    if (state.next != null || request != HomeRequest.Idle) {
                        item(key = "pagination", span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                when (request) {
                                    is HomeRequest.Loading -> {
                                        CircularProgressIndicator(Modifier.testTag("home-append-loading"))
                                        Text("Loading more characters…")
                                    }
                                    is HomeRequest.Failed -> RetryPage(request, onAction)
                                    HomeRequest.Idle -> state.next?.let { cursor ->
                                        Button(onClick = { onAction(HomeAction.LoadMore(cursor)) }) {
                                            Text("Load more")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                state.selectedCharacter?.let { character ->
                    CharacterDetailsSheet(character, onDismiss = {
                        // An open sheet can outlast a change in the grid's column count.
                        gridState.requestScrollToItem(detailsGridIndex, detailsGridOffset)
                        onAction(HomeAction.DismissCharacter)
                    })
                }
            }
        }
    }
}

@Composable
private fun CharacterCard(character: CharacterDomainModel, onClick: () -> Unit) {
    val name = character.name?.takeIf { it.isNotBlank() } ?: "Unknown name"
    val status = character.status?.takeIf { it.isNotBlank() } ?: "Unknown"
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag("home-character-${character.id}")) {
        CharacterImage(character.image, contentDescription = null)
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            Text(status, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CenteredHomeStatus(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        content()
    }
}

@Composable
private fun RetryPage(failure: HomeRequest.Failed, onAction: (HomeAction) -> Unit) {
    Text(failure.message, color = MaterialTheme.colorScheme.error)
    Button(onClick = { onAction(HomeAction.Retry(failure.cursor)) }) { Text("Retry") }
}

@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    RMflixTheme {
        HomeContent(
            state = HomeState(
                characters = listOf(
                    CharacterDomainModel(1, null, "Rick Sanchez", "Alive", null, null, null, null),
                    CharacterDomainModel(2, null, "Morty Smith", "Alive", null, null, null, null)
                ),
                request = HomeRequest.Idle
            ),
            onAction = {}
        )
    }
}
