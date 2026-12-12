package cat.ruteta.phone.data.fotos

import android.content.Context
import cat.ruteta.phone.data.AutenticacionRuteta
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.routing.RouteNetworkClient
import okhttp3.Cache
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import java.io.File
import java.util.concurrent.TimeUnit

/** Endpoints de puntos de interés, fotos y perfil (ruteta-docs/API-BACKEND.md, apartados 10 y 11). */
internal interface FotosApiService {
    @GET("api/v1/routes/{id}/pois")
    suspend fun routePois(@Path("id") routeId: Long): Response<List<RemotePoi>>

    @POST("api/v1/routes/{id}/pois")
    suspend fun createRoutePoi(@Path("id") routeId: Long, @Body request: PoiRequest): Response<RemotePoi>

    @GET("api/v1/activities/{id}/pois")
    suspend fun activityPois(@Path("id") activityId: String): Response<List<RemotePoi>>

    @POST("api/v1/activities/{id}/pois")
    suspend fun createActivityPoi(@Path("id") activityId: String, @Body request: PoiRequest): Response<RemotePoi>

    @DELETE("api/v1/pois/{id}")
    suspend fun deletePoi(@Path("id") poiId: Long): Response<Unit>

    /** La foto va como formulario: campo «file» con la imagen y «clientId» para no duplicarla. */
    @Multipart
    @POST("api/v1/pois/{id}/photos")
    suspend fun uploadPhoto(
        @Path("id") poiId: Long,
        @Part file: MultipartBody.Part,
        @Part("clientId") clientId: RequestBody,
    ): Response<RemotePhoto>

    // Foto de portada (propuesta en data/waypoints/CONTRATO-foto-portada.md). Si el backend
    // todavía no los tiene, responden 404 y la portada solo queda en el móvil.
    @PUT("api/v1/routes/{id}/cover")
    suspend fun setRouteCover(@Path("id") routeId: Long, @Body request: CoverRequest): Response<ResponseBody>

    @DELETE("api/v1/routes/{id}/cover")
    suspend fun deleteRouteCover(@Path("id") routeId: Long): Response<ResponseBody>

    @PUT("api/v1/activities/{id}/cover")
    suspend fun setActivityCover(@Path("id") activityId: String, @Body request: CoverRequest): Response<ResponseBody>

    @DELETE("api/v1/activities/{id}/cover")
    suspend fun deleteActivityCover(@Path("id") activityId: String): Response<ResponseBody>

    @DELETE("api/v1/photos/{id}")
    suspend fun deletePhoto(@Path("id") photoId: Long): Response<Unit>

    @GET("api/v1/yo/perfil")
    suspend fun profile(): Response<RemoteProfile>

    @PATCH("api/v1/yo/perfil")
    suspend fun updateProfile(@Body request: ProfileNameRequest): Response<RemoteProfile>

    @Multipart
    @PUT("api/v1/yo/foto")
    suspend fun uploadProfilePhoto(@Part file: MultipartBody.Part): Response<RemoteProfile>

    @DELETE("api/v1/yo/foto")
    suspend fun deleteProfilePhoto(): Response<RemoteProfile>
}

/**
 * Clientes HTTP de las fotos. Se crean una sola vez para toda la app: el cliente autenticado
 * comparte la caché de disco de las fotos, y así una foto que ya se ha visto no se vuelve a
 * descargar (la API deja guardarlas un día).
 */
internal object FotosNetworkClient {
    @Volatile
    private var autenticado: OkHttpClient? = null

    @Volatile
    private var servicio: FotosApiService? = null

    /** Cliente con el token de Ruteta, para la API. */
    fun autenticado(context: Context): OkHttpClient = autenticado ?: synchronized(this) {
        autenticado ?: crearAutenticado(context.applicationContext).also { autenticado = it }
    }

    /**
     * Cliente sin token, para las fotos de perfil de Google. Nunca se manda el token de Ruteta a
     * otra web.
     */
    val sinToken: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun servicio(context: Context): FotosApiService = servicio ?: synchronized(this) {
        servicio ?: Retrofit.Builder()
            .baseUrl(RouteNetworkClient.DEFAULT_BASE_URL)
            .client(autenticado(context))
            .addConverterFactory(GsonConverterFactory.create(RouteNetworkClient.gson))
            .build()
            .create(FotosApiService::class.java)
            .also { servicio = it }
    }

    private fun crearAutenticado(context: Context): OkHttpClient {
        val autenticacion = AutenticacionRuteta(SesionStore(context))
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            // La base de datos puede tardar hasta un minuto en despertar.
            .readTimeout(90, TimeUnit.SECONDS)
            // Una foto de 1 a 3 MB con poca cobertura tarda en subir.
            .writeTimeout(90, TimeUnit.SECONDS)
            .cache(Cache(File(context.cacheDir, "fotos_http"), 50L * 1024 * 1024))
            .addInterceptor(autenticacion)
            .authenticator(autenticacion)
            .build()
    }
}
