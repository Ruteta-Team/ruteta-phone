package cat.ruteta.phone.data.activities

import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import java.io.IOException

class ActivityRequestException(
    val status: Int,
    val code: String?,
    val traceId: String?,
    message: String,
) : IOException(message)

internal class RemoteProfileActivityRepository(
    private val api: ActivityApiService,
) : ProfileActivityRepository {
    override suspend fun getActivities(): List<RemoteActivitySummary> {
        val response = api.getActivities()
        if (response.isSuccessful) {
            return response.body() ?: throw IOException("La resposta d'activitats és buida.")
        }
        val problem = response.errorBody()?.use { body ->
            try {
                JsonParser.parseString(body.string()).asJsonObject
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
        fun field(name: String): String? =
            problem?.get(name)?.takeIf { it.isJsonPrimitive }?.asString
        val message = when (response.code()) {
            401 -> "La sessió ha caducat. Torna a iniciar sessió."
            429 -> "Massa peticions. Torna-ho a provar d'aquí a un minut."
            in 500..599 -> "El servei no està disponible. Torna-ho a provar més tard."
            else -> "No s'han pogut carregar les activitats."
        }
        throw ActivityRequestException(response.code(), field("codigo"), field("traceId"), message)
    }
}
