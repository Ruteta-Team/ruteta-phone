package cat.ruteta.phone.data.routing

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
    @POST("api/routes/preview")
    suspend fun previewRoute(
        @Body request: RoutePreviewRequest,
    ): Response<RoutePreviewResponse>
}

object RouteNetworkClient {

    // URL base del backend ASP.NET Core en Azure (sin credenciales ORS en el cliente)
    const val DEFAULT_BASE_URL = "https://ruteta.azurewebsites.net/"

    val gson: Gson = GsonBuilder().create()

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(loggingInterceptor)
        .build()

    fun create(baseUrl: String = DEFAULT_BASE_URL): RouteApiService = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()
        .create(RouteApiService::class.java)

    val apiService: RouteApiService by lazy { create() }
}
