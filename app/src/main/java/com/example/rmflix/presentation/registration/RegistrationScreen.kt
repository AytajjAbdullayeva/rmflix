package com.example.rmflix.presentation.registration

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.rmflix.presentation.theme.RMflixTheme

@Composable
internal fun RegistrationScreen(
    onOpenLogin: () -> Unit,
    viewModel: RegistrationViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val navigate by rememberUpdatedState(onOpenLogin)
    val focusManager = LocalFocusManager.current

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    RegistrationEffect.OpenLogin -> {
                        focusManager.clearFocus(force = true)
                        navigate()
                    }
                }
            }
        }
    }

    RegistrationContent(state = state, onAction = viewModel::onAction)
}

@Composable
internal fun RegistrationContent(state: RegistrationState, onAction: (RegistrationAction) -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Registration", style = MaterialTheme.typography.headlineMedium)
            RegistrationInput(RegistrationField.Name, state.name, state, onAction)
            RegistrationInput(RegistrationField.Surname, state.surname, state, onAction)
            RegistrationInput(RegistrationField.Age, state.age, state, onAction, KeyboardType.Number)
            RegistrationInput(RegistrationField.Email, state.email, state, onAction, KeyboardType.Email)
            RegistrationInput(
                RegistrationField.Password, state.password, state, onAction, KeyboardType.Password
            )
            state.saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { onAction(RegistrationAction.Submit) },
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isSubmitting) "Saving…" else "Register")
            }
            if (state.accountAlreadyExists) {
                TextButton(
                    onClick = { onAction(RegistrationAction.OpenLogin) },
                    modifier = Modifier.fillMaxWidth().testTag("registration-open-login")
                ) {
                    Text("Log in")
                }
            }
        }
    }
}

@Composable
private fun RegistrationInput(
    field: RegistrationField,
    value: String,
    state: RegistrationState,
    onAction: (RegistrationAction) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val error = state.fieldErrors[field]
    val isPassword = field == RegistrationField.Password
    OutlinedTextField(
        value = value,
        onValueChange = { onAction(RegistrationAction.Edit(field, it)) },
        label = { Text(field.name) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        enabled = state.canSubmit,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (isPassword) ImeAction.Done else ImeAction.Next
        ),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth().testTag("registration-${field.name}")
    )
}

@Preview(showBackground = true)
@Composable
private fun RegistrationPreview() {
    RMflixTheme {
        RegistrationContent(
            state = RegistrationState(name = "Jamie", surname = "Taylor", age = "24"),
            onAction = {}
        )
    }
}
