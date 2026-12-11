package cat.ruteta.phone.data

import android.content.Context

/**
 * Tokens de Ruteta y perfil del usuario con sesión iniciada, en el almacenamiento privado de la
 * app. Este fichero queda fuera de las copias de seguridad de Android (ver res/xml/reglas_copia*.xml).
 */
class SesionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(NOMBRE, Context.MODE_PRIVATE)

    fun guardar(sesion: RutetaApi.Sesion, perfil: UserProfile) = prefs.edit()
        .putString("tokenAcceso", sesion.tokenAcceso)
        .putString("caducaEn", sesion.caducaEn)
        .putString("tokenRenovacion", sesion.tokenRenovacion)
        .putString("nombre", perfil.name)
        .putString("usuario", perfil.username)
        .putString("email", perfil.email)
        .apply()

    fun guardarTokens(sesion: RutetaApi.Sesion) = prefs.edit()
        .putString("tokenAcceso", sesion.tokenAcceso)
        .putString("caducaEn", sesion.caducaEn)
        .putString("tokenRenovacion", sesion.tokenRenovacion)
        .apply()

    /**
     * Guarda los cambios del perfil hechos desde la app (nombre completo y foto de perfil), para
     * que se vean al volver a abrirla aunque todavía no haya llegado la respuesta de la API.
     */
    fun actualizarPerfil(nombre: String, fotoPerfilUrl: String?) = prefs.edit()
        .putString("nombre", nombre)
        .putString("fotoPerfilUrl", fotoPerfilUrl)
        .apply()

    /** La última foto de perfil conocida (ver RemoteProfile.fotoPerfilUrl), o null. */
    fun fotoPerfilUrl(): String? = prefs.getString("fotoPerfilUrl", null)

    fun perfil(): UserProfile? {
        val usuario = prefs.getString("usuario", null) ?: return null
        return UserProfile(prefs.getString("nombre", "").orEmpty(), usuario, prefs.getString("email", "").orEmpty())
    }

    fun tokenAcceso(): String? = prefs.getString("tokenAcceso", null)

    fun tokenRenovacion(): String? = prefs.getString("tokenRenovacion", null)

    fun guardarRutaSeleccionadaId(id: String?) {
        if (id == null) {
            prefs.edit().remove("rutaSeleccionadaId").apply()
        } else {
            prefs.edit().putString("rutaSeleccionadaId", id).apply()
        }
    }

    fun rutaSeleccionadaId(): String? = prefs.getString("rutaSeleccionadaId", null)

    fun borrar() = prefs.edit().clear().apply()

    private companion object {
        const val NOMBRE = "ruteta_sesion"
    }
}
