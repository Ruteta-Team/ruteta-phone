package com.example.ruteta.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ruteta.data.AuthData
import com.example.ruteta.ui.screens.LoginScreen
import com.example.ruteta.ui.screens.MapScreen
import com.example.ruteta.ui.screens.ProfileScreen
import com.example.ruteta.ui.screens.RegisterStep1Screen
import com.example.ruteta.ui.screens.RegisterStep2Screen
import com.example.ruteta.ui.screens.WelcomeScreen

sealed class BottomBarScreen(val route: String, val title: String, val icon: ImageVector) {
    object Feed : BottomBarScreen("feed", "Feed", Icons.Default.Home)
    object Mapas : BottomBarScreen("mapas", "Mapas", Icons.Default.LocationOn)
    object Grabar : BottomBarScreen("grabar", "Grabar", Icons.Default.PlayArrow)
    object Buscar : BottomBarScreen("buscar", "Buscar", Icons.Default.Search)
    object Perfil : BottomBarScreen("profile", "Perfil", Icons.Default.Person)
}

@Composable
fun MainScaffold() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute in listOf(
        BottomBarScreen.Feed.route,
        BottomBarScreen.Mapas.route,
        BottomBarScreen.Grabar.route,
        BottomBarScreen.Buscar.route,
        BottomBarScreen.Perfil.route,
    )

    val isDark = MaterialTheme.colorScheme.background == Color(0xFF121212)
    val navBarBackground = if (isDark) Color(0xFF1C221C) else Color(0xFFEAFCEB)

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = navBarBackground,
                    contentColor = MaterialTheme.colorScheme.primary,
                    tonalElevation = 8.dp,
                ) {
                    val items = listOf(
                        BottomBarScreen.Feed,
                        BottomBarScreen.Mapas,
                        BottomBarScreen.Grabar,
                        BottomBarScreen.Buscar,
                        BottomBarScreen.Perfil,
                    )

                    items.forEach { screen ->
                        val selected = currentRoute == screen.route
                        NavigationBarItem(
                            icon = {
                                if (screen == BottomBarScreen.Grabar) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            screen.icon,
                                            contentDescription = screen.title,
                                            tint = Color.Black,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                } else {
                                    Icon(screen.icon, contentDescription = screen.title)
                                }
                            },
                            label = { Text(screen.title) },
                            selected = selected,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedTextColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                indicatorColor = Color.Transparent,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "welcome",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("welcome") {
                WelcomeScreen(
                    onNavigateToLogin = { navController.navigate("login") },
                    onNavigateToRegister = { navController.navigate("register_step1") },
                )
            }
            composable("login") {
                LoginScreen(
                    onBack = { navController.popBackStack() },
                    onLoginSuccess = { email, _ ->
                        AuthData.login(email = email)
                        navController.navigate(BottomBarScreen.Perfil.route) {
                            popUpTo("welcome") { inclusive = true }
                        }
                    },
                )
            }
            composable("register_step1") {
                RegisterStep1Screen(
                    onBack = { navController.popBackStack() },
                    onNext = { email, _ ->
                        navController.navigate("register_step2/$email")
                    },
                )
            }
            composable("register_step2/{email}") { backStackEntry ->
                val email = backStackEntry.arguments?.getString("email") ?: "edd@example.com"
                RegisterStep2Screen(
                    onBack = { navController.popBackStack() },
                    onSignUpSuccess = { username ->
                        AuthData.login(email = email, username = username)
                        navController.navigate(BottomBarScreen.Perfil.route) {
                            popUpTo("welcome") { inclusive = true }
                        }
                    },
                )
            }
            composable(BottomBarScreen.Feed.route) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Pantalla Feed", color = MaterialTheme.colorScheme.onBackground)
                }
            }
            composable(BottomBarScreen.Mapas.route) {
                MapScreen()
            }
            composable(BottomBarScreen.Grabar.route) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Pantalla Grabar", color = MaterialTheme.colorScheme.onBackground)
                }
            }
            composable(BottomBarScreen.Buscar.route) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Pantalla Buscar", color = MaterialTheme.colorScheme.onBackground)
                }
            }
            composable(BottomBarScreen.Perfil.route) {
                ProfileScreen(
                    userProfile = AuthData.currentUser,
                    onLogout = {
                        AuthData.logout()
                        navController.navigate("welcome") {
                            popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                        }
                    },
                )
            }
        }
    }
}
