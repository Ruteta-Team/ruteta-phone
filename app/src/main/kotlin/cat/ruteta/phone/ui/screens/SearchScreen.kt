package cat.ruteta.phone.ui.screens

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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cat.ruteta.phone.data.routing.SavedRouteRepository
import cat.ruteta.phone.routes.RouteDetail
import cat.ruteta.phone.routes.toDetail
import cat.ruteta.phone.ui.theme.DarkCardBackground
import cat.ruteta.phone.ui.theme.DarkCardBorder
import cat.ruteta.phone.ui.theme.DarkPurplePrimary
import cat.ruteta.phone.ui.theme.LightCardBackground
import cat.ruteta.phone.ui.theme.LightCardBorder
import cat.ruteta.phone.ui.theme.PurpleDarkPill
import cat.ruteta.phone.ui.theme.PurplePrimary
import cat.ruteta.phone.ui.theme.RutetaTheme

enum class SearchTabType {
    USUARIOS,
    RUTAS
}

data class SearchUserItem(
    val id: String,
    val name: String,
    val username: String,
    val initials: String,
    val followers: String,
    val activitiesCount: Int,
    var isFollowing: Boolean = false,
)

val sampleUsers = listOf(
    SearchUserItem(
        id = "u1",
        name = "Xesc Ferrer",
        username = "@xesc_ferrer",
        initials = "XF",
        followers = "1.204",
        activitiesCount = 248,
    ),
    SearchUserItem(
        id = "u2",
        name = "Maria Coll",
        username = "@maria_coll",
        initials = "MC",
        followers = "890",
        activitiesCount = 142,
    ),
    SearchUserItem(
        id = "u3",
        name = "Alejandro Rodríguez",
        username = "@alex_rod",
        initials = "AR",
        followers = "2.410",
        activitiesCount = 310,
    ),
    SearchUserItem(
        id = "u4",
        name = "Paula López",
        username = "@paula_lopez",
        initials = "PL",
        followers = "530",
        activitiesCount = 94,
    ),
)

val sampleRoutes = listOf(
    UserRouteItem(
        id = "sr_1",
        title = "Paseo por Son Moix",
        distance = "10,4 km",
        elevation = "+180 m",
        duration = "54 min",
        difficulty = "Fácil",
    ),
    UserRouteItem(
        id = "sr_2",
        title = "Subida a la Serra de Tramuntana",
        distance = "18,2 km",
        elevation = "+740 m",
        duration = "2 h 10 min",
        difficulty = "Difícil",
    ),
    UserRouteItem(
        id = "sr_3",
        title = "Vuelta al Torrent de Pareis",
        distance = "12,0 km",
        elevation = "+450 m",
        duration = "3 h 00 min",
        difficulty = "Moderada",
    ),
)

@Composable
fun SearchScreen(
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
    onNavigateToRecord: () -> Unit = {},
) {
    val context = LocalContext.current
    val savedRepo = remember(context) { SavedRouteRepository.create(context) }
    val savedRouteDetails by savedRepo.observeAllRouteDetails().collectAsStateWithLifecycle(initialValue = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(SearchTabType.RUTAS) }
    var openedRoute by remember { mutableStateOf<UserRouteItem?>(null) }

    val filteredUsers = remember(searchQuery) {
        if (searchQuery.isBlank()) sampleUsers
        else sampleUsers.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                    it.username.contains(searchQuery, ignoreCase = true)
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
                isPublic = detail.isPublic
            )
        }
    }

    val allRoutes = remember(savedRouteItems) {
        savedRouteItems + sampleRoutes
    }

    val detailMap = remember(savedRouteDetails) {
        savedRouteDetails.associateBy { it.id }
    }

    val filteredRoutes = remember(searchQuery, allRoutes) {
        if (searchQuery.isBlank()) allRoutes
        else allRoutes.filter {
            it.title.contains(searchQuery, ignoreCase = true)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        // Cabecera Buscar
        Text(
            text = "comunitat.",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Campo de búsqueda estilo buscador moderno
        SearchBarInput(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            isDark = isDark,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Selector de Pestañas (Rutas / Usuarios)
        SearchTabsSegment(
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            isDark = isDark,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Lista de resultados filtrados
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectedTab == SearchTabType.USUARIOS) {
                if (filteredUsers.isEmpty()) {
                    item {
                        EmptySearchPlaceholder(text = "No s'han trobat els usuaris cercats.")
                    }
                } else {
                    items(filteredUsers, key = { it.id }) { user ->
                        UserSearchCard(user = user, isDark = isDark)
                    }
                }
            } else {
                if (filteredRoutes.isEmpty()) {
                    item {
                        EmptySearchPlaceholder(text = "No s'han trobat rutes.")
                    }
                } else {
                    items(filteredRoutes, key = { it.id }) { route ->
                        UserRouteCard(route = route, isDark = isDark, onClick = { openedRoute = route })
                    }
                }
            }
        }
    }

    // Pantalla de ruta por encima de la búsqueda
    openedRoute?.let { route ->
        val detail = detailMap[route.id] ?: route.toDetail()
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
}

@Composable
fun SearchBarInput(
    query: String,
    onQueryChange: (String) -> Unit,
    isDark: Boolean,
) {
    val containerBg = if (isDark) DarkCardBackground else LightCardBackground
    val borderColor = if (isDark) DarkCardBorder else LightCardBorder

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = "Cerca usuaris o rutes...",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                fontSize = 15.sp,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Buscar",
                tint = if (isDark) DarkPurplePrimary else PurplePrimary,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Limpiar",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(50.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = containerBg,
            unfocusedContainerColor = containerBg,
            focusedBorderColor = if (isDark) DarkPurplePrimary else PurplePrimary,
            unfocusedBorderColor = borderColor,
            cursorColor = if (isDark) DarkPurplePrimary else PurplePrimary,
        ),
    )
}

@Composable
fun SearchTabsSegment(
    selectedTab: SearchTabType,
    onTabSelected: (SearchTabType) -> Unit,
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
                SearchTabType.RUTAS to "Rutes",
                SearchTabType.USUARIOS to "Usuaris",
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
                            imageVector = if (tab == SearchTabType.USUARIOS) Icons.Default.Person else Icons.Default.Map,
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
fun UserSearchCard(
    user: SearchUserItem,
    isDark: Boolean,
) {
    val cardBg = if (isDark) DarkCardBackground else LightCardBackground
    val cardBorder = if (isDark) DarkCardBorder else LightCardBorder
    val activeBg = if (isDark) DarkPurplePrimary else PurpleDarkPill

    var isFollowing by remember { mutableStateOf(user.isFollowing) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(if (isDark) DarkPurplePrimary else PurplePrimary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = user.initials,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = user.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${user.username} • ${user.activitiesCount} activitats",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                onClick = { isFollowing = !isFollowing },
                shape = CircleShape,
                color = if (isFollowing) Color.Transparent else activeBg,
                border = if (isFollowing) BorderStroke(1.dp, activeBg) else null,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = "Seguir",
                        tint = if (isFollowing) activeBg else Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isFollowing) "Seguint" else "Segueix",
                        color = if (isFollowing) activeBg else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun EmptySearchPlaceholder(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
        )
    }
}

@Preview(name = "Search Screen Light Preview", showBackground = true)
@Composable
fun SearchScreenLightPreview() {
    RutetaTheme(darkTheme = false) {
        SearchScreen(isDark = false)
    }
}

@Preview(
    name = "Search Screen Dark Preview",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun SearchScreenDarkPreview() {
    RutetaTheme(darkTheme = true) {
        SearchScreen(isDark = true)
    }
}
