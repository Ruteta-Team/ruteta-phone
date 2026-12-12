package cat.ruteta.phone.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.runtime.collectAsState
import cat.ruteta.phone.data.fotos.PortadaRepository
import cat.ruteta.phone.data.fotos.Portadas
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import cat.ruteta.phone.data.fotos.ErrorFotos
import cat.ruteta.phone.data.fotos.PoiOwner
import cat.ruteta.phone.data.fotos.PoiRepository
import cat.ruteta.phone.data.fotos.RemotePhoto
import cat.ruteta.phone.data.fotos.RemotePoi
import cat.ruteta.phone.routes.LatLng
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/** Fotos como mucho en cada punto (lo mismo que admite la API). */
private const val MAXIMO_FOTOS = 10

/**
 * Puntos de interés de una ruta guardada o de una actividad, con sus fotos: verlos, añadir uno
 * nuevo en la ubicación actual, subirle fotos de la galería, verlas a pantalla completa y
 * borrarlos. Va dentro de una pantalla que ya se desplaza, así que no usa listas perezosas.
 *
 * @param posicionPorDefecto dónde se pone un punto nuevo si no se puede saber la ubicación
 * actual (por ejemplo, el inicio de la ruta). Si es null, hace falta la ubicación.
 * @param puedeAnadir si el usuario puede añadir puntos (solo en sus rutas y actividades).
 * @param puedeElegirPortada si el usuario puede marcar una foto como portada de la ruta o
 * actividad (solo en las suyas). La portada se ve en la tarjeta de la ruta al deslizar el mapa.
 */
