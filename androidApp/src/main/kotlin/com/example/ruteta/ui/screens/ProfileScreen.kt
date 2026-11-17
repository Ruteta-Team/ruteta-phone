package com.example.ruteta.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.ruteta.data.AuthData
import com.example.ruteta.data.UserProfile
import com.example.ruteta.ui.theme.DarkCardBackground
import com.example.ruteta.ui.theme.DarkCardBorder
import com.example.ruteta.ui.theme.DarkPurplePrimary
import com.example.ruteta.ui.theme.LightCardBackground
import com.example.ruteta.ui.theme.LightCardBorder
import com.example.ruteta.ui.theme.PurpleDarkPill
import com.example.ruteta.ui.theme.PurplePrimary
import com.example.ruteta.ui.theme.RutetaTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    userProfile: UserProfile? = AuthData.currentUser,
    isDark: Boolean = isSystemInDarkTheme(),
    onLogout: () -> Unit = {},
) {
    val cardBg = if (isDark) DarkCardBackground else LightCardBackground
    val cardBorder = if (isDark) DarkCardBorder else LightCardBorder

    var showMenu by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    // Obtenemos los datos del usuario logueado o valores por defecto elegantes
    val session = userProfile ?: AuthData.currentUser
    val name = session?.name ?: "Edu Aguiló"
    val username = session?.username ?: "@eduaguilo"
    val initials = name.split(" ")
        .asSequence()
        .mapNotNull { it.firstOrNull()?.toString() }
        .take(2)
        .joinToString("")
        .uppercase()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        // Cabecera Perfil y Botón circular de Ajustes
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Perfil",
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
                        text = { Text("Cerrar sesión", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            showMenu = false
                            showLogoutDialog = true
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Datos del Usuario (Avatar grande y tipografía clara)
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

        Spacer(modifier = Modifier.height(28.dp))

        // Estadísticas principales (Números grandes y claros)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            StatItem(label = "Actividades", value = "248")
            StatItem(label = "Seguidores", value = "1.204")
            StatItem(label = "Siguiendo", value = "312")
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Tarjeta resumen semanal limpia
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
                        text = "Esta semana",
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

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MetricColumn(title = "Distancia", value = "24,2 km")
                    MetricColumn(title = "Tiempo", value = "2 h 08 min")
                    MetricColumn(title = "Desnivel", value = "236 m")
                }
            }
        }
    }

    // Diálogo emergente de confirmación de cierre de sesión
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(text = "Cerrar sesión") },
            text = { Text(text = "¿Estás seguro de que quieres cerrar sesión?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        AuthData.logout()
                        onLogout()
                    },
                ) {
                    Text("Sí, cerrar sesión", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                }
            },
        )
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
        ProfileScreen(isDark = false)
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
        ProfileScreen(isDark = true)
    }
}
