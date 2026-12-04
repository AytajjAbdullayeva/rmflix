package com.example.rmflix.presentation.profile

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.example.rmflix.domain.model.ProfileDomainModel
import com.example.rmflix.presentation.theme.RMflixTheme
import java.io.File

@Composable
internal fun ProfileScreen(
    onLogout: () -> Unit,
    onNavigationLocked: (Boolean) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val openRegistration by rememberUpdatedState(onLogout)
    val lockNavigation by rememberUpdatedState(onNavigationLocked)
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        viewModel.onAction(ProfileAction.PhotoSelected(uri?.toString()))
    }

    DisposableEffect(viewModel, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) viewModel.onAction(ProfileAction.HidePassword)
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            viewModel.onAction(ProfileAction.HidePassword)
            lockNavigation(false)
        }
    }

    val logoutBlocksNavigation = state.removingAccount || state.removalFailed
    SideEffect { lockNavigation(logoutBlocksNavigation) }
    BackHandler(enabled = logoutBlocksNavigation) {}

    LaunchedEffect(viewModel, lifecycle, picker) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                viewModel.onAction(ProfileAction.EffectHandled)
                when (effect) {
                    ProfileEffect.OpenPhotoPicker -> picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    ProfileEffect.OpenRegistration -> openRegistration()
                }
            }
        }
    }
    ProfileContent(state, viewModel::onAction)
}

@Composable
internal fun ProfileContent(state: ProfileState, onAction: (ProfileAction) -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(24.dp).testTag("profile-content"),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val profile = state.profile
            if (profile != null) {
                Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                    val path = profile.photoPath
                    if (path == null) {
                        ProfilePhotoPlaceholder()
                    } else {
                        SubcomposeAsyncImage(
                            model = File(path),
                            contentDescription = "Profile photo",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop,
                            loading = { ProfilePhotoPlaceholder() },
                            error = { ProfilePhotoPlaceholder() },
                            success = { SubcomposeAsyncImageContent(Modifier.testTag("profile-photo-loaded")) }
                        )
                    }
                }
                TextButton(
                    onClick = { onAction(ProfileAction.PickPhoto) },
                    enabled = state.canEdit
                ) { Text("Choose photo") }
                Text("Name: ${profile.name}")
                Text("Surname: ${profile.surname}")
                Text("Age: ${profile.age}")
                Text("Email: ${profile.email}")
                Text("Password: ${if (state.passwordVisible) profile.password else "••••••••"}")
                TextButton(
                    onClick = { onAction(ProfileAction.TogglePassword) },
                    enabled = state.canEdit
                ) { Text(if (state.passwordVisible) "Hide password" else "Show password") }
            }
            if (state.busy) CircularProgressIndicator()
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (profile != null || state.removalFailed) {
                Button(
                    onClick = { onAction(ProfileAction.RequestLogout) },
                    enabled = !state.busy
                ) { Text("Log out") }
            } else if (!state.busy) {
                Button(onClick = { onAction(ProfileAction.RetryLoad) }) { Text("Retry") }
            }
        }
    }

    if (state.confirmLogout) {
        AlertDialog(
            onDismissRequest = { onAction(ProfileAction.CancelLogout) },
            title = { Text("Are you sure you want to log out?") },
            confirmButton = {
                TextButton(onClick = { onAction(ProfileAction.ConfirmLogout) }) { Text("Log out") }
            },
            dismissButton = {
                TextButton(onClick = { onAction(ProfileAction.CancelLogout) }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProfilePhotoPlaceholder() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(contentAlignment = Alignment.Center) { Text("No photo") }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfilePreview() {
    RMflixTheme {
        ProfileContent(
            ProfileState(
                profile = ProfileDomainModel("Jamie", "Taylor", 24, "dummy@example.test", "demo-pass", null),
                loading = false
            ),
            onAction = {}
        )
    }
}
