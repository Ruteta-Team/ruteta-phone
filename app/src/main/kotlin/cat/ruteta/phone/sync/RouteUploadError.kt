package cat.ruteta.phone.sync

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import retrofit2.Response

internal data class RouteUploadError(val logSummary: String, val description: String)

/** Conservam el diagnòstic a Room. A Logcat només hi van identificadors i camps, mai el cos. */
internal fun routeUploadError(response: Response<*>): RouteUploadError {
    val status = "HTTP ${response.code()}"
    val fallback = RouteUploadError(status, status)
    return try {
        val problem = response.errorBody()?.use { body ->
            val source = body.source()
            if (source.request(64 * 1024L + 1)) return fallback
            JsonParser.parseString(source.readUtf8()).asJsonObject
        } ?: return fallback

        fun identifier(value: String?) = value?.takeIf { it.matches(Regex("[a-zA-Z0-9_.:/-]{1,128}")) }
        val code = identifier(problem.get("codigo")?.text() ?: problem.get("code")?.text())
        val trace = identifier(problem.get("traceId")?.text())
        val fields = problem.get("errors")?.takeIf { it.isJsonObject }?.asJsonObject
            ?.entrySet().orEmpty().take(6)
        val summary = buildString {
            append(status)
            if (code != null) append(" code=$code")
            if (trace != null) append(" traceId=$trace")
            for ((key, _) in fields) {
                val name = key.replace("[", ".").replace("]", "").removePrefix("$")
                identifier(name)?.let { append(" field=$it") }
            }
        }
        val description = buildString {
            append(summary)
            for ((field, value) in fields) {
                val messages = if (value.isJsonArray) value.asJsonArray.take(2) else listOf(value)
                for (message in messages) message.text()?.let {
                    append(" | ${field.take(80)}: $it")
                }
            }
            listOf("detail", "mensaje", "message", "title").firstNotNullOfOrNull {
                problem.get(it)?.text()
            }?.let { append(" | $it") }
        }.take(1500)
        RouteUploadError(summary, description)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Un cos buit o mal format no ha de canviar la política de reintents.
        fallback
    }
}

private fun JsonElement?.text(): String? =
    this?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
        ?.asString?.take(300)?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotEmpty() }
