package com.example.ruteta.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ruteta.data.AuthData
import com.example.ruteta.ui.screens.LoginScreen
import com.example.ruteta.ui.screens.ProfileScreen
import com.example.ruteta.ui.screens.RegisterStep1Screen
import com.example.ruteta.ui.screens.RegisterStep2Screen
import com.example.ruteta.ui.screens.WelcomeScreen

sealed class Screen(val route: String) {
    object Welcome : Screen("welcome")
    object Login : Screen("login")
    object RegisterStep1 : Screen("register_step1")
    object RegisterStep2 : Screen("register_step2")
    object Profile : Screen("profile")
}

@Composable
fun RutetaNavGraph() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Screen.Welcome.route) {
        composable(Screen.Welcome.route) {
            WelcomeScreen(
                onNavigateToLogin = { navController.navigate(Screen.Login.route) },
                onNavigateToRegister = { navController.navigate(Screen.RegisterStep1.route) },
            )
        }
        composable(Screen.Login.route) {
            LoginScreen(
                onBack = { navController.popBackStack() },
                onLoginSuccess = { email, _ ->
                    AuthData.login(email = email)
                    navController.navigate(Screen.Profile.route) {
                        popUpTo(Screen.Welcome.route) { inclusive = true }
                    }
                },
            )
        }
        composable(Screen.RegisterStep1.route) {
            RegisterStep1Screen(
                onBack = { navController.popBackStack() },
                onNext = { email, _ ->
                    AuthData.login(email = email)
                    navController.navigate(Screen.RegisterStep2.route)
                },
            )
        }
        composable(Screen.RegisterStep2.route) {
            RegisterStep2Screen(
                onBack = { navController.popBackStack() },
                onSignUpSuccess = { username ->
                    val email = AuthData.currentUser?.email ?: "ruteta@example.com"
                    AuthData.login(email = email, username = username)
                    navController.navigate(Screen.Profile.route) {
                        popUpTo(Screen.Welcome.route) { inclusive = true }
                    }
                },
            )
        }
        composable(Screen.Profile.route) {
            ProfileScreen(
                userProfile = AuthData.currentUser,
                onLogout = {
                    AuthData.logout()
                    navController.navigate(Screen.Welcome.route) {
                        popUpTo(Screen.Welcome.route) { inclusive = true }
                    }
                },
            )
        }
    }
}
