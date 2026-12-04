package com.example.rmflix.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.rmflix.presentation.login.LoginScreen
import com.example.rmflix.presentation.registration.RegistrationScreen

private enum class AuthenticationGraphRoute {
    Registration,
    Login
}

@Composable
fun AuthenticationGraph(startAtLogin: Boolean, onSignedIn: () -> Unit) {
    val start = if (startAtLogin) AuthenticationGraphRoute.Login else AuthenticationGraphRoute.Registration
    // A saved first-run stack belongs to the no-account state.
    val navController = key(start.name) { rememberNavController() }
    Scaffold { padding ->
        NavHost(
            navController = navController,
            startDestination = start.name,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable(AuthenticationGraphRoute.Registration.name) {
                RegistrationScreen(onOpenLogin = {
                    navController.navigate(AuthenticationGraphRoute.Login.name) {
                        popUpTo(AuthenticationGraphRoute.Registration.name) { inclusive = true }
                        launchSingleTop = true
                    }
                })
            }
            composable(AuthenticationGraphRoute.Login.name) {
                LoginScreen(
                    onSignedIn = onSignedIn,
                    onCreateAccount = {
                        navController.navigate(AuthenticationGraphRoute.Registration.name) {
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    }
}
