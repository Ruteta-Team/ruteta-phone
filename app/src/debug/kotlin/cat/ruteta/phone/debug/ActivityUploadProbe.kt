package cat.ruteta.phone.debug

import cat.ruteta.phone.data.AutenticacionRuteta
import cat.ruteta.phone.data.RutetaApi
import cat.ruteta.phone.data.SesionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

object ActivityUploadProbe {
    suspend fun checkSession(baseUrl: String, session: SesionStore): String =
        getJson(baseUrl, session, "/api/v1/yo").getString("id")

    suspend fun checkHealthConsent(baseUrl: String, session: SesionStore): Boolean =
        getJson(baseUrl, session, "/api/v1/consentimientos")
            .getJSONObject("salud").getBoolean("otorgado")

    suspend fun checkActivity(baseUrl: String, session: SesionStore, id: UUID): String {
        val activity = getJson(baseUrl, session, "/api/v1/activities/$id").getJSONObject("activity")
        check(UUID.fromString(activity.getString("id")) == id)
        return "Azure · HTTP 200\n$id\nPunts GPS: ${activity.getInt("trackPointCount")}" +
            "\nMostres de pols: ${activity.getInt("heartRateSampleCount")}"
    }

    private suspend fun getJson(baseUrl: String, session: SesionStore, path: String): JSONObject =
        withContext(Dispatchers.IO) {
        check(!session.tokenAcceso().isNullOrBlank()) { "Cal iniciar sessió a Ruteta." }
        val url = baseUrl.toHttpUrl()
        require(url.isHttps)
        val auth = AutenticacionRuteta(session, RutetaApi(baseUrl.trimEnd('/')))
        val client = OkHttpClient.Builder()
            .addInterceptor(auth)
            .authenticator(auth)
            .followRedirects(false)
            .callTimeout(90, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder().url(checkNotNull(url.resolve(path))).build()
        client.newCall(request).execute().use { response ->
            val json = runCatching { JSONObject(response.body.string()) }.getOrNull()
            check(response.code == 200) {
                "GET $path HTTP ${response.code}; traceId=${json?.optString("traceId").orEmpty()}"
            }
            checkNotNull(json) { "GET $path HTTP 200 sense JSON vàlid" }
        }
    }

    /**
     * Comprova l'alta, el reintent i la lectura amb una activitat sintètica.
     * La sessió ha de pertànyer al mateix entorn que baseUrl.
     * Retorna l'UUID de l'activitat de prova, que queda desada al servidor.
     */
    suspend fun run(baseUrl: String, session: SesionStore): String = withContext(Dispatchers.IO) {
        val base = baseUrl.toHttpUrl()
        require(base.isHttps || base.host in setOf("localhost", "127.0.0.1", "10.0.2.2")) {
            "Cal HTTPS fora de l'entorn local."
        }
        check(!session.tokenAcceso().isNullOrBlank()) { "Cal una sessió Ruteta de l'entorn de prova." }
        val auth = AutenticacionRuteta(session, RutetaApi(base.toString().trimEnd('/')))
        val client = OkHttpClient.Builder()
            .addInterceptor(auth)
            .authenticator(auth)
            .followRedirects(false)
            .callTimeout(90, TimeUnit.SECONDS)
            .build()

        val id = UUID.randomUUID().toString()
        val url = checkNotNull(base.resolve("/api/v1/activities/$id"))
        val endedAt = System.currentTimeMillis()
        val payload = JSONObject()
            .put("id", id)
            .put("source", "PHONE")
            .put("activityType", "CAMINAR")
            .put("title", "Prova sintètica de sincronització")
            .put("startedAt", endedAt - 60_000)
            .put("endedAt", endedAt)
            .toString()
        val put = Request.Builder().url(url)
            .put(payload.toRequestBody("application/json".toMediaType())).build()

        fun verify(request: Request, expectedCode: Int, step: String) {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code != expectedCode) {
                    val problem = runCatching { JSONObject(body) }.getOrNull()
                    error("$step ($id): HTTP ${response.code}, esperat $expectedCode; " +
                        "codigo=${problem?.optString("codigo")}, traceId=${problem?.optString("traceId")}")
                }
                val json = JSONObject(body)
                val activity = if (request.method == "GET") json.getJSONObject("activity") else json
                check(activity.getString("id") == id && activity.getString("source") == "PHONE" &&
                    activity.getString("activityType") == "CAMINAR") {
                    "$step ($id): la resposta no coincideix amb l'activitat de prova."
                }
            }
        }

        verify(put, 201, "Alta")
        verify(put, 200, "Reintent")
        verify(Request.Builder().url(url).get().build(), 200, "Lectura")
        id
    }
}
