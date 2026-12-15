package cat.ruteta.phone.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cat.ruteta.phone.data.RutetaRoomDb
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.activities.ActivityNetworkClient
import cat.ruteta.phone.data.activities.toUploadApiValue
import cat.ruteta.phone.data.fotos.PoiRepository
import cat.ruteta.phone.data.fotos.PortadaRepository
import cat.ruteta.phone.data.waypoints.WaypointRepository

/** Executa la cua de pujada amb les restriccions de xarxa de SyncScheduler. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Log.i("RUTETA_SYNC", "Intent #${runAttemptCount + 1}")
        val session = SesionStore(applicationContext)
        if (session.tokenAcceso() == null) return Result.retry()
        val uploader = RemoteActivityUploader(
            ActivityNetworkClient.create(session),
        )
        val db = RutetaRoomDb.get(applicationContext)
        val queue = ActivitySyncQueue(db.activityDao(), uploader)
        val activitiesRetry = queue.uploadPending()
        // Después de las actividades, los waypoints marcados al grabar: necesitan que su
        // actividad ya esté en el servidor.
        val portadas = PortadaRepository(applicationContext)
        val waypoints = WaypointSyncQueue(
            db.activityDao(),
            db.pendingWaypointDao(),
            PoiRepository(applicationContext),
            // La primera foto de una actividad sin portada pasa a ser su portada.
            alSubirFoto = portadas::primeraFoto,
        )
        val waypointsRetry = waypoints.uploadPending()
        // Las portadas que se eligieron sin conexión o que no llegaron al servidor.
        val coversRetry = portadas.enviarPendientes()
        // Las rutas convertidas desde una actividad («Convertir en ruta»), guardadas sin conexión.
        val routesRetry = RouteSyncQueue(
            db.pendingRouteDao(),
            db.savedRouteDao().comoRutasGuardadas(),
            upload = cat.ruteta.phone.data.routing.RouteNetworkClient.create(session)::uploadRoute,
            alSustituir = { localId, remoteId ->
                // Si era la ruta marcada para hacer, se sigue marcando con su id nuevo.
                if (session.rutaSeleccionadaId() == localId) session.guardarRutaSeleccionadaId(remoteId)
            },
        ).uploadPending()
        // Fotos de waypoints de grabaciones descartadas, que Room ya no tiene.
        WaypointRepository(applicationContext).limpiarFotosSueltas()
        return if (activitiesRetry || waypointsRetry || coversRetry || routesRetry) Result.retry() else Result.success()
    }
}

internal class RemoteActivityUploader(
    private val api: cat.ruteta.phone.data.activities.ActivityApiService,
) : ActivityUploader {
    override fun supports(source: cat.ruteta.phone.data.ActivitySource): Boolean = true

    override suspend fun upload(
        activity: cat.ruteta.phone.data.ActivityEntity,
        points: List<cat.ruteta.phone.data.TrackPointEntity>,
        heartRateSamples: List<cat.ruteta.phone.data.HeartRateSampleEntity>,
    ): UploadResult {
        if (!supports(activity.source)) return UploadResult.Permanent("Origen no admès")
        val end = activity.endedAt ?: return UploadResult.Permanent("Activitat sense finalització")
        val type = cat.ruteta.phone.data.ActivityType.fromStored(activity.activityType)
            ?: cat.ruteta.phone.data.ActivityType.WALKING
        val request = cat.ruteta.phone.data.activities.ActivityUploadRequest(
            source = activity.source.name,
            activityType = type.toUploadApiValue(),
            startedAt = activity.startedAt,
            endedAt = end,
            activeDurationMillis = activity.activeDurationMillis,
            activeDistanceMeters = activity.activeDistanceMeters,
            heartRateSamples = if (activity.source == cat.ruteta.phone.data.ActivitySource.WEAR) {
                heartRateSamples.map { sample ->
                    cat.ruteta.phone.data.activities.ActivityUploadHeartRate(sample.time, sample.bpm)
                }
            } else {
                null
            },
            trackPoints = points.map { point ->
                cat.ruteta.phone.data.activities.ActivityUploadPoint(
                    seq = point.seq,
                    segmentIndex = point.segmentIndex,
                    time = point.time,
                    latitude = point.latitude,
                    longitude = point.longitude,
                    altitude = point.altitude,
                    accuracy = point.accuracy,
                )
            },
        )
        val response = api.uploadActivity(activity.id, request)
        val status = response.code()
        response.errorBody()?.close()
        return when (status) {
            200, 201 -> if (response.body()?.id.equals(activity.id, ignoreCase = true)) {
                UploadResult.Success
            } else {
                UploadResult.Retryable("Resposta sense confirmació de l'activitat")
            }
            401, 403, 408, 429, in 500..599 -> UploadResult.Retryable("HTTP $status")
            else -> UploadResult.Permanent("HTTP $status")
        }
    }
}
