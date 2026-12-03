package cat.ruteta.phone.data

import android.content.Context
import android.location.Location
import cat.ruteta.phone.sync.SyncScheduler
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/** Punto de entrada a la cola local. Lo usan ActivityRecorder y, más adelante, el receptor de Wear OS. */
class ActivityRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dao = RutetaRoomDb.get(appContext).activityDao()
    private val pointLock = Mutex() // evita que dos puntos simultáneos cojan el mismo seq

    /** Devuelve la actividad sin terminar (en pausa o porque la app se cerró) o crea una nueva. */
    suspend fun getOrStartRecording(
        activityType: String? = null,
        source: ActivitySource = ActivitySource.PHONE
    ): String {
        dao.getRecording()?.let { return it.id }
        val id = UUID.randomUUID().toString()
        dao.insertActivity(
            ActivityEntity(
                id = id,
                source = source,
                activityType = activityType,
                startedAt = System.currentTimeMillis()
            )
        )
        return id
    }

    /** La actividad sin terminar (grabando o en pausa), si hay alguna. Sobrevive a cierres de la app. */
    suspend fun currentRecording(): ActivityEntity? = dao.getRecording()

    suspend fun currentRecordingId(): String? = currentRecording()?.id

    /** Pausa: la actividad sigue abierta pero no se le añaden puntos. */
    suspend fun pauseRecording(activityId: String) =
        dao.setRecordingState(activityId, SyncStatus.PAUSED, System.currentTimeMillis())

    suspend fun resumeRecording(activityId: String) =
        dao.setRecordingState(activityId, SyncStatus.RECORDING, System.currentTimeMillis())

    /** Guarda cada punto en cuanto llega, para no perder nada si la app se cierra. */
    suspend fun addPoint(activityId: String, location: Location) = pointLock.withLock {
        val seq = dao.maxSeq(activityId) + 1
        dao.insertPoints(
            listOf(
                TrackPointEntity(
                    activityId = activityId,
                    seq = seq,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    altitude = if (location.hasAltitude()) location.altitude else null,
                    accuracy = if (location.hasAccuracy()) location.accuracy else null,
                    time = location.time
                )
            )
        )
    }

    /** Cierra la grabación y la mete en la cola de subida. Si no tiene puntos, la descarta. */
    suspend fun finishRecording(activityId: String) {
        if (dao.countPoints(activityId) == 0) {
            dao.deleteActivity(activityId)
            return
        }
        val now = System.currentTimeMillis()
        dao.markFinished(activityId, endedAt = now, now = now)
        SyncScheduler.schedule(appContext)
    }

    /** Borra una grabación sin terminar que el usuario ha descartado (los puntos se van por CASCADE). */
    suspend fun discardRecording(activityId: String) {
        if (dao.getActivity(activityId)?.syncStatus in setOf(SyncStatus.RECORDING, SyncStatus.PAUSED)) {
            dao.deleteActivity(activityId)
        }
    }

    /**
     * Mete en la cola una actividad ya terminada que viene de fuera (el reloj).
     * Si llega dos veces con el mismo id, la segunda se ignora: no hay duplicados.
     * TODO: adaptar los parámetros al formato que se acuerde con Xesc.
     */
    suspend fun importCompleted(
        id: String,
        source: ActivitySource,
        startedAt: Long,
        endedAt: Long,
        points: List<TrackPointEntity>,
        activityType: String? = null
    ) {
        dao.insertCompleted(
            ActivityEntity(
                id = id,
                source = source,
                activityType = activityType,
                startedAt = startedAt,
                endedAt = endedAt,
                syncStatus = SyncStatus.PENDING
            ),
            points.map { it.copy(activityId = id) }
        )
        SyncScheduler.schedule(appContext)
    }
}
