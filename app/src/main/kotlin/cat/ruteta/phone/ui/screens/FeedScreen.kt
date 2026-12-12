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

@Composable
fun FeedScreen(
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
) {
    NearbyFeedScreen(modifier = modifier, isDark = isDark)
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
        NearbyFeedPreviewContent(isDark = false)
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
        NearbyFeedPreviewContent(isDark = true)
    }
}
