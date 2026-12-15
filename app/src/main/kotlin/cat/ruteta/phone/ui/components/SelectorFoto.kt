package cat.ruteta.phone.ui.components

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cat.ruteta.phone.data.fotos.FotosCamara

/**
 * Hoja inferior para añadir una foto, como en la mayoría de apps: hacerla en ese momento con la
 * cámara del móvil o elegirla de la galería. Ninguna de las dos pide permisos: la cámara la abre
 * la app de cámara del sistema y la galería es el selector de fotos de Android.
 *
 * Los selectores se registran siempre (aunque la hoja esté cerrada) porque la foto vuelve cuando
 * la hoja ya se ha cerrado. onFoto recibe la foto elegida o hecha; PreparadorFotos la deja lista
 * para subir.
 *
 * @param opcionesExtra opciones que se añaden al final (por ejemplo, «Treure la foto» en el perfil).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorFoto(
    visible: Boolean,
    titulo: String,
    onCerrar: () -> Unit,
    onFoto: (Uri) -> Unit,
    opcionesExtra: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val context = LocalContext.current

    // Se guarda aunque Android cierre la app mientras se usa la cámara, para no perder la foto.
    var uriCamara by rememberSaveable { mutableStateOf<String?>(null) }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { hecha ->
        val uri = uriCamara?.let(Uri::parse)
        uriCamara = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (hecha) onFoto(uri) else FotosCamara.borrar(context, uri)
    }

    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onFoto(uri)
    }

    if (!visible) return

    ModalBottomSheet(onDismissRequest = onCerrar) {
        Text(
            text = titulo,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        OpcionFoto(icono = { Icon(Icons.Default.PhotoCamera, contentDescription = null) }, texto = "Fer una foto") {
            onCerrar()
            val uri = FotosCamara.nuevoFichero(context)
            uriCamara = uri.toString()
            try {
                camara.launch(uri)
            } catch (_: ActivityNotFoundException) {
                uriCamara = null
                FotosCamara.borrar(context, uri)
                Toast.makeText(context, "No hi ha cap aplicació de càmera en aquest mòbil.", Toast.LENGTH_SHORT).show()
            }
        }
        OpcionFoto(icono = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) }, texto = "Triar de la galeria") {
            onCerrar()
            galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        opcionesExtra?.invoke(this)
        Spacer(Modifier.height(24.dp))
    }
}

/** Una opción de la hoja: icono y texto, toda la fila se puede tocar. */
@Composable
fun OpcionFoto(
    icono: @Composable () -> Unit,
    texto: String,
    color: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(texto, color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color) },
        leadingContent = icono,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}
