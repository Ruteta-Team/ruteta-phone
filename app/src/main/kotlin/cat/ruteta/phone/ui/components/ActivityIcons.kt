package cat.ruteta.phone.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

// Aquesta pàgina defineix els icones genèrics de cada esport i ens deixa cridar-los de
// manera més senzilla, passant un color i un modificador, a cada pantalla.

@Composable
fun RunnerIcon(tint: Color, modifier: Modifier = Modifier) {
    Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = null, modifier = modifier, tint = tint)
}

@Composable
fun WalkerIcon(tint: Color, modifier: Modifier = Modifier) {
    Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = modifier, tint = tint)
}

@Composable
fun CyclistIcon(tint: Color, modifier: Modifier = Modifier) {
    Icon(Icons.AutoMirrored.Filled.DirectionsBike, contentDescription = null, modifier = modifier, tint = tint)
}
