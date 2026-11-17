package com.example.ruteta.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ruteta.data.AuthData
import com.example.ruteta.ui.screens.FeedScreen
import com.example.ruteta.ui.screens.LoginScreen
import com.example.ruteta.ui.screens.MapScreen
import com.example.ruteta.ui.screens.ProfileScreen
import com.example.ruteta.ui.screens.RegisterStep1Screen
import com.example.ruteta.ui.screens.RegisterStep2Screen
import com.example.ruteta.ui.screens.WelcomeScreen
import com.example.ruteta.ui.theme.DarkNavBarBackground
import com.example.ruteta.ui.theme.DarkPurplePrimary
import com.example.ruteta.ui.theme.LightNavBarBackground
import com.example.ruteta.ui.theme.PurplePrimary

sealed class BottomBarScreen(val route: String, val title: String, val icon: ImageVector) {
    object Feed : BottomBarScreen("feed", "Feed", Icons.Default.Timeline)
    object Mapas : BottomBarScreen("mapas", "Mapas", Icons.Default.LocationOn)
    object Grabar : BottomBarScreen("grabar", "Grabar", Icons.Default.RadioButtonChecked)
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

    val isDark = isSystemInDarkTheme()
    val navBarBackground = if (isDark) DarkNavBarBackground else LightNavBarBackground
    val activeColor = if (isDark) DarkPurplePrimary else PurplePrimary
    val inactiveColor = if (isDark) Color.White.copy(alpha = 0.6f) else Color(0xFF243324).copy(alpha = 0.7f)

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = navBarBackground,
                    contentColor = activeColor,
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
                                            .size(46.dp)
                                            .background(activeColor, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        RecordButtonIcon(modifier = Modifier.size(24.dp))
                                    }
                                } else {
                                    Icon(
                                        screen.icon,
                                        contentDescription = screen.title,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = screen.title,
                                    color = if (selected) activeColor else inactiveColor,
                                )
                            },
                            selected = selected,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = activeColor,
                                unselectedIconColor = inactiveColor,
                                selectedTextColor = activeColor,
                                unselectedTextColor = inactiveColor,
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
                        navController.navigate(BottomBarScreen.Feed.route) {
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
                        navController.navigate(BottomBarScreen.Feed.route) {
                            popUpTo("welcome") { inclusive = true }
                        }
                    },
                )
            }
            composable(BottomBarScreen.Feed.route) {
                FeedScreen()
            }
            composable(BottomBarScreen.Mapas.route) {
                MapScreen()
            }
            composable(BottomBarScreen.Grabar.route) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Pantalla Grabar")
                }
            }
            composable(BottomBarScreen.Buscar.route) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Pantalla Buscar")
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

@Composable
fun RecordButtonIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val centerOffset = Offset(size.width / 2f, size.height / 2f)
        val outerRadius = size.width * 0.38f
        val innerRadius = size.width * 0.12f

        // Anillo exterior oscuro
        drawCircle(
            color = Color(0xFF111111),
            radius = outerRadius,
            center = centerOffset,
            style = Stroke(width = 2.5.dp.toPx()),
        )

        // Punto central oscuro
        drawCircle(
            color = Color(0xFF111111),
            radius = innerRadius,
            center = centerOffset,
        )
    }
}
