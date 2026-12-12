package cat.ruteta.phone.data.fotos

import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import retrofit2.Response
import java.io.IOException

/**
 * Error de la API al trabajar con puntos de interés, fotos o el perfil. message ya es el texto
 * para mostrar: se decide por el estado y el «codigo» de la API, nunca por su texto.
 */
class ErrorFotos(val estado: Int, val codigo: String?, message: String) : Exception(message)

/** Devuelve el cuerpo de una respuesta correcta o lanza ErrorFotos con el mensaje que toca. */
internal fun <T> Response<T>.cuerpo(): T {
    if (isSuccessful) {
        @Suppress("UNCHECKED_CAST")
        return body() ?: Unit as T
    }

    val codigo = try {
        errorBody()?.string()?.let { JSONObject(it).optString("codigo").ifBlank { null } }
    } catch (_: Exception) {
        null
    }
    throw ErrorFotos(code(), codigo, mensaje(code(), codigo))
}

/** Ejecuta una llamada y convierte los fallos de red en ErrorFotos. */
internal suspend fun <T> llamar(bloque: suspend () -> T): T = try {
    bloque()
} catch (e: CancellationException) {
    throw e
} catch (e: ErrorFotos) {
    throw e
} catch (_: IOException) {
    throw ErrorFotos(0, "SIN_CONEXION", "No s'ha pogut connectar amb Ruteta. Revisa la connexió.")
}

private fun mensaje(estado: Int, codigo: String?): String = when (codigo) {
    "FOTO_NO_VALIDA" -> "La foto no és vàlida. Ha de ser JPEG, PNG o WEBP."
    "FOTO_DEMASIADO_GRANDE" -> "La foto és massa gran."
    "LIMITE_ALCANZADO" -> "Has arribat al màxim: 100 punts per ruta o activitat i 10 fotos per punt."
    "SIN_PERMISO" -> "Només pots afegir punts d'interès a les teves rutes."
    "FOTOS_NO_CONFIGURADAS" -> "Les fotos no estan disponibles ara mateix. Torna-ho a provar més tard."
    "RUTA_NO_EXISTE" -> "Aquesta ruta ja no existeix."
    "ACTIVIDAD_NO_EXISTE" -> "Aquesta activitat ja no existeix."
    // Guardar una actividad como ruta (POST /api/v1/routes).
    "TRAZADO_NO_VALIDO" -> "El recorregut d'aquesta activitat no és vàlid per fer-ne una ruta."
    "ID_RUTA_EN_USO" -> "No s'ha pogut desar la ruta. Torna-ho a provar."
    "PUNTO_INTERES_NO_EXISTE" -> "Aquest punt d'interès ja no existeix."
    "FOTO_NO_EXISTE" -> "Aquesta foto ja no existeix."
    else -> when (estado) {
        400 -> "Revisa les dades: n'hi ha alguna que no és vàlida."
        401 -> "La sessió ha caducat. Torna a iniciar sessió."
        413 -> "La foto és massa gran."
        429 -> "Massa peticions seguides. Espera uns segons."
        in 500..599 -> "Ruteta no respon ara mateix. Torna-ho a provar més tard."
        else -> "No s'ha pogut completar. Torna-ho a provar."
    }
}
