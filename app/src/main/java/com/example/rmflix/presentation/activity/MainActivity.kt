package com.example.rmflix.presentation.activity

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import com.example.rmflix.domain.interactor.CheckSession
import com.example.rmflix.domain.model.SessionStatusDomainModel
import com.example.rmflix.navigation.MainGraph
import com.example.rmflix.presentation.component.SessionGate
import com.example.rmflix.presentation.theme.RMflixTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject internal lateinit var checkSession: CheckSession

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RMflixTheme {
                SessionGate(checkSession) { status ->
                    if (status == SessionStatusDomainModel.Active) {
                        MainGraph(onLogout = ::openAuthentication)
                    } else {
                        LaunchedEffect(Unit) { openAuthentication() }
                    }
                }
            }
        }
    }

    private fun openAuthentication() {
        startActivity(Intent(this, AuthenticationActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}
