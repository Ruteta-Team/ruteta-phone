package cat.ruteta.phone.record

import android.content.Context
import android.location.Location
import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cat.ruteta.phone.gps.GpsTrackingManager
import cat.ruteta.phone.recording.ActivityRecorder
import cat.ruteta.phone.recording.RecorderState
import cat.ruteta.phone.routes.LatLng
import cat.ruteta.phone.data.ActivityType
import cat.ruteta.phone.ui.util.Fmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * Métricas de la actividad en curso (tiempo, distancia, desnivel, parciales) para la UI.
 * Los campos son estado de Compose: la UI se actualiza sola.
 *
 * No guarda nada: los puntos los guarda ActivityRecorder en Room. Esta clase escucha
 * el mismo flujo de posiciones precisas, así que las métricas cuadran con lo guardado.
 */
@Stable
class RecordingSession(
    /** Id de la actividad en Room (el mismo que se sube al servidor). */
    val activityId: String,
    val type: ActivityType,
    startPaused: Boolean = false,
) {
    var isPaused by mutableStateOf(startPaused)
        private set
    var elapsedMs by mutableLongStateOf(0L)
        private set
    var distanceMeters by mutableDoubleStateOf(0.0)
        private set
    var elevationGain by mutableDoubleStateOf(0.0)
        private set
    val points = mutableStateListOf<LatLng>()

    private val startedAt: LocalDateTime = LocalDateTime.now()
    private var accumulatedMs = 0L
    private var resumedAt = SystemClock.elapsedRealtime()
    private var lastLocation: Location? = null
    private var lastAltitude: Double? = null
    private val splitSeconds = mutableListOf<Long>()
    private var job: Job? = null

    internal fun start(scope: CoroutineScope) {
        job = scope.launch {
            launch {
                while (isActive) {
                    delay(250)
                    if (!isPaused) elapsedMs = currentElapsedMs()
                }
            }
            launch {
                // Solo posiciones precisas (≤ 25 m) para no dibujar zigzags.
                GpsTrackingManager.accurateLocationFlow.collect { onLocation(it) }
            }
        }
    }

    fun pause() {
        if (isPaused) return
        accumulatedMs = currentElapsedMs()
        elapsedMs = accumulatedMs
        isPaused = true
        lastLocation = null // al reanudar no sumamos el salto entre el punto de pausa y el nuevo
    }

    fun resume() {
        if (!isPaused) return
        resumedAt = SystemClock.elapsedRealtime()
        isPaused = false
    }

    private fun currentElapsedMs(): Long =
        if (isPaused) accumulatedMs else accumulatedMs + (SystemClock.elapsedRealtime() - resumedAt)

    private fun onLocation(loc: Location) {
        if (isPaused) return
        val prev = lastLocation
        if (prev == null) {
            lastLocation = loc
            points += LatLng(loc.latitude, loc.longitude)
        } else {
            val d = prev.distanceTo(loc)
            if (d < MIN_SEGMENT_METERS) return // ruido del GPS parado
            distanceMeters += d
            lastLocation = loc
            points += LatLng(loc.latitude, loc.longitude)
            registerSplits()
        }
        trackElevation(loc)
    }

    private fun registerSplits() {
        val seconds = currentElapsedMs() / 1000
        while (distanceMeters >= (splitSeconds.size + 1) * 1000) {
            splitSeconds += seconds - splitSeconds.sum()
        }
    }

    private fun trackElevation(loc: Location) {
        if (!loc.hasAltitude()) return
        val last = lastAltitude
        if (last == null) {
            lastAltitude = loc.altitude
            return
        }
        val diff = loc.altitude - last
        // Histéresis de 3 m: la altitud GPS es muy ruidosa y si no el desnivel sale inflado.
        if (diff >= 3) {
            elevationGain += diff
            lastAltitude = loc.altitude
        } else if (diff <= -3) {
            lastAltitude = loc.altitude
        }
    }

    /** Deja de calcular métricas (al guardar o descartar). */
    internal fun cancel() {
        job?.cancel()
    }

    internal fun finish(): ActivitySummary {
        pause()
        job?.cancel()
        val seconds = accumulatedMs / 1000
        val km = distanceMeters / 1000.0
        val fullKmCount = splitSeconds.size
        val coveredMeters = fullKmCount * 1000.0
        val remainingMeters = distanceMeters - coveredMeters
        val remainingSeconds = (seconds - splitSeconds.sum()).coerceAtLeast(0)

        val splitPacesInSecPerKm = mutableListOf<Double>()
        splitSeconds.forEach { s -> splitPacesInSecPerKm += s.toDouble() }
        if (remainingMeters >= 1.0) {
            val partialPace = remainingSeconds / (remainingMeters / 1000.0)
            splitPacesInSecPerKm += partialPace
        }

        val fastest = splitPacesInSecPerKm.minOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val kind = type.label
        val part = when {
            startedAt.hour < 12 -> "del matí"
            startedAt.hour < 20 -> "de l'horabaixa"
            else -> "del vespre"
        }
        return ActivitySummary(
            id = activityId,
            title = "$kind $part",
            type = type,
            authorName = "Tu",
            whenLabel = Fmt.activityDate(
                startedAt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
            ),
            distance = Fmt.distanceKm(distanceMeters),
            duration = Fmt.duration(seconds),
            pace = Fmt.paceFor(distanceMeters, seconds),
            elevation = Fmt.elevation(elevationGain),
            calories = estimateCalories(km, type),
            splits = splitPacesInSecPerKm.mapIndexed { i, s ->
                ActivitySplit(i + 1, Fmt.pace(s), (fastest / s.coerceAtLeast(1.0)).toFloat())
            },
            points = points.toList(),
        )
    }

    private companion object {
        const val MIN_SEGMENT_METERS = 3f
    }
}

