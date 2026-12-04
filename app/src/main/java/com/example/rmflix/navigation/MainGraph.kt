package com.example.rmflix.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.rmflix.R
import com.example.rmflix.presentation.home.HomeScreen
import com.example.rmflix.presentation.profile.ProfileScreen

private enum class MainGraphRoute(val icon: Int) {
    Home(R.drawable.ic_nav_home),
    Profile(R.drawable.ic_nav_profile)
}

@Composable
fun MainGraph(onLogout: () -> Unit) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val selected = entry?.destination?.route ?: MainGraphRoute.Home.name
    var navigationLocked by remember { mutableStateOf(false) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                MainGraphRoute.entries.forEach { route ->
                    NavigationBarItem(
                        selected = selected == route.name,
                        enabled = !navigationLocked,
                        onClick = {
                            if (selected != route.name) {
                                navController.navigate(route.name) {
                                    popUpTo(MainGraphRoute.Home.name)
                                    launchSingleTop = true
                                }
                            }
                        },
                        icon = { Icon(painterResource(route.icon), contentDescription = null) },
                        label = { Text(route.name) },
                        modifier = Modifier.testTag("main-nav-${route.name}")
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = MainGraphRoute.Home.name,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable(MainGraphRoute.Home.name) {
                HomeScreen()
            }
            composable(MainGraphRoute.Profile.name) {
                ProfileScreen(onLogout = onLogout, onNavigationLocked = { navigationLocked = it })
            }
        }
    }
}
