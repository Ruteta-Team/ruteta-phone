package cat.ruteta.phone.data

/**
 * Usuario registrado en Ruteta.
 *
 * @property name nombre real, tomado de la cuenta de Google.
 * @property username nombre de usuario elegido en el registro, SIN la "@".
 * @property email correo de la cuenta de Google (identifica al usuario).
 */
data class UserProfile(
    val name: String,
    val username: String,
    val email: String,
) {
    /** Nombre de usuario tal y como se muestra: "@usuario". */
    val handle: String get() = "@$username"

    /** Primer nombre, para saludos. */
    val firstName: String get() = name.trim().substringBefore(' ')

    /** Iniciales para el avatar: primera letra del nombre + primera del último apellido. */
    val initials: String
        get() {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val letters = when {
                parts.size >= 2 -> parts.first().take(1) + parts.last().take(1)
                parts.size == 1 -> parts.first().take(2)
                else -> username.take(2)
            }
            return letters.uppercase()
        }
}
