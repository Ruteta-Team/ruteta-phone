package cat.ruteta.phone.ui.viewmodel

import android.app.Application
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cat.ruteta.phone.data.AutenticacionRuteta
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.routing.*
import cat.ruteta.phone.routes.RouteDetail
import cat.ruteta.phone.routes.toRouteDetail
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

data class NearbyFeedRoute(val detail: RouteDetail, val coverPhotoUrl: String?)
data class NearbyFeedState(
    val loading: Boolean = false,
    val routes: List<NearbyFeedRoute> = emptyList(),
    val error: String? = null,
    val skipped: Boolean = false,
)

class NearbyFeedViewModel(application: Application) : AndroidViewModel(application) {
    private val mutable = MutableStateFlow(NearbyFeedState())
    val state = mutable.asStateFlow()
    private val auth = AutenticacionRuteta(SesionStore(application))
    private val api = Retrofit.Builder().baseUrl(RouteNetworkClient.DEFAULT_BASE_URL)
        .client(OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS)
            .addInterceptor(auth).authenticator(auth).build())
        .addConverterFactory(GsonConverterFactory.create()).build().create(CommunityApi::class.java)
    private var job: Job? = null

    fun refresh() {
        job?.cancel()
        mutable.value = NearbyFeedState(loading = true)
        job = viewModelScope.launch {
            val context = getApplication<Application>()
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                mutable.value = NearbyFeedState(error = "Permet la ubicació per veure rutes a prop teu.")
                return@launch
            }
            val cancellation = CancellationTokenSource()
            try {
                val location = withTimeoutOrNull(15000) {
                    LocationServices.getFusedLocationProviderClient(context)
                        .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancellation.token).await()
                }
                cancellation.cancel()
                if (location == null) {
                    mutable.value = NearbyFeedState(error = "No s'ha pogut obtenir la ubicació. Activa-la i torna-ho a provar.")
                    return@launch
                }
                val lat = kotlin.math.round(location.latitude * 1000) / 1000
                val lng = kotlin.math.round(location.longitude * 1000) / 1000
                val summaries = api.search(mapOf("lat" to lat.toString(), "lng" to lng.toString(),
                    "radiusKm" to "25", "sort" to "nearest", "limit" to "10")).requireRouteBody()
                val routes = mutableListOf<NearbyFeedRoute>()
                var skipped = false
                for (summary in summaries) {
                    try {
                        val remote = api.detail(summary.id).requireRouteBody()
                        routes += NearbyFeedRoute(remote.toSavedEntity().toRouteDetail(), summary.coverPhotoUrl)
                        mutable.value = NearbyFeedState(loading = true, routes = routes.toList(), skipped = skipped)
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { skipped = true }
                }
                mutable.value = NearbyFeedState(routes = routes, skipped = skipped,
                    error = if (skipped && routes.isEmpty()) "No s'han pogut carregar els detalls de les rutes." else null)
            } catch (e: CancellationException) { throw e }
            catch (_: SecurityException) { mutable.value = NearbyFeedState(error = "Cal permís d'ubicació per trobar rutes properes.") }
            catch (_: Exception) { mutable.value = NearbyFeedState(error = "No s'han pogut carregar les rutes. Torna-ho a provar.") }
            finally { cancellation.cancel() }
        }
    }

    fun permissionDenied() {
        mutable.value = NearbyFeedState(error = "Permet la ubicació per veure rutes a prop teu.")
    }
}
