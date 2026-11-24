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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Graba una actividad: guarda en Room cada punto que emite el GPS y, al parar,
 * la mete en la cola de subida.
 *
 * Va aparte del servicio GPS porque en esta rama el servicio también lo usa
 * MapScreen solo para enseñar la ubicación: si grabara el servicio, se grabaría
 * cada vez que se abre el mapa.
 */
object ActivityRecorder {

    private const val TAG = "RUTETA_SYNC"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recordingJob: Job? = null

    @Volatile private var repository: ActivityRepository? = null

    private val _currentActivityId = MutableStateFlow<String?>(null)
    /** Id de la actividad en curso, o null si no se está grabando. */
    val currentActivityId: StateFlow<String?> = _currentActivityId.asStateFlow()

    /** Una sola instancia: el Mutex del repositorio que reparte los seq tiene que ser único. */
    private fun repo(context: Context): ActivityRepository =
        repository ?: synchronized(this) {
            repository ?: ActivityRepository(context.applicationContext).also { repository = it }
        }

    /**
     * Empieza a grabar. Si la app se cerró en mitad de una grabación, la continúa.
     * Si ya se está grabando, no hace nada.
     * @param activityType por ejemplo ActivityType.CARRERA.name
     */
    @Synchronized
    fun start(context: Context, activityType: String? = null) {
        if (recordingJob?.isActive == true) return
        val repository = repo(context)
        ensureGpsRunning(context)

        recordingJob = scope.launch {
            val id = repository.getOrStartRecording(activityType)
            _currentActivityId.value = id
            Log.i(TAG, "● Grabando actividad $id ($activityType)")
            GpsTrackingManager.accurateLocationFlow.collect { location ->
                repository.addPoint(id, location)
            }
        }
    }

    /** Para la grabación y la deja en la cola (PENDING). Si no tenía puntos, se descarta. */
    @Synchronized
    fun stop(context: Context) {
        val job = recordingJob ?: return
        recordingJob = null
        val repository = repo(context)

        scope.launch {
            job.cancelAndJoin()
            // Si se para muy rápido, puede que el id aún no se haya publicado: se busca en Room.
            val id = _currentActivityId.value ?: repository.currentRecordingId()
            if (id != null) {
                repository.finishRecording(id)
                Log.i(TAG, "■ Actividad $id terminada, en cola de subida")
            }
            _currentActivityId.value = null
        }
    }

    /** El GPS lo arranca MapScreen; por si acaso, se pide también aquí (pedirlo dos veces no pasa nada). */
    private fun ensureGpsRunning(context: Context) {
        try {
            context.startService(
                Intent(context, LocationTrackingService::class.java).apply {
                    action = LocationTrackingService.ACTION_START
                }
            )
        } catch (e: IllegalStateException) {
            // La app está en segundo plano: Android no deja arrancar el servicio.
            Log.w(TAG, "No se pudo arrancar el servicio GPS: ${e.message}")
        }
    }
}
