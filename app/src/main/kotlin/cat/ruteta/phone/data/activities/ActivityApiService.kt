package cat.ruteta.phone.data.activities

import cat.ruteta.phone.data.AutenticacionRuteta
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.routing.RouteNetworkClient
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

internal data class HealthConsentRequest(val otorgado: Boolean)

internal interface ActivityApiService {
    @PUT("api/v1/consentimientos/salud")
    suspend fun setHealthConsent(@Body request: HealthConsentRequest): Response<Unit>

    @GET("api/v1/activities")
    suspend fun getActivities(): Response<List<RemoteActivitySummary>>

    @PUT("api/v1/activities/{id}")
    suspend fun uploadActivity(
        @Path("id") id: String,
        @Body activity: ActivityUploadRequest,
    ): Response<RemoteActivitySummary>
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
