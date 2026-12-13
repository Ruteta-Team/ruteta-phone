package cat.ruteta.phone.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.ui.components.PortadaRuta
import cat.ruteta.phone.ui.components.RunnerIcon
import cat.ruteta.phone.ui.components.WalkerIcon
import cat.ruteta.phone.ui.components.CyclistIcon
import cat.ruteta.phone.ui.theme.DarkCardBackground
import cat.ruteta.phone.ui.theme.DarkCardBorder
import cat.ruteta.phone.ui.theme.DarkPurplePrimary
import cat.ruteta.phone.ui.theme.LightCardBackground
import cat.ruteta.phone.ui.theme.LightCardBorder
import cat.ruteta.phone.ui.theme.MapRouteDark
import cat.ruteta.phone.ui.theme.MapRouteLight
import cat.ruteta.phone.ui.theme.PurpleDarkPill
import cat.ruteta.phone.ui.theme.PurplePrimary

// Tarjeta de una actividad del Perfil.
@Composable
fun FeedPostCard(
    post: FeedPostItem,
    isDark: Boolean,
    onClick: () -> Unit = {},
    // En el Perfil no hay Me gusta, comentarios ni compartir
    showInteractions: Boolean = true,
) {
    val cardBg = if (isDark) DarkCardBackground else LightCardBackground
    val cardBorder = if (isDark) DarkCardBorder else LightCardBorder
    val pillBg = if (isDark) DarkPurplePrimary else PurpleDarkPill
    val routeColor = if (isDark) MapRouteDark else MapRouteLight

    val context = androidx.compose.ui.platform.LocalContext.current
    val preview = androidx.compose.ui.platform.LocalInspectionMode.current
    val tracks = remember(context) { cat.ruteta.phone.data.activities.ActivityTrackRepository(context.applicationContext) }
    val covers by cat.ruteta.phone.data.fotos.Portadas.observe(context).collectAsState()
    val cover = cat.ruteta.phone.data.fotos.Portadas.urlEn(covers, cat.ruteta.phone.data.fotos.PoiOwner.Activity(post.id))
    var points by remember(post.id) { mutableStateOf<List<cat.ruteta.phone.routes.LatLng>>(emptyList()) }
    var loading by remember(post.id) { mutableStateOf(!preview) }
    var failed by remember(post.id) { mutableStateOf(false) }
    var attempt by remember(post.id) { mutableIntStateOf(0) }
    LaunchedEffect(post.id, attempt) {
        if (preview) return@LaunchedEffect
        loading = true
        failed = false
        try {
            points = tracks.puntos(post.id).map { cat.ruteta.phone.routes.LatLng(it.latitude, it.longitude) }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { failed = true }
        finally { loading = false }
    }

    var isLiked by remember { mutableStateOf(false) }
    var likesCount by remember { mutableIntStateOf(post.likesCount) }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, cardBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Fila de información del usuario e icono de actividad
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Avatar de usuario con iniciales
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (isDark) DarkPurplePrimary else PurplePrimary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = post.authorInitials,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = post.authorName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = post.timeAgo,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        )
                    }
                }

                // Icono tipo de actividad
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(pillBg),
                    contentAlignment = Alignment.Center,
                ) {
                    if (post.activityType == ActivityType.WALKING) {
                        WalkerIcon(tint = Color.White, modifier = Modifier.size(22.dp))
                    } else if (post.activityType == ActivityType.RUNNING) {
                        RunnerIcon(tint = Color.White, modifier = Modifier.size(22.dp))
                    } else {
                        CyclistIcon(tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Título de la actividad
            Text(
                text = post.title,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Métricas (Distancia, Ritmo, Tiempo)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MetricItem(title = "Distància", value = post.distance)
                MetricItem(title = "Ritme", value = post.pace)
                MetricItem(title = "Temps", value = post.duration)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Real activity track and optional cover; no route-detail navigation overlay.
            PortadaRuta(
                points = points,
                routeColor = routeColor,
                urlPortada = cover,
                modifier = Modifier.fillMaxWidth().height(150.dp),
                shape = RoundedCornerShape(16.dp),
                sinTrazado = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        when {
                            loading -> androidx.compose.material3.CircularProgressIndicator()
                            failed -> androidx.compose.material3.TextButton(onClick = { attempt++ }) {
                                Text("Tornar a carregar el mapa")
                            }
                            else -> Text("Sense traçat GPS")
                        }
                    }
                },
            )
            if (showInteractions) {
                Spacer(modifier = Modifier.height(14.dp))

                // Botones de interacción (Me gusta, Comentarios, Compartir)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Botón Me gusta
                        Surface(
                            onClick = {
                                isLiked = !isLiked
                                likesCount += if (isLiked) 1 else -1
                            },
                            shape = CircleShape,
                            color = pillBg,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ThumbUp,
                                    contentDescription = "Me gusta",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = likesCount.toString(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                            }
                        }

                        // Botón Comentarios
                        Surface(
                            onClick = { },
                            shape = CircleShape,
                            color = pillBg,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = "Comentarios",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = post.commentsCount.toString(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }

                    // Botón Compartir
                    IconButton(onClick = { }) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir",
                            tint = if (isDark) Color.White else pillBg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