@Composable
fun SeccionPuntosInteres(
    owner: PoiOwner,
    posicionPorDefecto: LatLng?,
    modifier: Modifier = Modifier,
    puedeAnadir: Boolean = true,
    puedeElegirPortada: Boolean = puedeAnadir,
) {
    val context = LocalContext.current
    // Portada actual de esta ruta o actividad (URL de la foto), para marcarla con una estrella.
    val portadas by Portadas.observe(context).collectAsState()
    val urlPortada = Portadas.urlEn(portadas, owner)
    val portadaRepo = remember(context) { PortadaRepository(context.applicationContext) }
    val vistaPrevia = LocalInspectionMode.current
    val repo = remember(context) { PoiRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var puntos by remember(owner) { mutableStateOf<List<RemotePoi>?>(null) }
    var errorCarga by remember(owner) { mutableStateOf<String?>(null) }
    var cargando by remember(owner) { mutableStateOf(false) }
    var recargar by remember(owner) { mutableIntStateOf(0) }

    // Lo que se está haciendo ahora (subir una foto, crear un punto…) y el último error de una acción.
    var ocupado by remember { mutableStateOf<String?>(null) }
    var errorAccion by remember { mutableStateOf<String?>(null) }

    var mostrarNuevo by remember { mutableStateOf(false) }
    // Punto al que se añade la foto. Se guarda aunque Android cierre la app mientras se usa la
    // cámara, para que la foto llegue al punto correcto al volver.
    var puntoParaFoto by rememberSaveable { mutableStateOf<Long?>(null) }
    var mostrarSelector by remember { mutableStateOf(false) }
    var puntoParaBorrar by remember { mutableStateOf<RemotePoi?>(null) }
    var fotoAbierta by remember { mutableStateOf<Pair<RemotePoi, RemotePhoto>?>(null) }

    // Si la ruta o actividad tiene fotos y aún no se ha decidido la portada, la primera foto pasa
    // a ser la portada (solo en el móvil). Se puede cambiar o quitar con la estrella.
    LaunchedEffect(puntos, portadas) {
        val lista = puntos ?: return@LaunchedEffect
        if (!puedeElegirPortada || vistaPrevia || Portadas.decidida(portadas, owner)) return@LaunchedEffect
        lista.flatMap { it.photos.orEmpty() }.firstOrNull()?.let { Portadas.guardarLocal(context, owner, it.url) }
    }

    LaunchedEffect(owner, recargar) {
        if (vistaPrevia) {
            puntos = emptyList()
            return@LaunchedEffect
        }
        cargando = true
        errorCarga = null
        try {
            puntos = repo.list(owner)
        } catch (e: ErrorFotos) {
            errorCarga = e.message
        } finally {
            cargando = false
        }
    }

    /** Ejecuta una acción mostrando qué se hace y, si falla, el motivo. Después recarga la lista. */
    fun accion(texto: String, bloque: suspend () -> Unit) {
        scope.launch {
            ocupado = texto
            errorAccion = null
            try {
                bloque()
                recargar++
            } catch (e: CancellationException) {
                throw e
            } catch (e: ErrorFotos) {
                errorAccion = e.message
            } finally {
                ocupado = null
            }
        }
    }

    // Hacer la foto con la cámara o elegirla de la galería. Se compone siempre, aunque esté
    // cerrada, porque la foto vuelve cuando la hoja ya se ha cerrado.
    SelectorFoto(
        visible = mostrarSelector,
        titulo = "Afegir una foto",
        onCerrar = { mostrarSelector = false },
        onFoto = { uri ->
            val idPunto = puntoParaFoto
            puntoParaFoto = null
            if (idPunto != null) {
                accion("Pujant la foto…") { repo.uploadPhoto(idPunto, uri) }
            }
        },
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Punts d'interès",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(10.dp))

        val lista = puntos
        when {
            lista == null && cargando -> TextoSuave("Carregant els punts d'interès…")
            errorCarga != null -> {
                TextoSuave(errorCarga.orEmpty())
                TextButton(onClick = { recargar++ }) { Text("Tornar-ho a provar") }
            }
            lista.isNullOrEmpty() -> TextoSuave("Encara no hi ha cap punt d'interès.")
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                lista.forEach { punto ->
                    TarjetaPunto(
                        punto = punto,
                        onAnadirFoto = {
                            puntoParaFoto = punto.id
                            mostrarSelector = true
                        },
                        onBorrar = { puntoParaBorrar = punto },
                        onAbrirFoto = { foto -> fotoAbierta = punto to foto },
                        ocupado = ocupado != null,
                        urlPortada = urlPortada,
                    )
                }
            }
        }

        ocupado?.let { texto ->
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(4.dp))
            TextoSuave(texto)
        }

        errorAccion?.let { texto ->
            Spacer(Modifier.height(10.dp))
            Text(text = texto, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
        }

        if (puedeAnadir && puntos != null) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { mostrarNuevo = true },
                enabled = ocupado == null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.AddLocationAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Afegir un punt d'interès")
            }
        }
    }

    if (mostrarNuevo) {
        DialogoNuevoPunto(
            hayPosicionPorDefecto = posicionPorDefecto != null,
            onCancelar = { mostrarNuevo = false },
            onGuardar = { nombre, descripcion, clientId ->
                mostrarNuevo = false
                accion("Guardant el punt d'interès…") {
                    val posicion = ubicacionActual(context) ?: posicionPorDefecto
                        ?: throw ErrorFotos(0, "SIN_UBICACION", "Activa la ubicació per afegir un punt d'interès.")
                    repo.create(owner, nombre, descripcion, posicion.lat, posicion.lng, clientId)
                }
            },
        )
    }

    puntoParaBorrar?.let { punto ->
        AlertDialog(
            onDismissRequest = { puntoParaBorrar = null },
            title = { Text("Esborrar el punt d'interès") },
            text = { Text("S'esborraran «${punto.name}» i totes les seves fotos. No es pot desfer.") },
            confirmButton = {
                TextButton(onClick = {
                    puntoParaBorrar = null
                    accion("Esborrant el punt d'interès…") { repo.delete(punto.id) }
                }) { Text("Esborrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { puntoParaBorrar = null }) { Text("Cancel·lar") } },
        )
    }

    fotoAbierta?.let { (punto, foto) ->
        VisorFoto(
            foto = foto,
            titulo = punto.name,
            puedeBorrar = punto.isMine,
            esPortada = foto.url == urlPortada,
            // La estrella solo sale a quien puede elegir la portada. Tocarla la pone o la quita.
            onPortada = if (puedeElegirPortada) {
                {
                    val nueva = if (foto.url == urlPortada) null else foto
                    scope.launch { portadaRepo.elegir(owner, nueva) }
                }
            } else {
                null
            },
            onCerrar = { fotoAbierta = null },
            onBorrar = {
                fotoAbierta = null
                accion("Esborrant la foto…") {
                    repo.deletePhoto(foto)
                    // Si era la portada, la ruta o actividad se queda sin portada.
                    if (foto.url == urlPortada) portadaRepo.elegir(owner, null)
                }
            },
        )
    }
}

@Composable
private fun TarjetaPunto(
    punto: RemotePoi,
    onAnadirFoto: () -> Unit,
    onBorrar: () -> Unit,
    onAbrirFoto: (RemotePhoto) -> Unit,
    ocupado: Boolean,
    /** URL de la foto de portada, para marcarla con una estrella; null si no hay portada. */
    urlPortada: String? = null,
) {
    val fotos = punto.photos.orEmpty()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = punto.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (punto.isMine) {
                    IconButton(onClick = onBorrar, enabled = !ocupado) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Esborrar el punt d'interès")
                    }
                }
            }
            punto.description?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                )
            }

            if (fotos.isNotEmpty() || punto.isMine) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fotos.forEach { foto ->
                        Box {
                            FotoRuteta(
                                url = foto.url,
                                contentDescription = "Foto de ${punto.name}",
                                ladoMaximo = 300,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onAbrirFoto(foto) },
                            )
                            // Estrella sobre la foto que es la portada.
                            if (foto.url == urlPortada) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Portada",
                                    tint = Color(0xFFFACC15),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp),
                                )
                            }
                        }
                    }
                    if (punto.isMine && fotos.size < MAXIMO_FOTOS) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .clickable(enabled = !ocupado, onClick = onAnadirFoto),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddAPhoto,
                                contentDescription = "Afegir una foto",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Pide el nombre y la descripción. El clientId se mantiene mientras el diálogo está abierto. */
