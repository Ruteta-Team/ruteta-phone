package cat.ruteta.phone.recording

import android.content.Context
import android.content.Intent
import android.util.Log
import cat.ruteta.phone.data.ActivityRepository
import cat.ruteta.phone.gps.GpsTrackingManager
import cat.ruteta.phone.gps.LocationTrackingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Estado de la grabación, para que la pantalla distinga grabando de pausa. */
sealed interface RecorderState {
    data object Idle : RecorderState
    /** activityType: CAMINAR, EXCURSION o null (p. ej. Wear). Lo usa la UI para el título y las métricas. */
    data class Recording(val activityId: String, val activityType: String? = null) : RecorderState
    data class Paused(val activityId: String, val activityType: String? = null) : RecorderState
}

/**
 * Graba una actividad: guarda en Room cada punto que emite el GPS y, al parar,
 * la mete en la cola de subida.
 *
 * Va aparte del servicio GPS porque el servicio también lo usa MapScreen solo
 * para enseñar la ubicación: si grabara el servicio, se grabaría cada vez que
 * se abre el mapa.
 *
 * start → pause ⇄ resume → stop. Las órdenes se ejecutan de una en una y en orden,
 * así que pulsar botones muy seguido no deja el estado a medias.
 */
object ActivityRecorder {

    private const val TAG = "RUTETA_SYNC"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ops = Mutex()
    private var collectJob: Job? = null

    @Volatile private var repository: ActivityRepository? = null

    private val _state = MutableStateFlow<RecorderState>(RecorderState.Idle)
    val state: StateFlow<RecorderState> = _state.asStateFlow()

    /** Id de la actividad en curso (grabando o en pausa), o null. */
    val currentActivityId: StateFlow<String?> = _state
        .map {
            when (it) {
                is RecorderState.Recording -> it.activityId
                is RecorderState.Paused -> it.activityId
                RecorderState.Idle -> null
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Una sola instancia: el Mutex del repositorio que reparte los seq tiene que ser único. */
    private fun repo(context: Context): ActivityRepository =
        repository ?: synchronized(this) {
            repository ?: ActivityRepository(context.applicationContext).also { repository = it }
        }

    /** Ejecuta una orden después de las anteriores, sin solaparse con ellas. */
    private fun launchOp(context: Context, block: suspend (ActivityRepository) -> Unit) {
        val repository = repo(context)
        scope.launch { ops.withLock { block(repository) } }
    }

    /**
     * Empieza a grabar. Si había una grabación sin terminar (en pausa o porque la app
     * se cerró), la continúa. Si ya se está grabando, no hace nada.
     * @param activityType por ejemplo ActivityType.CAMINAR.name
     */
    fun start(context: Context, activityType: String? = null) = launchOp(context) { repository ->
        when (val s = _state.value) {
            is RecorderState.Recording -> return@launchOp
            is RecorderState.Paused -> resumeLocked(context, repository, s.activityId, s.activityType)
            RecorderState.Idle -> {
                val id = repository.getOrStartRecording(activityType)
                resumeLocked(context, repository, id, activityType)
            }
        }
    }

    /** Pausa: deja de guardar puntos. La actividad sigue abierta (PAUSED en Room). */
    fun pause(context: Context) = launchOp(context) { repository ->
        val s = _state.value as? RecorderState.Recording ?: return@launchOp
        collectJob?.cancelAndJoin()
        collectJob = null
        LocationTrackingService.stopForegroundTracking(context)
        repository.pauseRecording(s.activityId)
        _state.value = RecorderState.Paused(s.activityId, s.activityType)
        Log.i(TAG, "‖ Actividad ${s.activityId} en pausa")
    }

    /** Reanuda una grabación en pausa. */
    fun resume(context: Context) = launchOp(context) { repository ->
        val s = _state.value as? RecorderState.Paused ?: return@launchOp
        resumeLocked(context, repository, s.activityId, s.activityType)
    }

    /** Para la grabación (grabando o en pausa) y la deja en la cola. Si no tenía puntos, se descarta. */
    fun stop(context: Context) = launchOp(context) { repository ->
        val id = when (val s = _state.value) {
            is RecorderState.Recording -> s.activityId
            is RecorderState.Paused -> s.activityId
            RecorderState.Idle -> repository.currentRecordingId() ?: return@launchOp
        }
        collectJob?.cancelAndJoin()
        collectJob = null
        LocationTrackingService.stopForegroundTracking(context)
        repository.finishRecording(id)
        _state.value = RecorderState.Idle
        Log.i(TAG, "■ Actividad $id terminada, en cola de subida")
    }

    /** Descarta la grabación en curso (grabando o en pausa): se borra de Room y no se sube. */
    fun discard(context: Context) = launchOp(context) { repository ->
        val id = when (val s = _state.value) {
            is RecorderState.Recording -> s.activityId
            is RecorderState.Paused -> s.activityId
            RecorderState.Idle -> return@launchOp
        }
        collectJob?.cancelAndJoin()
        collectJob = null
        LocationTrackingService.stopForegroundTracking(context)
        repository.discardRecording(id)
        _state.value = RecorderState.Idle
        Log.i(TAG, "✕ Actividad $id descartada")
    }

    /**
     * Al abrir la app: si quedó una grabación sin terminar (la app se cerró o el sistema
     * la mató), la recupera en PAUSA. No sigue grabando sola: el usuario decide si reanuda o para.
     */
    fun restore(context: Context) = launchOp(context) { repository ->
        if (_state.value != RecorderState.Idle) return@launchOp
        val activity = repository.currentRecording() ?: return@launchOp
        repository.pauseRecording(activity.id)
        _state.value = RecorderState.Paused(activity.id, activity.activityType)
        Log.i(TAG, "↺ Recuperada la actividad ${activity.id} en pausa")
    }

    /** Pone la actividad en RECORDING y empieza a guardar puntos. Se llama con `ops` cogido. */
    private suspend fun resumeLocked(
        context: Context,
        repository: ActivityRepository,
        id: String,
        activityType: String?,
    ) {
        ensureGpsRunning(context)
        repository.resumeRecording(id)
        collectJob = scope.launch {
            // Solo posiciones con precisión ≤ 25 m (el filtro vive en gps/).
            GpsTrackingManager.accurateLocationFlow.collect { location ->
                repository.addPoint(id, location)
            }
        }
        _state.value = RecorderState.Recording(id, activityType)
        Log.i(TAG, "● Grabando actividad $id")
    }

    /**
     * Mientras se graba, el GPS va en primer plano (notificación fija) para que siga
     * con la pantalla apagada. Si Android no lo deja (sin permiso o app en segundo
     * plano), se intenta al menos el modo normal.
     */
    private fun ensureGpsRunning(context: Context) {
        if (LocationTrackingService.startForegroundTracking(context)) return
        try {
            context.startService(
                Intent(context, LocationTrackingService::class.java).apply {
                    action = LocationTrackingService.ACTION_START
                }
            )
        } catch (e: IllegalStateException) {
            Log.w(TAG, "No se pudo arrancar el servicio GPS: ${e.message}")
        }
    }
}