/**
 * Une la grabación real (ActivityRecorder: Room, GPS en primer plano, recuperación al
 * reabrir la app) con las pantallas de Grabar: mantiene una [RecordingSession] con las
 * métricas mientras hay una actividad abierta, y el resumen al finalizar.
 *
 * Flujo: FINALIZAR deja la actividad en pausa y enseña el resumen. GUARDAR la termina
 * y la mete en la cola de subida; DESCARTAR la borra. Si la app se cierra con el resumen
 * abierto, al volver la actividad aparece en pausa y se puede finalizar otra vez.
 */
object RecordingManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _session = MutableStateFlow<RecordingSession?>(null)
    val session: StateFlow<RecordingSession?> = _session.asStateFlow()

    /** Resumen de la actividad finalizada, pendiente de guardar o descartar. */
    private val _finished = MutableStateFlow<ActivitySummary?>(null)
    val finished: StateFlow<ActivitySummary?> = _finished.asStateFlow()

    init {
        scope.launch { ActivityRecorder.state.collect(::sync) }
    }

    /** Sigue el estado de ActivityRecorder, que es el que manda. */
    private fun sync(state: RecorderState) {
        val current = _session.value
        when (state) {
            is RecorderState.Recording -> {
                if (current?.activityId == state.activityId) {
                    current.resume()
                } else {
                    current?.cancel()
                    _session.value = RecordingSession(state.activityId, typeOf(state.activityType))
                        .also { it.start(scope) }
                }
            }
            is RecorderState.Paused -> {
                if (current?.activityId == state.activityId) {
                    current.pause()
                } else {
                    // Grabación recuperada al reabrir la app. TODO: el tiempo y la distancia
                    // vuelven a empezar de 0; los puntos sí están todos en Room.
                    current?.cancel()
                    _session.value = RecordingSession(state.activityId, typeOf(state.activityType), startPaused = true)
                        .also { it.start(scope) }
                }
            }
            RecorderState.Idle -> {
                current?.cancel()
                _session.value = null
            }
        }
    }

    /** FINALIZAR: pausa la grabación (sigue guardada en Room) y prepara el resumen. */
    fun finish(context: Context) {
        val current = _session.value ?: return
        ActivityRecorder.pause(context)
        _finished.value = current.finish()
    }

    /** GUARDAR: termina la actividad y la deja en la cola de subida. */
    fun save(context: Context) {
        ActivityRecorder.stop(context)
        _finished.value = null
    }

    /** DESCARTAR: borra la actividad; no se sube. */
    fun discard(context: Context) {
        ActivityRecorder.discard(context)
        _finished.value = null
    }

    private fun typeOf(name: String?): ActivityType =
        ActivityType.fromStored(name) ?: ActivityType.WALKING
}
