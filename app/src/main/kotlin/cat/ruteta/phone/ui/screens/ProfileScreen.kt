package cat.ruteta.phone.ui.screens

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cat.ruteta.phone.R
import cat.ruteta.phone.data.RutetaApi
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.data.UserProfile
import cat.ruteta.phone.data.activities.ActivityNetworkClient
import cat.ruteta.phone.data.activities.RemoteProfileActivityRepository
import cat.ruteta.phone.record.toSummary
import kotlin.math.roundToInt
import cat.ruteta.phone.data.routing.SavedRouteRepository
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.routes.toDetail
import cat.ruteta.phone.ui.components.HealthConsentDialog
import cat.ruteta.phone.ui.components.RouteMapSnippet
import cat.ruteta.phone.ui.components.PortadaRuta
import cat.ruteta.phone.data.fotos.PoiOwner
import cat.ruteta.phone.data.fotos.Portadas
import androidx.compose.runtime.collectAsState
import cat.ruteta.phone.ui.theme.DarkCardBackground
import cat.ruteta.phone.ui.theme.DarkCardBorder
import cat.ruteta.phone.ui.theme.DarkPurplePrimary
import cat.ruteta.phone.ui.theme.LightCardBackground
import cat.ruteta.phone.ui.theme.LightCardBorder
import cat.ruteta.phone.ui.theme.MapRouteDark
import cat.ruteta.phone.ui.theme.MapRouteLight
import cat.ruteta.phone.ui.theme.PurpleDarkPill
import cat.ruteta.phone.ui.theme.PurplePrimary
import cat.ruteta.phone.ui.theme.RutetaTheme
import cat.ruteta.phone.ui.util.Fmt
import cat.ruteta.phone.ui.viewmodel.ProfileActivitiesState
import cat.ruteta.phone.ui.viewmodel.ProfileActivitiesViewModel
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import cat.ruteta.phone.data.activities.RemoteActivitySummary
import cat.ruteta.phone.data.fotos.ErrorFotos
import cat.ruteta.phone.data.fotos.ProfileRepository
import cat.ruteta.phone.data.fotos.RemoteProfile
import cat.ruteta.phone.ui.components.FotoRuteta
import cat.ruteta.phone.ui.components.OpcionFoto
import cat.ruteta.phone.ui.components.SelectorFoto
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class ProfileTabType {
    ACTIVIDADES,
    RUTAS
}

data class UserRouteItem(
    val id: String,
    val title: String,
    val distance: String,
    val elevation: String,
    val duration: String,
    val difficulty: String,
    val points: List<LatLng> = emptyList(),
    val isPublic: Boolean = false,
    /** Solo las rutas propias muestran la etiqueta Pública/Privada y el menú ⋮. Por defecto no:
     *  una tarjeta a la que no se le dice que la ruta es tuya no deja publicarla ni borrarla. */
    val isMine: Boolean = false,
    val originalDetail: cat.ruteta.phone.routes.RouteDetail? = null,
)

