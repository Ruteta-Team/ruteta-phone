package cat.ruteta.phone.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import cat.ruteta.phone.data.fotos.CargadorFotos

/** Estado de una foto mientras se descarga. */
private sealed interface EstadoFoto {
    data object Cargando : EstadoFoto
    data object Error : EstadoFoto
    data class Lista(val bitmap: Bitmap) : EstadoFoto
}

/**
 * Muestra una foto de Ruteta (de un punto de interés o de perfil). Se descarga con el token si es
 * de la API. ladoMaximo es el tamaño en píxeles al que se reduce: pequeño para las miniaturas y
 * grande solo para verla a pantalla completa.
 */
@Composable
fun FotoRuteta(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    ladoMaximo: Int = 400,
    contentScale: ContentScale = ContentScale.Crop,
    mostrarError: Boolean = true,
) {
    val context = LocalContext.current
    val vistaPrevia = LocalInspectionMode.current
    val estado by produceState<EstadoFoto>(EstadoFoto.Cargando, url, ladoMaximo) {
        if (vistaPrevia) {
            value = EstadoFoto.Error
            return@produceState
        }
        value = CargadorFotos.cargar(context, url, ladoMaximo)?.let { EstadoFoto.Lista(it) } ?: EstadoFoto.Error
    }

    // Sin aviso de error no se pinta fondo: así, si la foto no llega, se ve lo que hay debajo
    // (por ejemplo, las iniciales del avatar).
    Box(
        modifier = if (mostrarError) modifier.background(MaterialTheme.colorScheme.surfaceVariant) else modifier,
        contentAlignment = Alignment.Center,
    ) {
        when (val actual = estado) {
            EstadoFoto.Cargando -> CircularProgressIndicator(strokeWidth = 2.dp)
            EstadoFoto.Error -> if (mostrarError) {
                Icon(
                    imageVector = Icons.Default.BrokenImage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is EstadoFoto.Lista -> Image(
                bitmap = actual.bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}
