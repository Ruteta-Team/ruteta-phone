package cat.ruteta.phone.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color



@Composable
fun RunnerIcon(tint: Color, modifier: Modifier = Modifier) {
    Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = null, modifier = modifier, tint = tint)
}

@Composable
fun WalkerIcon(tint: Color, modifier: Modifier = Modifier) {
    Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = modifier, tint = tint)
}
