package cat.ruteta.phone.data.fotos

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import cat.ruteta.phone.sync.SyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Foto de portada de cada ruta y actividad: una de las fotos de sus waypoints, o ninguna.
 *
 * La portada buena es la del servidor. Aquí se guarda una copia para que la tarjeta la muestre sin
 * esperar a la red, y también los cambios que el servidor todavía no ha recibido (pendientes).
 *
 * El valor es la URL relativa de la foto («/api/v1/photos/31»), la misma que usa FotoRuteta.
 */
object Portadas {
    private const val PREFS = "ruteta_portadas"
    private const val PREFS_PENDIENTES = "ruteta_portadas_pendientes"

    /** Valor pendiente que significa «quitar la portada». Los demás son el id de la foto. */
    const val QUITAR = -1L

    private var prefs: SharedPreferences? = null
    private var prefsPendientes: SharedPreferences? = null
    private val _urls = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Clave con la que se guarda la portada de una ruta o actividad. */
    fun clave(owner: PoiOwner): String = when (owner) {
        is PoiOwner.Route -> "route:${owner.remoteId}"
        is PoiOwner.Activity -> "activity:${owner.id}"
    }

    /** Lo contrario de clave(): a qué ruta o actividad corresponde. */
    fun owner(clave: String): PoiOwner? = when {
        clave.startsWith("route:") -> clave.removePrefix("route:").toLongOrNull()?.let(PoiOwner::Route)
        clave.startsWith("activity:") -> PoiOwner.Activity(clave.removePrefix("activity:"))
        else -> null
    }

    /**
     * Portadas conocidas (clave → URL), para que las tarjetas se actualicen solas cuando cambian.
     * La primera llamada lee las que se guardaron en sesiones anteriores.
     */
    fun observe(context: Context): StateFlow<Map<String, String>> {
        init(context)
        return _urls.asStateFlow()
    }

    /** URL de la portada de owner dentro de un mapa de observe(), o null si no tiene. */
    fun urlEn(mapa: Map<String, String>, owner: PoiOwner): String? = mapa[clave(owner)]

    /** Guarda la portada elegida (o null para quitarla) y la deja pendiente de enviar. */
    @Synchronized
    fun elegir(context: Context, owner: PoiOwner, foto: RemotePhoto?) {
        init(context)
        val clave = clave(owner)
        prefsPendientes?.edit()?.putLong(clave, foto?.id ?: QUITAR)?.apply()
        guardar(clave, foto?.url)
    }

    /**
     * true si owner no tiene portada ni hay un cambio de portada esperando a llegar al servidor.
     * Se usa para poner como portada la primera foto que se sube.
     */
    @Synchronized
    fun sinPortada(context: Context, owner: PoiOwner): Boolean {
        init(context)
        val clave = clave(owner)
        return _urls.value[clave] == null && prefsPendientes?.contains(clave) != true
    }

    /** Cambios que el servidor aún no ha recibido: clave → id de la foto, o QUITAR. */
    @Synchronized
    fun pendientes(context: Context): Map<String, Long> {
        init(context)
        return prefsPendientes?.all.orEmpty().mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()
    }

    /**
     * El servidor ha contestado a un cambio pendiente. Si lo ha rechazado, se quita también del
     * móvil. Si mientras tanto el usuario ha elegido otra cosa, no se toca: sigue pendiente.
     */
    @Synchronized
    fun resuelta(clave: String, valor: Long, aceptada: Boolean) {
        if (prefsPendientes?.getLong(clave, 0L) != valor) return
        prefsPendientes?.edit()?.remove(clave)?.apply()
        if (!aceptada) guardar(clave, null)
    }

    /**
     * Portada que ha devuelto el servidor, o null si no tiene. Manda siempre el servidor, salvo
     * que haya un cambio hecho en este móvil que todavía no le ha llegado.
     */
    @Synchronized
    fun desdeServidor(owner: PoiOwner, url: String?) {
        val clave = clave(owner)
        if (prefsPendientes?.contains(clave) == true) return
        guardar(clave, url?.ifBlank { null })
    }

    /** Guarda (o borra, con url = null) la copia local y avisa a las tarjetas. */
    private fun guardar(clave: String, url: String?) {
        prefs?.edit()?.apply { if (url == null) remove(clave) else putString(clave, url) }?.apply()
        _urls.update { if (url == null) it - clave else it + (clave to url) }
    }

    /** Lee las portadas guardadas la primera vez que se usan. MainActivity la llama al arrancar. */
    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val app = context.applicationContext
        val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefsPendientes = app.getSharedPreferences(PREFS_PENDIENTES, Context.MODE_PRIVATE)
        prefs = p
        _urls.value = p.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
    }
}

/** Elegir o quitar la portada de una ruta o actividad entre las fotos de sus waypoints. */
class PortadaRepository(private val context: Context) {
    private val api get() = FotosNetworkClient.servicio(context)

    /**
     * Pone foto como portada de owner, o la quita si foto es null. Se ve al momento en el móvil y
     * SyncWorker la envía al servidor en cuanto hay conexión.
     */
    fun elegir(owner: PoiOwner, foto: RemotePhoto?) {
        Portadas.elegir(context, owner, foto)
        SyncScheduler.schedule(context)
    }

    /**
     * Si owner todavía no tiene portada, la foto que se acaba de subir pasa a serlo. Así una ruta o
     * actividad con fotos enseña portada sin que nadie tenga que elegirla. Si el usuario la quita
     * con la estrella, no vuelve a ponerse sola hasta que suba otra foto.
     */
    fun primeraFoto(owner: PoiOwner, foto: RemotePhoto) {
        if (Portadas.sinPortada(context, owner)) elegir(owner, foto)
    }

    /** Envía los cambios pendientes. La llama SyncWorker. Retorna true si hay que reintentarlo. */
    suspend fun enviarPendientes(): Boolean {
        var reintentar = false
        for ((clave, valor) in Portadas.pendientes(context)) {
            val owner = Portadas.owner(clave) ?: continue
            try {
                llamar { enviar(owner, valor) }
                Portadas.resuelta(clave, valor, aceptada = true)
            } catch (e: ErrorFotos) {
                Log.w("RUTETA_PORTADA", "El servidor no ha desat la portada (${e.estado} ${e.codigo})")
                // 400: la foto no es de esa ruta. 403: no es suya. 404: ya no existe. Reintentar no
                // lo arreglaría. Sin conexión, 401, 429 y 5xx sí se reintentan.
                if (e.estado == 400 || e.estado == 403 || e.estado == 404) {
                    Portadas.resuelta(clave, valor, aceptada = false)
                } else {
                    reintentar = true
                }
            }
        }
        return reintentar
    }

    /** Una llamada a la API: PUT con el id de la foto o DELETE para quitarla. */
    private suspend fun enviar(owner: PoiOwner, valor: Long) {
        when (owner) {
            is PoiOwner.Route ->
                if (valor == Portadas.QUITAR) api.deleteRouteCover(owner.remoteId)
                else api.setRouteCover(owner.remoteId, CoverRequest(valor))
            is PoiOwner.Activity ->
                if (valor == Portadas.QUITAR) api.deleteActivityCover(owner.id)
                else api.setActivityCover(owner.id, CoverRequest(valor))
        }.cuerpo()
    }
}
