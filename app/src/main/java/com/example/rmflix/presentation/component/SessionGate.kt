package com.example.rmflix.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.rmflix.domain.interactor.CheckSession
import com.example.rmflix.domain.model.SessionStatusDomainModel

@Composable
internal fun SessionGate(
    checkSession: CheckSession,
    content: @Composable (SessionStatusDomainModel) -> Unit
) {
    var attempt by remember { mutableIntStateOf(0) }
    val status by produceState<SessionStatusDomainModel?>(null, attempt) {
        value = null
        value = checkSession()
    }
    when (val current = status) {
        null, SessionStatusDomainModel.Unavailable -> Scaffold { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (current == null) {
                    CircularProgressIndicator()
                } else {
                    Text("Could not read your local account.")
                    Button(onClick = { attempt++ }) { Text("Retry") }
                }
            }
        }
        else -> content(current)
    }
}