@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    userProfile: UserProfile,
    isDark: Boolean = isSystemInDarkTheme(),
    onLogout: () -> Unit = {},
    onNavigateToRecord: () -> Unit = {},
) {
    val context = LocalContext.current
    val preview = LocalInspectionMode.current
    val activitiesViewModel = if (preview) {
        null
    } else {
        viewModel<ProfileActivitiesViewModel>(key = "profile-activities:${userProfile.handle}") {
            ProfileActivitiesViewModel(
                RemoteProfileActivityRepository(ActivityNetworkClient.create(SesionStore(context))),
            )
        }
    }
    val activityState = activitiesViewModel?.state?.collectAsStateWithLifecycle()?.value
        ?: ProfileActivitiesState.Loaded(emptyList())
    val activities = (activityState as? ProfileActivitiesState.Loaded)?.activities
    LaunchedEffect(activitiesViewModel) { activitiesViewModel?.loadActivities() }

    val savedRepo = remember(context) { SavedRouteRepository.create(context) }
    var routeLoadError by remember { mutableStateOf<String?>(null) }
    var routeLoading by remember { mutableStateOf(false) }
    var routeRefresh by remember { mutableStateOf(0) }
    LaunchedEffect(userProfile.handle, routeRefresh) {
        if (!preview) {
            routeLoading = true
            routeLoadError = null
            try {
                savedRepo.downloadRoutes()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                routeLoadError = "No s'han pogut descarregar les rutes."
            } finally {
                routeLoading = false
            }
        }
    }
    val savedRouteDetails by savedRepo.observeMyRouteDetails().collectAsStateWithLifecycle(initialValue = emptyList())

    val cardBg = if (isDark) DarkCardBackground else LightCardBackground
    val cardBorder = if (isDark) DarkCardBorder else LightCardBorder

    var selectedTab by remember { mutableStateOf(ProfileTabType.ACTIVIDADES) }
    var showMenu by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var openedRoute by remember { mutableStateOf<UserRouteItem?>(null) }
    var openedActivity by remember { mutableStateOf<RemoteActivitySummary?>(null) }

    // Perfil en la API: nombre completo y foto de perfil. Mientras llega, se muestra lo que había
    // guardado en el móvil.
    val profileRepo = remember(context) { ProfileRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var displayName by remember(userProfile) { mutableStateOf(userProfile.name) }
    var profilePhotoUrl by remember { mutableStateOf(if (preview) null else SesionStore(context).fotoPerfilUrl()) }
    var profileBusy by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf<String?>(null) }
    var showAvatarMenu by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }

    fun applyProfile(profile: RemoteProfile) {
        displayName = profile.nombreCompleto
        profilePhotoUrl = profile.fotoPerfilUrl
    }

    fun profileAction(action: suspend () -> RemoteProfile) {
        scope.launch {
            profileBusy = true
            profileError = null
            try {
                applyProfile(action())
            } catch (e: ErrorFotos) {
                profileError = e.message
            } finally {
                profileBusy = false
            }
        }
    }

    LaunchedEffect(userProfile.handle) {
        if (!preview) {
            try {
                applyProfile(profileRepo.get())
            } catch (_: ErrorFotos) {
                // Sin conexión se queda lo guardado en el móvil; no hace falta avisar.
            }
        }
    }

    // Hacer la foto de perfil con la cámara o elegirla de la galería. Se compone siempre, aunque
    // esté cerrada, porque la foto vuelve cuando la hoja ya se ha cerrado.
    SelectorFoto(
        visible = showAvatarMenu,
        titulo = "Foto de perfil",
        onCerrar = { showAvatarMenu = false },
        onFoto = { uri -> profileAction { profileRepo.uploadPhoto(uri) } },
        opcionesExtra = {
            // Solo se puede quitar la foto subida a Ruteta (su dirección es de la API); la de
            // Google es la que se muestra cuando no hay ninguna propia.
            if (profilePhotoUrl?.startsWith("/") == true) {
                OpcionFoto(
                    icono = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    texto = "Treure la foto",
                    color = MaterialTheme.colorScheme.error,
                ) {
                    showAvatarMenu = false
                    profileAction { profileRepo.deletePhoto() }
                }
            }
        },
    )

    var healthConsentGranted by remember { mutableStateOf<Boolean?>(null) }
    var showHealthConsentDialog by remember { mutableStateOf(false) }
    var showRevokeHealthDialog by remember { mutableStateOf(false) }

    LaunchedEffect(userProfile.handle) {
        if (!preview) {
            val token = SesionStore(context).tokenAcceso()
            if (token != null) {
                val res = RutetaApi().obtenerConsentimientoSalud(token)
                if (res is RutetaApi.Resultado.Correcto) {
                    healthConsentGranted = res.valor
                }
            }
        }
    }

    val savedRouteItems = remember(savedRouteDetails) {
        savedRouteDetails.map { detail ->
            UserRouteItem(
                id = detail.id,
                title = "${detail.title} (Guardada)",
                distance = detail.distance,
                elevation = detail.elevation,
                duration = detail.duration,
                difficulty = detail.difficulty,
                points = detail.points,
                isPublic = detail.isPublic,
                isMine = detail.isMine,
                originalDetail = detail,
            )
        }
    }

    val allUserRoutes = remember(savedRouteItems) {
        savedRouteItems
    }

    val profileDetailMap = remember(savedRouteDetails) {
        savedRouteDetails.associateBy { it.id }
    }

    val name = displayName
    val username = userProfile.handle
    val initials = name.split(" ")
        .asSequence()
        .mapNotNull { it.firstOrNull()?.toString() }
        .take(2)
        .joinToString("")
        .uppercase()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Cabecera Perfil
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "perfil.",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )

                    Box {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color(0xFF23272A) else PurpleDarkPill)
                                .clickable { showMenu = !showMenu },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Configuración",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Editar el nom") },
                                onClick = {
                                    showMenu = false
                                    showNameDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Dades de salut i pols")
                                        Text(
                                            text = when (healthConsentGranted) {
                                                true -> "Activat"
                                                false -> "Desactivat"
                                                null -> "Comprovant…"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (healthConsentGranted == true) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                onClick = {
                                    showMenu = false
                                    if (healthConsentGranted == true) showRevokeHealthDialog = true
                                    else showHealthConsentDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Tancar sessió",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showLogoutDialog = true
                                },
                            )
                        }
                    }
                }
            }

            // Datos del Usuario
            item {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Avatar: la foto de perfil si hay alguna y, si no, las iniciales.
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) DarkPurplePrimary else PurplePrimary)
                                    .clickable(enabled = !profileBusy) { showAvatarMenu = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = initials.ifEmpty { "EA" },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                )
                                profilePhotoUrl?.let { url ->
                                    FotoRuteta(
                                        url = url,
                                        contentDescription = "Foto de perfil",
                                        ladoMaximo = 256,
                                        mostrarError = false,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                }
                                if (profileBusy) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = username,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                            )
                        }
                    }
                    profileError?.let { message ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            // Estadísticas principales
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    StatItem(
                        label = "Activitats",
                        value = activities?.size?.let { if (it >= 500) "500+" else it.toString() }
                            ?: "—")
                    StatItem(
                        label = "Rutes",
                        value = if (routeLoading || routeLoadError != null) "—" else allUserRoutes.size.toString(),
                    )
                }
            }

        // Pestañas (Actividades / Rutas)
        item {
            ProfileTabsSegment(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it },
                isDark = isDark,
            )
        }

            // Contenido según la pestaña seleccionada
            if (selectedTab == ProfileTabType.ACTIVIDADES) {
                // Resumen de la semana
                item {
                    val today = LocalDate.now()
                    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val weekEnd = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                    val zone = ZoneId.systemDefault()
                    val weekActivities = activities?.filter { activity ->
                        val date = Instant.ofEpochMilli(activity.startedAt).atZone(zone).toLocalDate()
                        date >= weekStart && date <= weekEnd
                    }
                    val dateFormat = DateTimeFormatter.ofPattern("dd/MM")
                    val week = "${weekStart.format(dateFormat)} - ${weekEnd.format(dateFormat)}"

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, cardBorder),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Resum setmanal",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = week,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                MetricColumn(title = stringResource(R.string.metric_distance), value = weekActivities?.let { Fmt.distanceKm(it.sumOf { activity -> activity.distanceMeters }.toDouble()) } ?: "—")
                                MetricColumn(title = stringResource(R.string.metric_time), value = weekActivities?.let { Fmt.duration(it.sumOf { activity -> activity.activeDurationSeconds }) } ?: "—")
                                MetricColumn(title = stringResource(R.string.metric_elevation), value = weekActivities?.let { Fmt.elevation(it.sumOf { activity -> activity.ascentMeters }.toDouble()) } ?: "—")
                            }
                        }
                    }
                }

                when (activityState) {
                    ProfileActivitiesState.NotLoaded, ProfileActivitiesState.Loading -> item {
                        Text("Carregant les activitats…")
                    }
                    is ProfileActivitiesState.Error -> item {
                        Column {
                            Text(activityState.message)
                            TextButton(onClick = { activitiesViewModel?.loadActivities() }) {
                                Text("Tornar-ho a provar")
                            }
                        }
                    }
                    is ProfileActivitiesState.Loaded -> {
                        if (activityState.activities.isEmpty()) {
                            item { Text("Encara no tens cap activitat.") }
                        }
                        items(activityState.activities, key = { it.id }) { activity ->
                            // Misma tarjeta que en Inicio, pero sin Me gusta, comentarios ni compartir
                            FeedPostCard(
                                post = activity.toFeedPost(authorName = name, authorInitials = initials),
                                isDark = isDark,
                                onClick = { openedActivity = activity },
                                showInteractions = false,
                            )
                        }
                    }
                }
            } else {
                // Pestaña de Rutas creadas por el usuario
                if (routeLoading) item { Text("Carregant les rutes…") }
                routeLoadError?.let { message ->
                    item {
                        Column {
                            Text(message)
                            TextButton(onClick = { routeRefresh++ }) { Text("Tornar-ho a provar") }
                        }
                    }
                }
                if (!routeLoading && routeLoadError == null && allUserRoutes.isEmpty()) {
                    item { Text("Encara no tens cap ruta.") }
                }
                items(allUserRoutes, key = { it.id }) { route ->
                    UserRouteCard(route = route, isDark = isDark, onClick = { openedRoute = route })
                }
            }
        }

        // Pantalla de ruta por encima del perfil
        openedRoute?.let { route ->
            val detail = profileDetailMap[route.id] ?: route.toDetail()
            RouteDetailScreen(
                route = detail,
                onBack = { openedRoute = null },
                onNavigateToRecord = {
                    openedRoute = null
                    onNavigateToRecord()
                },
                isDark = isDark,
            )
        }

        // Resumen de la actividad en hoja inferior (slide), por encima del perfil
        openedActivity?.let { activity ->
            ProfileActivitySummarySheet(
                activity = activity,
                authorName = name,
                onDismiss = { openedActivity = null },
                isDark = isDark,
                // Tras renombrarla o borrarla se vuelve a pedir el listado, para que el perfil muestre
                // lo mismo que la API.
                onChanged = { activitiesViewModel?.loadActivities() },
                onDeleted = {
                    openedActivity = null
                    activitiesViewModel?.loadActivities()
                },
                onRepeat = {
                    openedActivity = null
                    onNavigateToRecord()
                },
            )
        }
    }

    // Cambiar el nombre completo (el nombre de usuario no se puede cambiar)
    if (showNameDialog) {
        var newName by remember { mutableStateOf(displayName) }
        val valid = newName.isNotBlank() && newName.trim().length <= 150
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text(text = "Editar el nom") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(150) },
                    label = { Text("Nom complet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = valid,
                    onClick = {
                        showNameDialog = false
                        profileAction { profileRepo.updateName(newName) }
                    },
                ) {
                    Text("Desar", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Cancel·lar", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                }
            },
        )
    }

    // Diálogo emergente de confirmación de cierre de sesión
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(text = "Tancar sessió") },
            text = { Text(text = "Segur que vols sortir de ruteta?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                ) {
                    Text("Sí, tancar sessió", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Tornar enrere", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                }
            },
        )
    }

    if (showHealthConsentDialog) {
        HealthConsentDialog(
            onAccept = {
                showHealthConsentDialog = false
                context.getSharedPreferences("ruteta_consent", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("health_consent_asked_${userProfile.handle}", true)
                    .apply()
                scope.launch {
                    val token = SesionStore(context).tokenAcceso()
                    if (token != null) {
                        val res = RutetaApi().actualizarConsentimientoSalud(token, otorgado = true)
                        if (res is RutetaApi.Resultado.Correcto) {
                            healthConsentGranted = true
                        }
                    }
                }
            },
            onDecline = {
                showHealthConsentDialog = false
            },
        )
    }

    if (showRevokeHealthDialog) {
        AlertDialog(
            onDismissRequest = { showRevokeHealthDialog = false },
            title = { Text("Retirar consentiment de salut") },
            text = {
                Text(
                    "Si retires aquest permís, s'eliminaran totes les dades de freqüència cardíaca desades fins ara al teu compte i no es guardaran en futures activitats. Aquesta acció no es pot desfer."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRevokeHealthDialog = false
                        scope.launch {
                            val token = SesionStore(context).tokenAcceso()
                            if (token != null) {
                                val res = RutetaApi().actualizarConsentimientoSalud(token, otorgado = false)
                                if (res is RutetaApi.Resultado.Correcto) {
                                    healthConsentGranted = false
                                }
                            }
                        }
                    },
                ) {
                    Text("Sí, retirar i esborrar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeHealthDialog = false }) {
                    Text("Cancel·lar")
                }
            },
        )
    }
}

