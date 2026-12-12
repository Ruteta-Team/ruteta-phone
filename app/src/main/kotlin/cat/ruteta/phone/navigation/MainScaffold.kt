package cat.ruteta.phone.navigation

import android.Manifest
import android.os.Build
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import cat.ruteta.phone.auth.AuthEvent
import cat.ruteta.phone.auth.AuthViewModel
import cat.ruteta.phone.data.RutetaApi
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.record.RecordingManager
import cat.ruteta.phone.recording.ActivityRecorder
import cat.ruteta.phone.ui.components.HealthConsentDialog
import cat.ruteta.phone.ui.screens.FeedScreen
import cat.ruteta.phone.ui.screens.MapScreen
import cat.ruteta.phone.ui.screens.ProfileScreen
import cat.ruteta.phone.ui.screens.RecordScreen
import cat.ruteta.phone.ui.screens.RegisterUsernameScreen
import cat.ruteta.phone.ui.screens.SearchScreen
import cat.ruteta.phone.ui.screens.WelcomeScreen
import cat.ruteta.phone.ui.theme.DarkNavBarBackground
import cat.ruteta.phone.ui.theme.DarkPurplePrimary
import cat.ruteta.phone.ui.theme.LightNavBarBackground
import cat.ruteta.phone.ui.theme.PurplePrimary
import kotlinx.coroutines.launch

sealed class BottomBarScreen(val route: String, val title: String, val icon: ImageVector) {
    object Feed : BottomBarScreen("feed", "Inici", Icons.Default.Timeline)
    object Mapas : BottomBarScreen("mapas", "Mapa", Icons.Default.LocationOn)
    object Grabar : BottomBarScreen("grabar", "Activitat nova", Icons.Default.RadioButtonChecked)
    object Buscar : BottomBarScreen("buscar", "Biblioteca", Icons.Default.Search)
    object Perfil : BottomBarScreen("profile", "Perfil", Icons.Default.Person)
}

private fun hasPermission(context: android.content.Context, permission: String): Boolean =
    androidx.core.content.ContextCompat.checkSelfPermission(context, permission) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

@Composable
fun MainScaffold(authViewModel: AuthViewModel = viewModel()) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val context = LocalContext.current
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    val startDestination by produceState<String?>(initialValue = null) {
        value = if (authViewModel.restoreSession()) BottomBarScreen.Feed.route else "welcome"
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val consentPrefs = remember { context.getSharedPreferences("ruteta_consent", Context.MODE_PRIVATE) }
    var showHealthConsent by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(currentUser?.handle) {
        val userKey = currentUser?.handle ?: return@LaunchedEffect
        val askedKey = "health_consent_asked_$userKey"
        if (!consentPrefs.getBoolean(askedKey, false)) {
            val token = SesionStore(context).tokenAcceso()
            if (token != null) {
                when (val res = RutetaApi().obtenerConsentimientoSalud(token)) {
                    is RutetaApi.Resultado.Correcto -> {
                        if (res.valor) {
                            consentPrefs.edit().putBoolean(askedKey, true).apply()
                        } else {
                            showHealthConsent = true
                        }
                    }
                    is RutetaApi.Resultado.Error -> {
                        showHealthConsent = true
                    }
                }
            }
        }
    }

    if (showHealthConsent) {
        val userKey = currentUser?.handle
        HealthConsentDialog(
            onAccept = {
                showHealthConsent = false
                if (userKey != null) {
                    consentPrefs.edit().putBoolean("health_consent_asked_$userKey", true).apply()
                }
                scope.launch {
                    val token = SesionStore(context).tokenAcceso()
                    if (token != null) {
                        RutetaApi().actualizarConsentimientoSalud(token, otorgado = true)
                    }
                }
            },
            onDecline = {
                showHealthConsent = false
                if (userKey != null) {
                    consentPrefs.edit().putBoolean("health_consent_asked_$userKey", true).apply()
                }
                scope.launch {
                    val token = SesionStore(context).tokenAcceso()
                    if (token != null) {
                        RutetaApi().actualizarConsentimientoSalud(token, otorgado = false)
                    }
                }
            },
        )
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let { message ->
            snackbarHostState.showSnackbar(message)
            authViewModel.clearError()
        }
    }

    LaunchedEffect(authViewModel) {
        authViewModel.events.collect { event ->
            when (event) {
                AuthEvent.GoToUsername -> navController.navigate("register_username")
                AuthEvent.GoToProfile -> navController.navigate(BottomBarScreen.Feed.route) {
                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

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
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.wrapContentWidth(Alignment.CenterHorizontally, unbounded = true),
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
        if (startDestination == null) {
            Box(modifier = Modifier.padding(innerPadding))
        } else {
            NavHost(
                navController = navController,
                startDestination = startDestination!!,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable("welcome") {
                    WelcomeScreen(
                        onNavigateToLogin = { authViewModel.login(context) },
                        onNavigateToRegister = { authViewModel.register(context) },
                    )
                }
                composable("register_username") {
                    val account = uiState.pendingAccount
                    if (account == null) {
                        LaunchedEffect(Unit) {
                            navController.navigate("welcome") {
                                popUpTo("register_username") { inclusive = true }
                            }
                        }
                    } else {
                        RegisterUsernameScreen(
                            account = account,
                            isLoading = uiState.isLoading,
                            onBack = { navController.popBackStack() },
                            onSignUp = authViewModel::completeRegistration,
                        )
                    }
                }
                composable(BottomBarScreen.Feed.route) {
                    FeedScreen()
                }
                composable(BottomBarScreen.Mapas.route) {
                    MapScreen(showMarkedRoute = false)
                }
                composable(BottomBarScreen.Grabar.route) {
                    var pendingType by rememberSaveable { mutableStateOf<String?>(null) }
                    val permissionLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestMultiplePermissions()
                    ) {
                        if (hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)) {
                            ActivityRecorder.start(context, pendingType)
                        } else {
                            Toast.makeText(
                                context,
                                "Per registrar una activitat es necessita el permís d'ubicació precisa.",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                    val startWithPermissions = { type: String? ->
                        pendingType = type
                        val needed = buildList {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        if (needed.all { hasPermission(context, it) }) {
                            ActivityRecorder.start(context, type)
                        } else {
                            permissionLauncher.launch(needed.toTypedArray())
                        }
                    }
                    RecordScreen(
                        onStartRecording = { type -> startWithPermissions(type.name) },
                        onPause = { ActivityRecorder.pause(context) },
                        onResume = { startWithPermissions(null) },
                        onFinish = { RecordingManager.finish(context) },
                        onSave = { RecordingManager.save(context) },
                        onDiscard = { RecordingManager.discard(context) },
                    )
                }
                composable(BottomBarScreen.Buscar.route) {
                    SearchScreen(
                        onNavigateToRecord = {
                            navController.navigate(BottomBarScreen.Grabar.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
                composable(BottomBarScreen.Perfil.route) {
                    currentUser?.let { user ->
                        ProfileScreen(
                            userProfile = user,
                            onLogout = {
                                authViewModel.logout()
                                navController.navigate("welcome") {
                                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                                }
                            },
                            onNavigateToRecord = {
                                navController.navigate(BottomBarScreen.Grabar.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    }
                }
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

        drawCircle(
            color = Color(0xFF111111),
            radius = outerRadius,
            center = centerOffset,
            style = Stroke(width = 2.5.dp.toPx()),
        )

        drawCircle(
            color = Color(0xFF111111),
            radius = innerRadius,
            center = centerOffset,
        )
    }
}