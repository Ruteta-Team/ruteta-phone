package cat.ruteta.phone.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Llamadas a la API de Ruteta para iniciar sesión, renovarla y cerrarla.
 * El contrato está en ruteta-back, en src/Ruteta.Api/Modulos/Cuentas/README.md.
 */
class RutetaApi(private val direccion: String = "https://app-rutetapp-api-prd.azurewebsites.net") {

    data class Sesion(val tokenAcceso: String, val caducaEn: String, val tokenRenovacion: String)

    data class Perfil(
        val id: Int,
        val nombreUsuario: String,
        val nombreCompleto: String,
        val email: String,
        val nuevo: Boolean,
    )

    sealed interface Resultado<out T> {
        data class Correcto<T>(val valor: T) : Resultado<T>

        /** codigo: el campo "codigo" de la API (por ejemplo, "CUENTA_NO_REGISTRADA"), o "SIN_CONEXION". */
        data class Error(val estado: Int, val codigo: String?, val mensaje: String) : Resultado<Nothing>
    }

    /**
     * Inicio de sesión con Google. Con crearCuenta = false no se crea la cuenta si no existe
     * (responde CUENTA_NO_REGISTRADA). nombreUsuario solo se usa al crear la cuenta.
     */
    suspend fun iniciarSesionConGoogle(
        idToken: String,
        crearCuenta: Boolean,
        nombreUsuario: String? = null,
    ): Resultado<Pair<Sesion, Perfil>> {
        val cuerpo = JSONObject().put("idToken", idToken).put("crearCuenta", crearCuenta)
        if (nombreUsuario != null) cuerpo.put("nombreUsuario", nombreUsuario)
        return post("/api/v1/cuentas/google", cuerpo) { json ->
            val u = json.getJSONObject("usuario")
            sesion(json) to Perfil(
                id = u.getInt("id"),
                nombreUsuario = u.getString("nombreUsuario"),
                nombreCompleto = u.getString("nombreCompleto"),
                email = u.getString("email"),
                nuevo = u.getBoolean("nuevo"),
            )
        }
    }

    suspend fun renovar(tokenRenovacion: String): Resultado<Sesion> =
        post("/api/v1/cuentas/renovar", JSONObject().put("tokenRenovacion", tokenRenovacion)) { sesion(it) }

    suspend fun cerrarSesion(tokenRenovacion: String) {
        post("/api/v1/cuentas/cerrar-sesion", JSONObject().put("tokenRenovacion", tokenRenovacion)) { }
    }

    suspend fun obtenerConsentimientoSalud(tokenAcceso: String): Resultado<Boolean> =
        get("/api/v1/consentimientos", tokenAcceso) { json ->
            json.getJSONObject("salud").getBoolean("otorgado")
        }

    suspend fun actualizarConsentimientoSalud(tokenAcceso: String, otorgado: Boolean): Resultado<Boolean> =
        put("/api/v1/consentimientos/salud", tokenAcceso, JSONObject().put("otorgado", otorgado)) { json ->
            json.getJSONObject("salud").getBoolean("otorgado")
        }

    private fun sesion(json: JSONObject) =
        Sesion(json.getString("tokenAcceso"), json.getString("caducaEn"), json.getString("tokenRenovacion"))

    private suspend fun <T> post(ruta: String, cuerpo: JSONObject, leer: (JSONObject) -> T): Resultado<T> =
        withContext(Dispatchers.IO) {
            try {
                val conexion = (URL(direccion + ruta).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 15_000
                    readTimeout = 90_000 // la base de datos puede tardar hasta un minuto en despertar
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    conexion.outputStream.use { it.write(cuerpo.toString().toByteArray()) }
                    val estado = conexion.responseCode
                    val texto = (if (estado in 200..299) conexion.inputStream else conexion.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val json = if (texto.isBlank()) JSONObject() else JSONObject(texto)
                    if (estado in 200..299) {
                        Resultado.Correcto(leer(json))
                    } else {
                        Resultado.Error(
                            estado,
                            json.optString("codigo").ifBlank { null },
                            json.optString("title").ifBlank { "Error $estado" },
                        )
                    }
                } finally {
                    conexion.disconnect()
                }
            } catch (e: IOException) {
                Resultado.Error(0, "SIN_CONEXION", "No se ha podido conectar con Ruteta. Revisa la conexión.")
            } catch (e: JSONException) {
                Resultado.Error(0, "RESPUESTA_NO_VALIDA", "Ruteta ha respondido algo inesperado. Inténtalo de nuevo.")
            }
        }

    private suspend fun <T> get(ruta: String, tokenAcceso: String, leer: (JSONObject) -> T): Resultado<T> =
        withContext(Dispatchers.IO) {
            try {
                val conexion = (URL(direccion + ruta).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 90_000
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Authorization", "Bearer $tokenAcceso")
                }
                try {
                    val estado = conexion.responseCode
                    val texto = (if (estado in 200..299) conexion.inputStream else conexion.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val json = if (texto.isBlank()) JSONObject() else JSONObject(texto)
                    if (estado in 200..299) {
                        Resultado.Correcto(leer(json))
                    } else {
                        Resultado.Error(
                            estado,
                            json.optString("codigo").ifBlank { null },
                            json.optString("title").ifBlank { "Error $estado" },
                        )
                    }
                } finally {
                    conexion.disconnect()
                }
            } catch (e: IOException) {
                Resultado.Error(0, "SIN_CONEXION", "No se ha podido conectar con Ruteta. Revisa la conexión.")
            } catch (e: JSONException) {
                Resultado.Error(0, "RESPUESTA_NO_VALIDA", "Ruteta ha respondido algo inesperado. Inténtalo de nuevo.")
            }
        }

    private suspend fun <T> put(
        ruta: String,
        tokenAcceso: String,
        cuerpo: JSONObject,
        leer: (JSONObject) -> T,
    ): Resultado<T> = withContext(Dispatchers.IO) {
        try {
            val conexion = (URL(direccion + ruta).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 90_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $tokenAcceso")
            }
            try {
                conexion.outputStream.use { it.write(cuerpo.toString().toByteArray()) }
                val estado = conexion.responseCode
                val texto = (if (estado in 200..299) conexion.inputStream else conexion.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = if (texto.isBlank()) JSONObject() else JSONObject(texto)
                if (estado in 200..299) {
                    Resultado.Correcto(leer(json))
                } else {
                    Resultado.Error(
                        estado,
                        json.optString("codigo").ifBlank { null },
                        json.optString("title").ifBlank { "Error $estado" },
                    )
                }
            } finally {
                conexion.disconnect()
            }
        } catch (e: IOException) {
            Resultado.Error(0, "SIN_CONEXION", "No se ha podido conectar con Ruteta. Revisa la conexión.")
        } catch (e: JSONException) {
            Resultado.Error(0, "RESPUESTA_NO_VALIDA", "Ruteta ha respondido algo inesperado. Inténtalo de nuevo.")
        }
    }
}