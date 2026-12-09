package cat.ruteta.phone.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.ruteta.phone.R
import cat.ruteta.phone.data.routing.SavedRouteRepository
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.routes.RouteDetail
import cat.ruteta.phone.routes.toDetail
import cat.ruteta.phone.ui.components.RouteMapSnippet
import cat.ruteta.phone.ui.components.RouteSketch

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
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.data.UserProfile
import cat.ruteta.phone.record.toSummary
import cat.ruteta.phone.routes.toDetail
import cat.ruteta.phone.data.ActivityType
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
import java.time.DayOfWeek
import java.time.LocalDate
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
)

val sampleUserActivities: List<FeedPostItem>
    get() = listOf(
    FeedPostItem(
        id = "user_act_1",
        authorName = "Edu Aguiló",
        authorInitials = "EA",
        timeAgo = Fmt.activityDate(LocalDate.now().atTime(8, 30)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
        title = "Caminata por el Paseo Marítimo",
        distance = "12,4 km",
        pace = "4:52 /km",
        duration = "1:00:32",
        likesCount = 34,
        commentsCount = 6,
        activityType = ActivityType.WALKING,
    ),
    FeedPostItem(
        id = "user_act_2",
        authorName = "Edu Aguiló",
        authorInitials = "EA",
        timeAgo = Fmt.activityDate(LocalDate.now().minusDays(2).atTime(9, 0)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
        title = "Excursión al Castell de Bellver",
        distance = "8,6 km",
        pace = "5:30 /km",
        duration = "47:18",
        likesCount = 28,
        commentsCount = 4,
        activityType = ActivityType.WALKING,
    ),
)

val sampleUserRoutes = listOf(
    UserRouteItem(
        id = "route_1",
        title = "Circuito Na Burguesa - Puig de na Bauçà",
        distance = "14,5 km",
        elevation = "+520 m",
        duration = "3 h 30 min",
        difficulty = "Moderada",
    ),
    UserRouteItem(
        id = "route_2",
        title = "Ruta de los Miradores de Valldemossa",
        distance = "9,2 km",
        elevation = "+380 m",
        duration = "2 h 15 min",
        difficulty = "Fácil",
    ),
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
    val savedRepo = remember(context) { SavedRouteRepository.create(context) }
    val savedRouteDetails by savedRepo.observeAllRouteDetails().collectAsStateWithLifecycle(initialValue = emptyList())

    val cardBg = if (isDark) DarkCardBackground else LightCardBackground
    val cardBorder = if (isDark) DarkCardBorder else LightCardBorder

    var selectedTab by remember { mutableStateOf(ProfileTabType.ACTIVIDADES) }
    var showMenu by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var openedActivity by remember { mutableStateOf<FeedPostItem?>(null) }
    var openedRoute by remember { mutableStateOf<UserRouteItem?>(null) }

    val savedRouteItems = remember(savedRouteDetails) {
        savedRouteDetails.map { detail ->
            UserRouteItem(
                id = detail.id,
                title = "${detail.title} (Guardada)",
                distance = detail.distance,
                elevation = detail.elevation,
                duration = detail.duration,
                difficulty = detail.difficulty,
                points = detail.points
            )
        }
    }

    val allUserRoutes = remember(savedRouteItems) {
        savedRouteItems + sampleUserRoutes
    }

    val profileDetailMap = remember(savedRouteDetails) {
        savedRouteDetails.associateBy { it.id }
    }

    val name = userProfile.name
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
                            text = { Text("Tancar sessió", color = MaterialTheme.colorScheme.error) },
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(if (isDark) DarkPurplePrimary else PurplePrimary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initials.ifEmpty { "EA" },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                    )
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
        }

        // Estadísticas principales
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                StatItem(label = "Activitats", value = "248")
                StatItem(label = "Seguidors", value = "1.204")
                StatItem(label = "Seguint", value = "312")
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
                            MetricColumn(title = stringResource(R.string.metric_distance), value = "24,2 km")
                            MetricColumn(title = stringResource(R.string.metric_time), value = "2 h 08 min")
                            MetricColumn(title = stringResource(R.string.metric_elevation), value = "236 m")
                        }
                    }
                }
            }

            // Lista de actividades del usuario (mismo diseño que en Feed)
            items(sampleUserActivities, key = { it.id }) { activity ->
                FeedPostCard(post = activity, isDark = isDark, onClick = { openedActivity = activity })
            }
        } else {
            // Pestaña de Rutas creadas por el usuario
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
    }

    openedActivity?.let { activity ->
        ActivitySummarySheet(
            summary = activity.toSummary(),
            onDismiss = { openedActivity = null },
            isDark = isDark,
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
) {
    val cardBg = if (isDark) DarkCardBackground else LightCardBackground
    val cardBorder = if (isDark) DarkCardBorder else LightCardBorder
    val routeColor = if (isDark) MapRouteDark else MapRouteLight
    val activeBg = if (isDark) DarkPurplePrimary else PurpleDarkPill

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

            if (route.points.isNotEmpty()) {
                RouteMapSnippet(
                    points = route.points,
                    routeColor = routeColor,
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                )
            } else {
                FeedMapSnippet(routeColor = routeColor)
            }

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
            userProfile = UserProfile("Edu Aguiló", "eduaguilo", "edu@example.com"),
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
            userProfile = UserProfile("Edu Aguiló", "eduaguilo", "edu@example.com"),
            isDark = true,
        )
    }
}
