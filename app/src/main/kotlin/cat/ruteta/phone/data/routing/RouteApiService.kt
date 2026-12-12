package cat.ruteta.phone.data.routing

import cat.ruteta.phone.data.AutenticacionRuteta
import cat.ruteta.phone.data.SesionStore
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

interface RouteApiService {
    @retrofit2.http.PATCH("api/v1/routes/{id}")
    suspend fun visibility(@retrofit2.http.Path("id") id: Long, @Body request: RouteVisibilityRequest): Response<RemoteSavedRoute>

    @POST("api/v1/routes")
    suspend fun uploadRoute(@Body request: RouteUploadRequest): Response<RemoteSavedRoute>

    @retrofit2.http.GET("api/v1/routes")
    suspend fun getRoutes(): Response<List<RemoteSavedRoute>>

    @retrofit2.http.GET("api/v1/routes/{id}")
    suspend fun getRoute(@retrofit2.http.Path("id") id: Long): Response<RemoteSavedRoute>

    @retrofit2.http.PATCH("api/v1/routes/{id}")
    suspend fun updateRoute(
        @retrofit2.http.Path("id") id: Long,
        @Body request: RouteVisibilityRequest,
    ): Response<RemoteSavedRoute>

    /** Cambia el nombre de una ruta propia. Responde con la ruta completa. */
    @retrofit2.http.PATCH("api/v1/routes/{id}")
    suspend fun renameRoute(
        @retrofit2.http.Path("id") id: Long,
        @Body request: RouteTitleRequest,
    ): Response<RemoteSavedRoute>

    @retrofit2.http.DELETE("api/v1/routes/{id}")
    suspend fun deleteRoute(@retrofit2.http.Path("id") id: Long): Response<okhttp3.ResponseBody>

    @retrofit2.http.GET("api/v1/routes/public")
    suspend fun getPublicRoutes(
        @retrofit2.http.Query("q") query: String? = null,
        @retrofit2.http.Query("lat") latitude: Double? = null,
        @retrofit2.http.Query("lng") longitude: Double? = null,
        @retrofit2.http.Query("sort") sort: String? = null,
    ): Response<List<PublicRoute>>

    @POST("api/v1/routes/preview") // Enviar al backend lista de puntos y perfil (a pie/senderismo)
    suspend fun previewRoute(
        @Body request: RoutePreviewRequest,
    ): Response<RoutePreviewResponse>
}

object RouteNetworkClient {

    // URL base del backend ASP.NET Core en Azure (sin credenciales ORS en el cliente)
    const val DEFAULT_BASE_URL = "https://app-rutetapp-api-prd.azurewebsites.net/"

    val gson: Gson = GsonBuilder().create()

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(loggingInterceptor)
        .build()

    fun create(sesion: SesionStore, baseUrl: String = DEFAULT_BASE_URL): RouteApiService {
        val autenticacion = AutenticacionRuteta(sesion)
        val cliente = okHttpClient.newBuilder()
            .addInterceptor(autenticacion)
            .authenticator(autenticacion)
            .build()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(RouteApiService::class.java)
    }
}
