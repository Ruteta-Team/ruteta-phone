package cat.ruteta.phone.data.activities

import cat.ruteta.phone.data.AutenticacionRuteta
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.routing.RouteNetworkClient
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.PATCH
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

internal data class HealthConsentRequest(val otorgado: Boolean)

/** Cuerpo de PATCH /api/v1/activities/{id}: el título nuevo (RX-02). */
internal data class ActivityTitleRequest(val title: String)

/** Respuesta de GET /api/v1/activities/{id}: el resumen con sus puntos GPS. */
internal data class RemoteActivityDetail(
    val activity: RemoteActivitySummary,
    val trackPoints: List<RemoteTrackPoint> = emptyList(),
    val heartRateSamples: List<RemoteHeartRateSample>? = null,
)

internal data class RemoteHeartRateSample(
    val time: Long,
    val bpm: Double,
)

/** Un punto GPS de la actividad tal como lo devuelve la API (ordenados por seq). */
internal data class RemoteTrackPoint(
    val seq: Int,
    val segmentIndex: Int = 0,
    val time: Long,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
    val accuracy: Double? = null,
)

internal interface ActivityApiService {
    @PUT("api/v1/consentimientos/salud")
    suspend fun setHealthConsent(@Body request: HealthConsentRequest): Response<Unit>

    @GET("api/v1/activities")
    suspend fun getActivities(): Response<List<RemoteActivitySummary>>

    /** Actividad completa con el recorrido (para guardarla como ruta). */
    @GET("api/v1/activities/{id}")
    suspend fun getActivity(@Path("id") id: String): Response<RemoteActivityDetail>

    @PUT("api/v1/activities/{id}")
    suspend fun uploadActivity(
        @Path("id") id: String,
        @Body activity: ActivityUploadRequest,
    ): Response<RemoteActivitySummary>

    /** Cambia el título. Responde con el resumen ya cambiado. */
    @PATCH("api/v1/activities/{id}")
    suspend fun renameActivity(
        @Path("id") id: String,
        @Body request: ActivityTitleRequest,
    ): Response<RemoteActivitySummary>

    /** Borra la actividad con sus puntos, su pulso, sus puntos de interés y sus fotos. */
    @DELETE("api/v1/activities/{id}")
    suspend fun deleteActivity(@Path("id") id: String): Response<Unit>
}

internal object ActivityNetworkClient {
    fun create(
        session: SesionStore,
        baseUrl: String = RouteNetworkClient.DEFAULT_BASE_URL,
    ): ActivityApiService {
        val auth = AutenticacionRuteta(session, cat.ruteta.phone.data.RutetaApi(baseUrl.trimEnd('/')))
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .addInterceptor(auth)
            .authenticator(auth)
            .build()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ActivityApiService::class.java)
    }
}
