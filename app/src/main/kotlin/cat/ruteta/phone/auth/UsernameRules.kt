package cat.ruteta.phone.auth

import java.text.Normalizer

/** Reglas del nombre de usuario y generación de una sugerencia a partir del nombre de Google. */
object UsernameRules {
    const val MIN_LENGTH = 3
    const val MAX_LENGTH = 20
    const val HINT = "Entre $MIN_LENGTH y $MAX_LENGTH caràcters: lletres, números, \".\" i \"_\"."

    /** Pasa a minúsculas y elimina todo lo que no sea a-z, 0-9, "." o "_". */
    fun sanitize(input: String): String =
        input.lowercase()
            .filter { it in 'a'..'z' || it in '0'..'9' || it == '.' || it == '_' }
            .take(MAX_LENGTH)

    /** Devuelve el mensaje de error, o `null` si el nombre de usuario es válido. */
    fun validate(username: String): String? = when {
        username.length < MIN_LENGTH -> "Ha de tenir com a mínim $MIN_LENGTH caràcters."
        username.length > MAX_LENGTH -> "Ha de tenir com a màxim $MAX_LENGTH caràcters."
        sanitize(username) != username -> "Només s'accepten lletres, números, \".\" i \"_\"."
        else -> null
    }

    /** "Edu Aguiló" -> "eduaguilo". Si el nombre no da un resultado válido, usa el correo. */
    fun suggest(name: String, email: String): String {
        val fromName = sanitize(stripAccents(name))
        if (fromName.length >= MIN_LENGTH) return fromName
        return sanitize(stripAccents(email.substringBefore('@')))
    }

    private fun stripAccents(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
}
