package com.example.ruteta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ruteta.data.location.DefaultLocationTracker
import com.example.ruteta.data.repository.DefaultAuthRepository
import com.example.ruteta.data.repository.DefaultCommunityRepository
import com.example.ruteta.data.repository.DefaultRouteRepository
import com.example.ruteta.model.GpsPoint
import com.example.ruteta.presentation.components.RouteCard
import com.example.ruteta.presentation.screens.*
import com.example.ruteta.presentation.viewmodel.*
import com.example.ruteta.ui.auth.AuthDialog
import com.example.ruteta.ui.map.LiveRouteMapView
import com.example.ruteta.ui.social.CommunityScreen
import com.example.ruteta.ui.theme.RutetaTheme

/**
 * Contenedor de dependencias de la aplicación (Manual DI para Clean Architecture).
 */
class AppContainer {
    val locationTracker by lazy { DefaultLocationTracker() }
    val routeRepository by lazy { DefaultRouteRepository() }
    val communityRepository by lazy { DefaultCommunityRepository() }
    val authRepository by lazy { DefaultAuthRepository() }

    val trackingViewModel by lazy {
        TrackingViewModel(locationTracker, authRepository, communityRepository)
    }
    val communityViewModel by lazy {
        CommunityViewModel(communityRepository)
    }
    val authViewModel by lazy {
        AuthViewModel(authRepository)
    }
    val exploreViewModel by lazy {
        ExploreViewModel(routeRepository)
    }
}

class MainActivity : ComponentActivity() {

    private val appContainer by lazy { AppContainer() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            RutetaTheme {
                RutetaApp(appContainer = appContainer)
            }
        }
    }
}

enum class AppScreen(
    val label: String,
    val icon: ImageVector
) {
    HOME("Inicio", Icons.Default.Home),
    EXPLORE("Explorar", Icons.Default.Explore),
    RECORD("Actividad", Icons.Default.PlayArrow),
    COMMUNITY("Comunidad", Icons.Default.People),
    PROFILE("Perfil", Icons.Default.Person)
}

@Composable
fun RutetaApp(
    appContainer: AppContainer = remember { AppContainer() },
    skipSplash: Boolean = false
) {
    var isSplashActive by remember { mutableStateOf(!skipSplash) }

    if (isSplashActive) {
        SplashScreen(
            onTimeout = { isSplashActive = false }
        )
    } else {
        var currentScreen by remember { mutableStateOf(AppScreen.HOME) }

        // Estados reactivos observados mediante StateFlow y Lifecycle
        val trackingState by appContainer.trackingViewModel.uiState.collectAsStateWithLifecycle()
        val communityState by appContainer.communityViewModel.uiState.collectAsStateWithLifecycle()
        val authState by appContainer.authViewModel.uiState.collectAsStateWithLifecycle()
        val exploreState by appContainer.exploreViewModel.uiState.collectAsStateWithLifecycle()

        Scaffold(
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    AppScreen.entries.forEach { screen ->
                        NavigationBarItem(
                            selected = currentScreen == screen,
                            onClick = { currentScreen = screen },
                            icon = {
                                Icon(
                                    imageVector = screen.icon,
                                    contentDescription = screen.label
                                )
                            },
                            label = { Text(screen.label) }
                        )
                    }
                }
            }
        ) { padding ->

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                when (currentScreen) {
                    AppScreen.HOME -> HomeScreen(
                        currentUser = authState.currentUser,
                        followedUsers = communityState.users.filter { it.isFollowing },
                        recommendedRoutes = exploreState.routes,
                        onExplore = { currentScreen = AppScreen.EXPLORE },
                        onStartActivity = {
                            appContainer.trackingViewModel.startTracking()
                            currentScreen = AppScreen.RECORD
                        },
                        onOpenCommunity = { currentScreen = AppScreen.COMMUNITY }
                    )

                    AppScreen.EXPLORE -> ExploreScreen(
                        searchQuery = exploreState.searchQuery,
                        onSearchChange = appContainer.exploreViewModel::onSearchQueryChanged,
                        selectedFilter = exploreState.selectedFilter,
                        onFilterChange = appContainer.exploreViewModel::onFilterSelected,
                        routes = exploreState.routes
                    )

                    AppScreen.RECORD -> RecordScreen(
                        state = trackingState,
                        onStartTracking = appContainer.trackingViewModel::startTracking,
                        onStopTracking = appContainer.trackingViewModel::stopTracking,
                        onToggleSimulation = appContainer.trackingViewModel::toggleSimulation,
                        onDismissSaveDialog = appContainer.trackingViewModel::dismissSaveDialog,
                        onConfirmSaveActivity = { title ->
                            appContainer.trackingViewModel.confirmSaveActivity(title, authState.currentUser)
                        }
                    )

                    AppScreen.COMMUNITY -> CommunityScreen(
                        users = communityState.filteredUsers,
                        posts = communityState.posts,
                        onToggleFollow = appContainer.communityViewModel::onToggleFollow,
                        onToggleLike = appContainer.communityViewModel::onToggleLike
                    )

                    AppScreen.PROFILE -> ProfileScreen(
                        currentUser = authState.currentUser,
                        recordedActivities = authState.recordedActivities,
                        savedRoutes = exploreState.routes,
                        onOpenAuth = { appContainer.authViewModel.openAuthDialog() },
                        onLogout = appContainer.authViewModel::logout
                    )
                }
            }
        }

        // Diálogo modal de Autenticación gestionado por AuthViewModel
        if (authState.isAuthDialogOpen) {
            AuthDialog(
                onDismiss = appContainer.authViewModel::closeAuthDialog,
                onLoginSuccess = { user ->
                    appContainer.authViewModel.login(user.username + "@ruteta.com", user.name)
                }
            )
        }
    }
}

// -------------------------------------------------------------------------
// VISTAS PREVIAS (PREVIEWS)
// -------------------------------------------------------------------------

@Preview(name = "1. Splash Inicial", showBackground = true, showSystemUi = true)
@Composable
fun SplashScreenPreview() {
    RutetaTheme {
        SplashScreen()
    }
}

@Preview(name = "2. Pantalla de Carga", showBackground = true, showSystemUi = true)
@Composable
fun LoadingScreenPreview() {
    RutetaTheme {
        LoadingScreen(
            message = "Cargando rutas recomendadas...",
            subtitle = "Sincronizando información GPS"
        )
    }
}

@Preview(name = "3. Aplicación Principal", showBackground = true, showSystemUi = true)
@Composable
fun RutetaAppPreview() {
    RutetaTheme {
        RutetaApp(skipSplash = true)
    }
}

@Preview(name = "4. Mapa y GPS en Tiempo Real", showBackground = true, showSystemUi = true)
@Composable
fun LiveMapPreview() {
    RutetaTheme {
        val testPoints = listOf(
            GpsPoint(39.7820, 2.7950, 520.0),
            GpsPoint(39.7830, 2.7965, 545.0),
            GpsPoint(39.7845, 2.7980, 580.0),
            GpsPoint(39.7860, 2.7970, 610.0),
            GpsPoint(39.7875, 2.7990, 650.0)
        )
        LiveRouteMapView(
            points = testPoints,
            isTracking = true,
            currentAltitude = 650.0,
            modifier = Modifier
                .fillMaxWidth()
                .height(350.dp)
        )
    }
}

@Preview(name = "5. Tarjeta de Ruta", showBackground = true)
@Composable
fun RouteCardPreview() {
    RutetaTheme {
        RouteCard(route = DefaultRouteRepository.sampleRoutes.first())
    }
}