@Composable
private fun DialogoNuevoPunto(
    hayPosicionPorDefecto: Boolean,
    onCancelar: () -> Unit,
    onGuardar: (nombre: String, descripcion: String, clientId: String) -> Unit,
) {
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    val clientId = remember { UUID.randomUUID().toString() }
    val nombreValido = nombre.isNotBlank() && nombre.trim().length <= 100

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Nou punt d'interès") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it.take(100) },
                    label = { Text("Nom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it.take(1000) },
                    label = { Text("Descripció (opcional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = if (hayPosicionPorDefecto) {
                        "Es desarà a la teva ubicació actual. Si no està disponible, a l'inici de la ruta."
                    } else {
                        "Es desarà a la teva ubicació actual."
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(nombre, descripcion, clientId) }, enabled = nombreValido) {
                Text("Desar")
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancel·lar") } },
    )
}

/** Foto a pantalla completa, descargada a más resolución que las miniaturas. */
@Composable
private fun VisorFoto(
    foto: RemotePhoto,
    titulo: String,
    puedeBorrar: Boolean,
    onCerrar: () -> Unit,
    onBorrar: () -> Unit,
    /** Si esta foto es la portada (estrella llena) o no (estrella vacía). */
    esPortada: Boolean = false,
    /** Pone o quita la foto como portada; null si el usuario no puede elegir la portada. */
    onPortada: (() -> Unit)? = null,
) {
    var confirmarBorrado by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            FotoRuteta(
                url = foto.url,
                contentDescription = "Foto de $titulo",
                ladoMaximo = 1920,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BotonRedondo(onClick = onCerrar) {
                    Icon(Icons.Default.Close, contentDescription = "Tancar", tint = Color.White)
                }
                // Acciones a la derecha: portada y borrar.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Estrella para marcar o desmarcar la foto como portada de la ruta o actividad.
                    if (onPortada != null) {
                        BotonRedondo(onClick = onPortada) {
                            Icon(
                                imageVector = if (esPortada) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (esPortada) "Treure de portada" else "Posar de portada",
                                tint = if (esPortada) Color(0xFFFACC15) else Color.White,
                            )
                        }
                    }
                    if (puedeBorrar) {
                        BotonRedondo(onClick = { confirmarBorrado = true }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Esborrar la foto", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (confirmarBorrado) {
        AlertDialog(
            onDismissRequest = { confirmarBorrado = false },
            title = { Text("Esborrar la foto") },
            text = { Text("No es pot desfer.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarBorrado = false
                    onBorrar()
                }) { Text("Esborrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmarBorrado = false }) { Text("Cancel·lar") } },
        )
    }
}

@Composable
private fun BotonRedondo(onClick: () -> Unit, contenido: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(onClick = onClick) { contenido() }
    }
}

@Composable
private fun TextoSuave(texto: String) {
    Text(
        text = texto,
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
    )
}

/**
 * Ubicación actual, si la app tiene permiso. Espera como mucho 10 segundos al GPS: si no llega,
 * devuelve null y se usa la posición por defecto.
 */
private suspend fun ubicacionActual(context: Context): LatLng? {
    val conPermiso = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    if (!conPermiso) return null

    return try {
        withTimeoutOrNull(10_000) {
            LocationServices.getFusedLocationProviderClient(context)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .await()
                ?.let { LatLng(it.latitude, it.longitude) }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: SecurityException) {
        null
    }
}
