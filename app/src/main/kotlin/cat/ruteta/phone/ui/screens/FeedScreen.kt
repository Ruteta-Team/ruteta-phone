package cat.ruteta.phone.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.ui.theme.DarkPurplePrimary
import cat.ruteta.phone.ui.theme.PurplePrimary
import cat.ruteta.phone.ui.theme.RutetaTheme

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