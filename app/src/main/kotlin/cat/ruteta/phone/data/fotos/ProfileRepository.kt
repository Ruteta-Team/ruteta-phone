package cat.ruteta.phone.data.fotos

import android.content.Context
import android.net.Uri
import cat.ruteta.phone.data.SesionStore

/**
 * Perfil del usuario en la API: consultarlo, cambiar el nombre completo y subir o quitar la foto
 * de perfil. Cada cambio de nombre se guarda también en el móvil, para que se vea igual al volver
 * a abrir la app.
 */
class ProfileRepository(private val context: Context) {
    private val api get() = FotosNetworkClient.servicio(context)
    private val sesion = SesionStore(context)

    suspend fun get(): RemoteProfile = llamar { api.profile().cuerpo() }.also(::recordar)

    suspend fun updateName(nombreCompleto: String): RemoteProfile =
        llamar { api.updateProfile(ProfileNameRequest(nombreCompleto.trim())).cuerpo() }.also(::recordar)

    /** Prepara la foto igual que las de los puntos de interés y la pone como foto de perfil. */
    suspend fun uploadPhoto(uri: Uri): RemoteProfile {
        val jpeg = PreparadorFotos.prepararJpeg(context, uri)
        return llamar { api.uploadProfilePhoto(PoiRepository.parteFoto(jpeg)).cuerpo() }.also(::recordar)
    }

    /** Quita la foto propia: vuelve la de Google. */
    suspend fun deletePhoto(): RemoteProfile = llamar { api.deleteProfilePhoto().cuerpo() }.also(::recordar)

    private fun recordar(perfil: RemoteProfile) = sesion.actualizarPerfil(perfil.nombreCompleto, perfil.fotoPerfilUrl)
}
