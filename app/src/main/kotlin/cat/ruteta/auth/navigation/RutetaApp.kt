package cat.ruteta.auth.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import cat.ruteta.auth.ui.components.ErrorBanner
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import cat.ruteta.auth.auth.AuthEvent
import cat.ruteta.auth.auth.AuthViewModel
import cat.ruteta.auth.ui.screens.ProfileScreen
import cat.ruteta.auth.ui.screens.RegisterUsernameScreen
import cat.ruteta.auth.ui.screens.WelcomeScreen

private object Routes {
    const val WELCOME = "welcome"
    const val REGISTER_USERNAME = "register_username"
    const val PROFILE = "profile"
}

@Composable
fun RutetaApp(authViewModel: AuthViewModel = viewModel()) {
    // Pantalla inicial: el perfil si ya hay sesión guardada; si no, la bienvenida.
    val startDestination by produceState<String?>(initialValue = null) {
        value = if (authViewModel.restoreSession()) Routes.PROFILE else Routes.WELCOME
    }
    val start = startDestination

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        if (start == null) {
            // Un instante mientras se lee la sesión guardada
            Box(modifier = Modifier.fillMaxSize())
        } else {
            AppNavHost(
                authViewModel = authViewModel,
                startDestination = start,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun AppNavHost(
    authViewModel: AuthViewModel,
    startDestination: String,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    // Dentro de setContent esto es la Activity, que es lo que necesita CredentialManager.
    val context = LocalContext.current

    // Navegación disparada por el ViewModel (login correcto, registro correcto, etc.)
    LaunchedEffect(navController) {
        authViewModel.events.collect { event ->
            when (event) {
                AuthEvent.GoToUsername -> navController.navigate(Routes.REGISTER_USERNAME)
                AuthEvent.GoToProfile -> navController.navigateClearingBackStack(Routes.PROFILE)
            }
        }
    }

    Box(modifier = modifier) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
        ) {
            composable(Routes.WELCOME) {
                WelcomeScreen(
                    isLoading = uiState.isLoading,
                    onLogin = { authViewModel.login(context) },
                    onRegister = { authViewModel.register(context) },
                )
            }

            composable(Routes.REGISTER_USERNAME) {
                val account = uiState.pendingAccount
                if (account == null) {
                    // Sin cuenta de Google pendiente (p. ej. el proceso se reinició): volver a empezar.
                    LaunchedEffect(Unit) { navController.navigateClearingBackStack(Routes.WELCOME) }
                } else {
                    RegisterUsernameScreen(
                        account = account,
                        isLoading = uiState.isLoading,
                        onBack = { navController.popBackStack() },
                        onSignUp = { username -> authViewModel.completeRegistration(username) },
                    )
                }
            }

            composable(Routes.PROFILE) {
                // Guardamos el último usuario para que, al cerrar sesión, la pantalla no se quede
                // en blanco durante la animación de salida.
                var shownUser by remember { mutableStateOf(currentUser) }
                LaunchedEffect(currentUser) { currentUser?.let { shownUser = it } }

                shownUser?.let { user ->
                    ProfileScreen(
                        user = user,
                        onLogout = {
                            authViewModel.logout()
                            navController.navigateClearingBackStack(Routes.WELCOME)
                        },
                    )
                }
            }
        }

        // Aviso de error que baja desde arriba (inicio de sesión, registro, nombre de usuario...)
        ErrorBanner(
            message = uiState.error,
            onDismiss = authViewModel::clearError,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

/** Navega a [route] vaciando toda la pila, para que "atrás" no devuelva a pantallas de login. */
private fun NavHostController.navigateClearingBackStack(route: String) {
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
