package cat.ruteta.phone.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Notifications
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.record.toSummary
import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.ui.components.RunnerIcon
import cat.ruteta.phone.ui.components.WalkerIcon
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

data class FeedPostItem(
    val id: String,
    val authorName: String,
    val authorInitials: String,
    val timeAgo: String,
    val title: String,
    val distance: String,
    val pace: String,
    val duration: String,
    val likesCount: Int,
    val commentsCount: Int,
    val activityType: ActivityType = ActivityType.WALKING,
)

val sampleFeedPosts: List<FeedPostItem>
    get() = listOf(
        FeedPostItem(
            id = "1",
            authorName = "Xesc Ferrer",
            authorInitials = "XF",
            timeAgo = Fmt.activityDate(java.time.LocalDate.now().atTime(7, 12)
                .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
            title = "Paseo por Son Moix",
            distance = "10,4 km",
            pace = "5:14 /km",
            duration = "54:31",
            likesCount = 24,
            commentsCount = 5,
            activityType = ActivityType.WALKING,
        ),
        FeedPostItem(
            id = "2",
            authorName = "Maria Coll",
            authorInitials = "MC",
            timeAgo = Fmt.activityDate(java.time.LocalDate.now().minusDays(1).atTime(18, 45)
                .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
            title = "Caminata Serra de Tramuntana",
            distance = "18,2 km",
            pace = "6:05 /km",
            duration = "1:48:12",
            likesCount = 42,
            commentsCount = 11,
            activityType = ActivityType.WALKING,
        ),
    )

@Composable
fun FeedScreen(
    modifier: Modifier = Modifier,
    posts: List<FeedPostItem> = sampleFeedPosts,
    isDark: Boolean = isSystemInDarkTheme(),
) {
    // Publicación abierta: al pulsar una tarjeta sale su resumen en una hoja inferior
    var selectedPost by remember { mutableStateOf<FeedPostItem?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        // Cabecera Feed + Campana de notificaciones
        FeedHeader(isDark = isDark)

        Spacer(modifier = Modifier.height(16.dp))

        // Lista de publicaciones
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(posts, key = { it.id }) { post ->
                FeedPostCard(post = post, isDark = isDark, onClick = { selectedPost = post })
            }
        }
    }

    selectedPost?.let { post ->
        ActivitySummarySheet(
            summary = post.toSummary(),
            onDismiss = { selectedPost = null },
            isDark = isDark,
        )
    }
}

@Composable
fun FeedHeader(isDark: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "ruteta.",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDark==true) PurplePrimary else DarkPurplePrimary,
        )

        // Botón de campana con indicador de notificación
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xFF541F77) else PurpleDarkPill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Notificaciones",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }

            // Punto rojo de notificación no leída
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444)),
            )
        }
    }
}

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
                    } else {
                        RunnerIcon(tint = Color.White, modifier = Modifier.size(22.dp))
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

            // Previsualización interactiva/estilo mapa
            FeedMapSnippet(routeColor = routeColor)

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

@Composable
fun MetricItem(title: String, value: String) {
    Column {
        Text(
            text = title,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
        )
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
fun FeedMapSnippet(
    routeColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1B1E2B)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // Cuadrícula del mapa (calles)
            val gridColor = Color(0xFF282F40)
            val stepX = width / 8
            val stepY = height / 5

            for (i in 1..7) {
                drawLine(
                    color = gridColor,
                    start = Offset(i * stepX, 0f),
                    end = Offset(i * stepX, height),
                    strokeWidth = 1.5f,
                )
            }
            for (j in 1..4) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, j * stepY),
                    end = Offset(width, j * stepY),
                    strokeWidth = 1.5f,
                )
            }

            // Franja del río/mar en la parte inferior del mapa
            drawPath(
                path = Path().apply {
                    moveTo(0f, height * 0.65f)
                    cubicTo(
                        width * 0.3f, height * 0.62f,
                        width * 0.7f, height * 0.72f,
                        width, height * 0.68f,
                    )
                    lineTo(width, height * 0.85f)
                    cubicTo(
                        width * 0.7f, height * 0.88f,
                        width * 0.3f, height * 0.80f,
                        0f, height * 0.82f,
                    )
                    close()
                },
                color = Color(0xFF142B3E).copy(alpha = 0.85f),
            )

            // Zonas verdes / parques
            drawRoundRect(
                color = Color(0xFF1B3D28).copy(alpha = 0.7f),
                topLeft = Offset(width * 0.28f, height * 0.75f),
                size = Size(width * 0.15f, height * 0.18f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f),
            )
            drawRoundRect(
                color = Color(0xFF1B3D28).copy(alpha = 0.7f),
                topLeft = Offset(width * 0.52f, height * 0.75f),
                size = Size(width * 0.18f, height * 0.18f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f),
            )

            // Ruta de la actividad
            val routePath = Path().apply {
                moveTo(width * 0.12f, height * 0.40f)
                lineTo(width * 0.24f, height * 0.47f)
                lineTo(width * 0.36f, height * 0.43f)
                lineTo(width * 0.48f, height * 0.50f)
                lineTo(width * 0.72f, height * 0.41f)
                lineTo(width * 0.88f, height * 0.47f)
            }

            // Resplandor exterior de la ruta
            drawPath(
                path = routePath,
                color = routeColor.copy(alpha = 0.3f),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Trazo principal de la ruta
            drawPath(
                path = routePath,
                color = routeColor,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Punto de origen (blanco)
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = Offset(width * 0.12f, height * 0.40f),
            )
            drawCircle(
                color = Color(0xFF1B1E2B),
                radius = 6.dp.toPx(),
                center = Offset(width * 0.12f, height * 0.40f),
                style = Stroke(width = 2.dp.toPx()),
            )

            // Punto de llegada (rojo)
            drawCircle(
                color = Color(0xFFFF5252),
                radius = 6.dp.toPx(),
                center = Offset(width * 0.88f, height * 0.47f),
            )
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = Offset(width * 0.88f, height * 0.47f),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Preview(name = "Feed Screen Light Mode", showBackground = true)
@Composable
fun FeedScreenLightPreview() {
    RutetaTheme(darkTheme = false) {
        FeedScreen(isDark = false)
    }
}

@Preview(
    name = "Feed Screen Dark Mode",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun FeedScreenDarkPreview() {
    RutetaTheme(darkTheme = true) {
        FeedScreen(isDark = true)
    }
}