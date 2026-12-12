package cat.ruteta.phone.data.places

import android.content.Context
import com.google.gson.Gson
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Place(
    val id: String,
    val name: String,
    val municipalityId: String,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val aliases: List<String>,
    val defaultRadiusKm: Double,
)

data class PlaceCatalog(val schemaVersion: Int, val places: List<Place>) {
    fun validate(): PlaceCatalog {
        require(schemaVersion == 1)
        require(places.map { it.id }.distinct().size == places.size)
        val municipalities = places.filter { it.type == "MUNICIPALITY" }.map { it.id }.toSet()
        require(places.all {
            it.name.isNotBlank() && it.municipalityId in municipalities &&
                it.latitude.isFinite() && it.latitude in -90.0..90.0 &&
                it.longitude.isFinite() && it.longitude in -180.0..180.0 &&
                it.defaultRadiusKm > 0 && it.defaultRadiusKm <= 500
        })
        return this
    }

    fun search(query: String): List<Place> {
        val key = normalize(query)
        if (key.isBlank()) return emptyList()
        return places.mapNotNull { place ->
            val name = normalize(place.name)
            val aliases = place.aliases.map(::normalize)
            val rank = when {
                name == key -> 0
                key in aliases -> 1
                name.startsWith(key) -> 2
                (listOf(name) + aliases).any { value ->
                    key.split(" ").all { token -> value.split(" ").any { it.startsWith(token) } }
                } -> 3
                else -> return@mapNotNull null
            }
            place to rank
        }.sortedWith(compareBy<Pair<Place, Int>> { it.second }
            .thenBy { if (it.first.type == "MUNICIPALITY") 0 else 1 }
            .thenBy { normalize(it.first.name) }.thenBy { it.first.id })
            .take(8).map { it.first }
    }

    companion object {
        fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    }
}

object PlaceCatalogRepository {
    @Volatile private var cached: PlaceCatalog? = null

    suspend fun load(context: Context): PlaceCatalog = cached ?: withContext(Dispatchers.IO) {
        context.assets.open("places/mallorca.json").bufferedReader().use {
            Gson().fromJson(it, PlaceCatalog::class.java).validate()
        }.also { cached = it }
    }
}
