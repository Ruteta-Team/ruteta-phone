package cat.ruteta.phone.sync

import android.util.Log
import cat.ruteta.phone.data.ActivityEntity
import cat.ruteta.phone.data.HeartRateSampleEntity
import cat.ruteta.phone.data.TrackPointEntity
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Servidor simulado en memoria, para probar la cola sin la API.
 * Funciona como un PUT /activities/{id}: guardar dos veces el mismo id no crea dos actividades.
 */
object FakeActivityUploader : ActivityUploader {

    private const val TAG = "RUTETA_SYNC"

    /** "Base de datos" del servidor falso: id -> número de puntos guardados. */
    private val server = ConcurrentHashMap<String, Int>()

    /** Probabilidad de que falle la red antes de llegar al servidor. */
    var networkFailureRate = 0.3

    /** Probabilidad de que el servidor guarde pero la respuesta se pierda (el caso que causa duplicados). */
    var lostResponseRate = 0.2

    override suspend fun upload(
        activity: ActivityEntity,
        points: List<TrackPointEntity>,
        heartRateSamples: List<HeartRateSampleEntity>
    ): UploadResult {
        check(supports(activity.source)) { "El simulador no pot confirmar activitats del rellotge" }
        delay(500) // simula latencia

        if (Random.nextDouble() < networkFailureRate) {
            Log.w(TAG, "✗ ${activity.id}: fallo de red simulado")
            return UploadResult.Retryable("Fallo de red simulado")
        }

        val alreadyThere = server.containsKey(activity.id)
        server[activity.id] = points.size
        Log.i(
            TAG,
            if (alreadyThere) "↻ ${activity.id}: ya existía en el servidor, NO se duplica"
            else "✓ ${activity.id}: guardada en el servidor (${points.size} puntos)"
        )
        Log.i(TAG, "Actividades distintas en el servidor: ${server.size}")

        if (Random.nextDouble() < lostResponseRate) {
            Log.w(TAG, "✗ ${activity.id}: respuesta perdida simulada (el servidor SÍ la guardó)")
            return UploadResult.Retryable("Respuesta perdida simulada")
        }
        return UploadResult.Success
    }

    fun storedCount(): Int = server.size
}