@Composable
fun ProfileTabsSegment(
    selectedTab: ProfileTabType,
    onTabSelected: (ProfileTabType) -> Unit,
    isDark: Boolean,
) {
    val activeBg = if (isDark) DarkPurplePrimary else PurplePrimary
    val containerBg = if (isDark) DarkCardBackground else LightCardBackground
    val borderColor = if (isDark) DarkCardBorder else LightCardBorder

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50.dp),
        color = containerBg,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            val tabs = listOf(
                ProfileTabType.ACTIVIDADES to "Activitats",
                ProfileTabType.RUTAS to "Rutes",
            )

            tabs.forEach { (tab, title) ->
                val isSelected = selectedTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (isSelected) activeBg else Color.Transparent)
                        .clickable { onTabSelected(tab) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (tab == ProfileTabType.ACTIVIDADES) Icons.AutoMirrored.Filled.DirectionsRun else Icons.Default.Map,
                            contentDescription = title,
                            tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 15.sp,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UserRouteCard(
    route: UserRouteItem,
    isDark: Boolean,
    onClick: () -> Unit = {},
    coverPhotoUrl: String? = null,
) {
    val cardBg = if (isDark) DarkCardBackground else LightCardBackground
    val cardBorder = if (isDark) DarkCardBorder else LightCardBorder
    val routeColor = if (isDark) MapRouteDark else MapRouteLight
    val activeBg = if (isDark) DarkPurplePrimary else PurpleDarkPill
    // Foto de portada de la ruta (solo las rutas guardadas en la API, «remote_<id>», pueden tener).
    val portadas by Portadas.observe(LocalContext.current).collectAsState()
    val owner = remember(route.id) { PoiOwner.forRouteId(route.id) }
    val urlPortada = coverPhotoUrl ?: owner?.let { Portadas.urlEn(portadas, it) }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, cardBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = route.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Etiqueta de visibilidad, solo en las rutas propias.
                    if (route.isMine) {
                        Surface(
                            shape = CircleShape,
                            color = if (route.isPublic) Color(0xFF4CAF50).copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.15f),
                        ) {
                            Text(
                                text = if (route.isPublic) "Pública" else "Privada",
                                color = if (route.isPublic) Color(0xFF2E7D32) else Color.Gray,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Surface(
                        shape = CircleShape,
                        color = activeBg.copy(alpha = 0.15f),
                    ) {
                        Text(
                            text = route.difficulty,
                            color = activeBg,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    // Menú ⋮ de la ruta (publicar o hacerla privada, cambiar el nombre, borrar), solo en
                    // las rutas propias. La lista observa Room, así que los cambios se ven solos.
                    if (route.isMine) {
                        cat.ruteta.phone.ui.components.MenuRuta(
                            routeId = route.id,
                            // Sin el « (Guardada)» que el Perfil añade al título de la tarjeta.
                            title = route.title.removeSuffix(" (Guardada)"),
                            isPublic = route.isPublic,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MetricItem(title = stringResource(R.string.metric_distance), value = route.distance)
                MetricItem(title = stringResource(R.string.metric_elevation), value = route.elevation)
                MetricItem(title = stringResource(R.string.metric_estimated_time), value = route.duration)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Portada: mapa con el trazado y, deslizando, la foto de portada si se ha elegido.
            PortadaRuta(
                points = route.points,
                routeColor = routeColor,
                urlPortada = urlPortada,
                modifier = Modifier.fillMaxWidth().height(150.dp),
                sinTrazado = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Sense traçat GPS", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                color = activeBg,
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = "Veure ruta",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Veure ruta",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun MetricColumn(title: String, value: String) {
    Column {
        Text(text = title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Preview(name = "Profile Screen Light Preview", showBackground = true)
@Composable
fun ProfileScreenLightPreview() {
    RutetaTheme(darkTheme = false) {
        ProfileScreen(
            userProfile = UserProfile("Ruteta", "ruteta", "ruteta@example.com"),
            isDark = false,
        )
    }
}

@Preview(
    name = "Profile Screen Dark Preview",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun ProfileScreenDarkPreview() {
    RutetaTheme(darkTheme = true) {
        ProfileScreen(
            userProfile = UserProfile("Ruteta", "ruteta", "ruteta@example.com"),
            isDark = true,
        )
    }
}

/**
 * Muestra el resumen de una actividad del Perfil en una hoja inferior (slide),
 * incluyendo la sección de puntos de interés y opciones de renombrar/borrar.
 */
@Composable
fun ProfileActivitySummarySheet(
    activity: RemoteActivitySummary,
    authorName: String,
    onDismiss: () -> Unit,
    isDark: Boolean = isSystemInDarkTheme(),
    onChanged: (RemoteActivitySummary) -> Unit = {},
    onDeleted: () -> Unit = {},
    // Botón ▶: la actividad ya está marcada para seguirla; hay que abrir Grabar.
    onRepeat: () -> Unit = {},
) {
    val context = LocalContext.current
    val repo = remember(context) { cat.ruteta.phone.data.activities.ActivityEditRepository(context) }
    // Recorrido de la actividad (Room o API), para volver a hacerla o publicarla.
    val trackRepo = remember(context) { cat.ruteta.phone.data.activities.ActivityTrackRepository(context) }
    val db = remember(context) { cat.ruteta.phone.data.RutetaRoomDb.get(context) }
    val scope = rememberCoroutineScope()
    // «Convertir en ruta»: la ruta se guarda al momento en el móvil y se sube sola con conexión.
    val convertRepo = remember(context) { cat.ruteta.phone.data.routing.RutaConvertidaRepository(context) }
    var showConvert by remember { mutableStateOf(false) }
    var avisoConvertir by remember { mutableStateOf<String?>(null) }

    var current by remember(activity.id) { mutableStateOf(activity) }
    var showMenu by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var recordedPoints by remember(current.id) {
        mutableStateOf<List<cat.ruteta.phone.data.activities.PuntoActividad>>(emptyList())
    }
    val trackPoints = remember(recordedPoints) { recordedPoints.map { LatLng(it.latitude, it.longitude) } }
    var trackLoading by remember(current.id) { mutableStateOf(true) }
    var trackFailed by remember(current.id) { mutableStateOf(false) }
    var trackAttempt by remember(current.id) { mutableStateOf(0) }
    LaunchedEffect(current.id, trackAttempt) {
        trackLoading = true
        trackFailed = false
        try {
            recordedPoints = trackRepo.puntos(current.id)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { trackFailed = true }
        finally { trackLoading = false }
    }

    var dbHrSamples by remember(current.id) { mutableStateOf<List<Int>?>(null) }
    LaunchedEffect(current.id) {
        try {
            val samples = db.activityDao().getHeartRateSamples(current.id)
            if (samples.isNotEmpty()) {
                dbHrSamples = samples.map { it.bpm.roundToInt() }
            }
        } catch (_: Exception) {}
    }

    fun action(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            error = null
            try {
                block()
            } catch (e: ErrorFotos) {
                error = e.message
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Cualquier otro fallo (respuesta inesperada...) con un texto genérico.
                error = "No s'ha pogut completar. Torna-ho a provar."
            } finally {
                busy = false
            }
        }
    }

    val splits = remember(recordedPoints) { cat.ruteta.phone.record.activitySplits(recordedPoints) }
    val summary = remember(current, authorName, dbHrSamples, trackPoints, splits) {
        val base = current.toSummary(authorName = authorName).copy(points = trackPoints, splits = splits)
        if (dbHrSamples != null) {
            val samples = dbHrSamples!!
            base.copy(
                averageHeartRate = samples.average().roundToInt(),
                maxHeartRate = samples.maxOrNull() ?: base.maxHeartRate,
                heartRateSamples = samples,
            )
        } else {
            base
        }
    }

    // Volver a hacer la actividad en local: marca su recorrido como ruta a seguir y abre Grabar,
    // igual que «Començar» en una ruta. No sube nada a Azure y no necesita red si la actividad
    // se grabó en este móvil (puntos en Room).
    fun repetir() = action {
        val recorrido = try {
            trackRepo.puntos(current.id)
        } catch (e: ErrorFotos) {
            // No está en este móvil y no hay red para descargar el recorrido.
            if (e.codigo == "SIN_CONEXION") {
                throw ErrorFotos(0, "SIN_CONEXION", "Aquesta activitat no està guardada en aquest mòbil i cal connexió per descarregar-ne el recorregut.")
            }
            throw e
        }
        val puntos = cat.ruteta.phone.data.activities.RecorridoActividad.puntosParaSeguir(recorrido)
        if (puntos.size < 2) {
            error = "Aquesta activitat no té recorregut per tornar-la a fer."
            return@action
        }
        // Sin contexto: no se guarda en Room, así que no aparece en Perfil > Rutes.
        cat.ruteta.phone.routes.RouteSelectionManager.select(
            cat.ruteta.phone.routes.RouteDetail(
                id = "activitat_${current.id}",
                distanceMeters = current.distanceMeters.toDouble(),
                ascentMeters = current.ascentMeters.toDouble(),
                estimatedDurationSeconds = current.activeDurationSeconds,
                title = current.title,
                distance = Fmt.distanceKm(current.distanceMeters.toDouble()),
                elevation = Fmt.elevation(current.ascentMeters.toDouble()),
                duration = Fmt.duration(current.activeDurationSeconds),
                difficulty = "Moderada",
                description = "",
                points = puntos,
                elevationProfile = emptyList(),
            ),
        )
        onRepeat()
    }

    ActivitySummarySheet(
        summary = summary,
        mapLoading = trackLoading,
        mapFailed = trackFailed,
        onRetryMap = { trackAttempt++ },
        onDismiss = onDismiss,
        isDark = isDark,
        distanceAction = { RepetirActividadButton(onClick = { repetir() }, enabled = !busy) },
        headerActions = {
            Box {
                IconButton(onClick = { showMenu = true }, enabled = !busy) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Més opcions")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Convertir en ruta") },
                        onClick = {
                            showMenu = false
                            showConvert = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Canviar el nom") },
                        onClick = {
                            showMenu = false
                            showRename = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Esborrar l'activitat", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            showMenu = false
                            showDelete = true
                        },
                    )
                }
            }
        },
        extraContentAboveSplits = {
            Column {
                avisoConvertir?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                }
                if (busy) {
                    Spacer(Modifier.height(8.dp))
                    CircularProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(text = it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                }
                cat.ruteta.phone.ui.components.SeccionPuntosInteres(
                    owner = cat.ruteta.phone.data.fotos.PoiOwner.Activity(current.id),
                    posicionPorDefecto = null,
                )
            }
        },
    )

    if (showRename) {
        var newTitle by remember { mutableStateOf(current.title) }
        val valid = newTitle.isNotBlank() && newTitle.trim().length <= 100
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Canviar el nom") },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it.take(100) },
                    label = { Text("Nom de l'activitat") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = valid,
                    onClick = {
                        showRename = false
                        action {
                            val renamed = repo.rename(current.id, newTitle)
                            current = renamed
                            onChanged(renamed)
                        }
                    },
                ) { Text("Desar") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel·lar") } },
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Esborrar l'activitat") },
            text = {
                Text("S'esborraran «${current.title}», el seu recorregut, el pols i els punts d'interès amb les seves fotos. No es pot desfer.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDelete = false
                        action {
                            repo.delete(current.id)
                            onDeleted()
                        }
                    },
                ) { Text("Esborrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel·lar") } },
        )
    }

    // «Convertir en ruta»: nombre, tipo (senderismo o caminar), dificultad y si es pública. Se guarda
    // en el móvil sin necesidad de red y se sube a Azure cuando haya conexión.
    if (showConvert) {
        var routeTitle by remember { mutableStateOf(current.title.take(100)) }
        var tipo by remember { mutableStateOf(cat.ruteta.phone.data.routing.RoutingProfile.FOOT_HIKING) }
        var dificultad by remember { mutableStateOf(cat.ruteta.phone.data.routing.DificultadRuta.MODERADA) }
        // Apagado por defecto: una ruta hecha desde una actividad dice por dónde se mueve el usuario.
        var publica by remember { mutableStateOf(false) }
        val valid = routeTitle.isNotBlank() && routeTitle.trim().length <= 100
        AlertDialog(
            onDismissRequest = { showConvert = false },
            title = { Text("Convertir en ruta") },
            text = {
                Column {
                    Text("Es crearà una ruta amb el recorregut d'aquesta activitat. Es desa al mòbil i es pujarà a Ruteta quan hi hagi connexió.")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = routeTitle,
                        onValueChange = { routeTitle = it.take(100) },
                        label = { Text("Nom de la ruta") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Tipus", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        cat.ruteta.phone.data.routing.RoutingProfile.entries
                            .sortedBy { it != cat.ruteta.phone.data.routing.RoutingProfile.FOOT_HIKING }
                            .forEach { opcion ->
                                androidx.compose.material3.FilterChip(
                                    selected = tipo == opcion,
                                    onClick = { tipo = opcion },
                                    label = { Text(opcion.label) },
                                )
                            }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Dificultat", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        cat.ruteta.phone.data.routing.DificultadRuta.entries.forEach { opcion ->
                            androidx.compose.material3.FilterChip(
                                selected = dificultad == opcion,
                                onClick = { dificultad = opcion },
                                label = { Text(opcion.label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // Visibilitat: selector Pública / Privada, igual que Tipus y Dificultat. Privada por defecto.
                    Text("Visibilitat", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to "Pública", false to "Privada").forEach { (valor, texto) ->
                            androidx.compose.material3.FilterChip(
                                selected = publica == valor,
                                onClick = { publica = valor },
                                label = { Text(texto) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = valid,
                    onClick = {
                        showConvert = false
                        avisoConvertir = null
                        action {
                            val recorrido = try {
                                trackRepo.puntos(current.id)
                            } catch (e: ErrorFotos) {
                                // No está en este móvil y no hay red para descargar el recorrido.
                                if (e.codigo == "SIN_CONEXION") {
                                    throw ErrorFotos(0, "SIN_CONEXION", "Aquesta activitat no està guardada en aquest mòbil i cal connexió per descarregar-ne el recorregut.")
                                }
                                throw e
                            }
                            convertRepo.convertir(
                                titulo = routeTitle,
                                tipo = tipo,
                                dificultad = dificultad,
                                puntos = recorrido,
                                ascentMeters = current.ascentMeters.toDouble(),
                                publica = publica,
                            )
                            avisoConvertir = "Ruta creada. La trobaràs a Perfil › Rutes. Es pujarà a Ruteta quan hi hagi connexió" +
                                if (publica) " i serà pública." else " com a privada."
                        }
                    },
                ) { Text("Convertir") }
            },
            dismissButton = { TextButton(onClick = { showConvert = false }) { Text("Cancel·lar") } },
        )
    }
}

/** Actividad del Perfil con los datos que muestra la tarjeta de Inicio. */
private fun RemoteActivitySummary.toFeedPost(authorName: String, authorInitials: String): FeedPostItem =
    FeedPostItem(
        id = id,
        authorName = authorName,
        authorInitials = authorInitials,
        timeAgo = Fmt.activityDate(startedAt),
        title = title,
        distance = Fmt.distanceKm(distanceMeters.toDouble()),
        pace = Fmt.paceFor(distanceMeters.toDouble(), activeDurationSeconds),
        duration = Fmt.duration(activeDurationSeconds),
        likesCount = 0,
        commentsCount = 0,
        activityType = ActivityType.fromStored(activityType) ?: ActivityType.RUNNING,
    )