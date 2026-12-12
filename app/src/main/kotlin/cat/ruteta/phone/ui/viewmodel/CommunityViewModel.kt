package cat.ruteta.phone.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cat.ruteta.phone.data.AutenticacionRuteta
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.places.Place
import cat.ruteta.phone.data.places.PlaceCatalog
import cat.ruteta.phone.data.places.PlaceCatalogRepository
import cat.ruteta.phone.data.routing.RemoteSavedRoute
import cat.ruteta.phone.data.routing.RouteNetworkClient
import cat.ruteta.phone.data.routing.requireRouteBody
import cat.ruteta.phone.data.routing.toSavedEntity
import cat.ruteta.phone.routes.RouteDetail
import cat.ruteta.phone.routes.toRouteDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.QueryMap
import java.util.concurrent.TimeUnit

data class CommunityAuthor(val id: Long, val username: String)
data class CommunityRoute(
    val id: Long, val title: String, val difficulty: String,
    val distanceMeters: Double, val ascentMeters: Double,
    val estimatedDurationSeconds: Long?, val distanceFromUserMeters: Double?,
    val author: CommunityAuthor?, val isMine: Boolean,
    val coverPhotoUrl: String? = null,
)

internal interface CommunityApi {
    @GET("api/v1/routes/public")
    suspend fun search(@QueryMap parameters: Map<String, String>): retrofit2.Response<List<CommunityRoute>>
    @GET("api/v1/routes/{id}")
    suspend fun detail(@Path("id") id: Long): retrofit2.Response<RemoteSavedRoute>
}

data class CommunityState(
    val catalog: PlaceCatalog? = null,
    val catalogError: Boolean = false,
    val placeQuery: String = "",
    val place: Place? = null,
    val radiusKm: Int = 10,
    val keywords: String = "",
    val sort: String = "newest",
    val filters: Map<String, String> = emptyMap(),
    val loading: Boolean = true,
    val routes: List<CommunityRoute> = emptyList(),
    val error: String? = null,
    val detail: RouteDetail? = null,
    val detailLoading: Boolean = false,
)

class CommunityViewModel(application: Application) : AndroidViewModel(application) {
    private val mutable = MutableStateFlow(CommunityState())
    val state = mutable.asStateFlow()
    // No HTTP URL logging: geographic queries contain coordinates.
    private val auth = AutenticacionRuteta(SesionStore(application))
    private val api = Retrofit.Builder().baseUrl(RouteNetworkClient.DEFAULT_BASE_URL)
        .client(OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS).addInterceptor(auth).authenticator(auth).build())
        .addConverterFactory(GsonConverterFactory.create()).build().create(CommunityApi::class.java)
    private var searchJob: Job? = null
    private var detailJob: Job? = null

    init {
        loadCatalog()
        search()
    }

    fun loadCatalog() {
        viewModelScope.launch {
            try {
                mutable.value = mutable.value.copy(catalog = PlaceCatalogRepository.load(getApplication()), catalogError = false)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = mutable.value.copy(catalogError = true) }
        }
    }

    fun placeQuery(value: String) {
        mutable.value = mutable.value.copy(placeQuery = value, keywords = value)
        search(400)
    }

    fun select(place: Place) {
        mutable.value = mutable.value.copy(place = place, placeQuery = "", keywords = "", radiusKm = place.defaultRadiusKm.toInt(), sort = "nearest")
        search()
    }

    fun clearPlace() {
        mutable.value = mutable.value.copy(place = null, sort = if (mutable.value.sort == "nearest") "newest" else mutable.value.sort)
        search()
    }

    fun useLocation(latitude: Double, longitude: Double) {
        val lat = kotlin.math.round(latitude * 1000) / 1000
        val lng = kotlin.math.round(longitude * 1000) / 1000
        select(Place("device-location", "la meva ubicació", "", "LOCATION", lat, lng, emptyList(), 10.0))
    }

    fun sort(value: String) {
        mutable.value = mutable.value.copy(sort = value)
        search()
    }

    fun filters(values: Map<String, String>) {
        mutable.value = mutable.value.copy(filters = values)
        search()
    }

    fun radius(value: Int) {
        mutable.value = mutable.value.copy(radiusKm = value)
        search()
    }

    fun keywords(value: String) {
        mutable.value = mutable.value.copy(keywords = value)
        search(400)
    }

    fun search(debounceMillis: Long = 0) {
        searchJob?.cancel()
        mutable.value = mutable.value.copy(loading = true, routes = emptyList(), error = null)
        val selection = mutable.value
        searchJob = viewModelScope.launch {
            delay(debounceMillis)
            val params = mutableMapOf("limit" to "50", "sort" to selection.sort)
            params.putAll(selection.filters)
            selection.place?.let {
                params["lat"] = it.latitude.toString()
                params["lng"] = it.longitude.toString()
                params["radiusKm"] = selection.radiusKm.toString()
            }
            selection.keywords.trim().takeIf { it.isNotEmpty() }?.let { params["q"] = it }
            try {
                val routes = api.search(params).requireRouteBody()
                mutable.value = mutable.value.copy(loading = false, routes = routes)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                mutable.value = mutable.value.copy(loading = false, error = "No s'han pogut carregar les rutes. Comprova la connexió i torna-ho a provar.")
            }
        }
    }

    fun open(id: Long) {
        detailJob?.cancel()
        mutable.value = mutable.value.copy(detailLoading = true, error = null)
        detailJob = viewModelScope.launch {
            try {
                val detail = api.detail(id).requireRouteBody().toSavedEntity().toRouteDetail()
                mutable.value = mutable.value.copy(detail = detail, detailLoading = false)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                mutable.value = mutable.value.copy(detailLoading = false, error = "No s'ha pogut obrir la ruta. Pot haver deixat de ser pública.")
            }
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        mutable.value = mutable.value.copy(detail = null, detailLoading = false)
    }
}
