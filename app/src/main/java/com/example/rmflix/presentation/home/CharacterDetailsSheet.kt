package com.example.rmflix.presentation.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.rmflix.R
import com.example.rmflix.domain.model.CharacterDomainModel
import com.example.rmflix.presentation.theme.RMflixTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CharacterDetailsSheet(character: CharacterDomainModel, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        CharacterDetailsContent(character)
    }
}

@Composable
private fun CharacterDetailsContent(character: CharacterDomainModel) {
    val name = character.name?.takeIf { it.isNotBlank() } ?: "Unknown name"
    Column(
        Modifier.fillMaxWidth().testTag("character-details")
            .verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CharacterImage(
            url = character.image,
            contentDescription = "Portrait of $name",
            modifier = Modifier.widthIn(max = 240.dp).align(Alignment.CenterHorizontally)
        )
        Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        CharacterDetail("Status", character.status)
        CharacterDetail("Species", character.species)
        CharacterDetail("Gender", character.gender)
        CharacterDetail("Origin", character.origin)
        CharacterDetail("Last known location", character.location)
    }
}

@Composable
private fun CharacterDetail(label: String, value: String?) {
    val displayValue = value?.takeIf { it.isNotBlank() } ?: "Unknown"
    Text("$label: $displayValue", style = MaterialTheme.typography.bodyLarge)
}

@Composable
internal fun CharacterImage(url: String?, contentDescription: String?, modifier: Modifier = Modifier) {
    val fallback = painterResource(R.drawable.ic_character_image_placeholder)
    val imageModifier = modifier.fillMaxWidth().aspectRatio(1.2f)
        .background(MaterialTheme.colorScheme.surfaceVariant)
    if (url.isNullOrBlank() || LocalInspectionMode.current) {
        Image(fallback, contentDescription, imageModifier, contentScale = ContentScale.Crop)
    } else {
        AsyncImage(
            model = url,
            contentDescription = contentDescription,
            modifier = imageModifier,
            contentScale = ContentScale.Crop,
            placeholder = fallback,
            error = fallback,
            fallback = fallback
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CharacterDetailsPreview() {
    RMflixTheme {
        CharacterDetailsContent(
            CharacterDomainModel(1, null, "Rick Sanchez", "Alive", "Human", "Male", "Earth", "Citadel of Ricks")
        )
    }
}
