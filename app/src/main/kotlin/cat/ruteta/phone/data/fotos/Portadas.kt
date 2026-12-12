package cat.ruteta.phone.data.fotos

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Foto de portada de cada ruta y actividad: una de las fotos de sus waypoints, o ninguna.
 *
 * La portada se guarda en el backend (contrato en data/waypoints/CONTRATO-foto-portada.md), pero
 * también aquí, en el móvil, por dos motivos: la tarjeta la muestra al momento sin esperar a la
 * red, y la app funciona aunque el backend todavía no tenga los endpoints de portada.
 *
 * El valor es la URL relativa de la foto («/api/v1/photos/31»), la misma que usa FotoRuteta.
 */
object Portadas {
    private const val TAG = "RUTETA_PORTADA"
    private const val PREFS = "ruteta_portadas"

    private var prefs: SharedPreferences? = null
    private val _urls = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Clave con la que se guarda la portada de una ruta o actividad. */
    fun clave(owner: PoiOwner): String = when (owner) {
        is PoiOwner.Route -> "route:${owner.remoteId}"
        is PoiOwner.Activity -> "activity:${owner.id}"
    }

    /**
     * Portadas conocidas (clave → URL), para que las tarjetas se actualicen solas cuando cambian.
     * La primera llamada lee las que se guardaron en sesiones anteriores.
     */
    fun observe(context: Context): StateFlow<Map<String, String>> {
        init(context)
        return _urls.asStateFlow()
    }

    /**
     * Valor guardado cuando el usuario ha quitado la portada a propósito. Así se distingue de
     * «todavía no se ha elegido ninguna», en que se pone sola la primera foto de los waypoints.
     */
    const val SIN_PORTADA = ""

    /** URL de la portada de owner dentro de un mapa de observe(), o null si no tiene. */
    fun urlEn(mapa: Map<String, String>, owner: PoiOwner): String? =
        mapa[clave(owner)]?.takeIf { it.isNotBlank() }

    /** true si ya se ha decidido algo (una foto o ninguna) para owner. */
    fun decidida(mapa: Map<String, String>, owner: PoiOwner): Boolean = mapa.containsKey(clave(owner))

    /** Guarda la portada en el móvil. url = null significa que el usuario la ha quitado. */
    fun guardarLocal(context: Context, owner: PoiOwner, url: String?) {
        init(context)
        val clave = clave(owner)
        val valor = url ?: SIN_PORTADA
        prefs?.edit()?.putString(clave, valor)?.apply()
        _urls.update { it + (clave to valor) }
    }

    /**
     * Portada que ha devuelto el servidor al descargar una ruta. Solo se usa si viene informada:
     * un null puede querer decir que el backend aún no tiene el campo, y no debe borrar la
     * portada que el usuario eligió en el móvil.
     */
    fun desdeServidor(owner: PoiOwner, url: String?) {
        if (url.isNullOrBlank()) return
        val clave = clave(owner)
        prefs?.edit()?.putString(clave, url)?.apply()
        _urls.update { it + (clave to url) }
        Log.d(TAG, "Portada del servidor per a $clave")
    }

    /** Lee las portadas guardadas la primera vez que se usan. */
    @Synchronized
    private fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        val guardadas = p.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
        // Las que hayan llegado del servidor antes de inicializar tienen prioridad.
        _urls.update { guardadas + it }
    }
}

/**
 * Elegir o quitar la portada de una ruta o actividad entre las fotos de sus waypoints.
 * Se guarda primero en el móvil y después se avisa al backend.
 */
class PortadaRepository(private val context: Context) {
    private val api get() = FotosNetworkClient.servicio(context)

    /**
     * Pone foto como portada de owner, o la quita si foto es null.
     *
     * Retorna true si el servidor la ha guardado. Si el backend aún no tiene el endpoint (404 o
     * 405) o no hay conexión, retorna false, pero la portada queda guardada en el móvil y la
     * tarjeta ya la muestra.
     */
    suspend fun elegir(owner: PoiOwner, foto: RemotePhoto?): Boolean {
        Portadas.guardarLocal(context, owner, foto?.url)
        return try {
            llamar {
                when (owner) {
                    is PoiOwner.Route ->
                        if (foto == null) api.deleteRouteCover(owner.remoteId)
                        else api.setRouteCover(owner.remoteId, CoverRequest(foto.id))
                    is PoiOwner.Activity ->
                        if (foto == null) api.deleteActivityCover(owner.id)
                        else api.setActivityCover(owner.id, CoverRequest(foto.id))
                }.cuerpo()
            }
            true
        } catch (e: ErrorFotos) {
            Log.w("RUTETA_PORTADA", "El servidor no ha desat la portada (${e.estado} ${e.codigo})")
            false
        }
    }

    /**
     * Si todavía no se ha decidido la portada de owner, pone la primera foto de sus waypoints
     * (solo en el móvil). Así una ruta con fotos ya enseña portada sin que nadie elija nada.
     * Cada ruta o actividad se comprueba una vez por sesión, para no pedir sus puntos de interés
     * cada vez que se pinta la tarjeta.
     */
    suspend fun portadaPorDefecto(owner: PoiOwner) {
        if (Portadas.decidida(Portadas.observe(context).value, owner)) return
        val clave = Portadas.clave(owner)
        if (!comprobadas.add(clave)) return
        try {
            val foto = PoiRepository(context).list(owner).flatMap { it.photos.orEmpty() }.firstOrNull() ?: return
            Portadas.guardarLocal(context, owner, foto.url)
        } catch (e: ErrorFotos) {
            // Sin conexión, por ejemplo: se volverá a probar la próxima vez que se abra la app.
            comprobadas.remove(clave)
        }
    }

    private companion object {
        /** Rutas y actividades cuya portada por defecto ya se ha buscado en esta sesión. */
        val comprobadas: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())
    }
}
