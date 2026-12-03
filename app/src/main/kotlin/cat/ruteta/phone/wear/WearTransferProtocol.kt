package cat.ruteta.phone.wear

import java.util.UUID

/** Contracte de transport compartit amb el rellotge; independent de la versió de Room. */
internal object WearTransferProtocol {
    const val ACTIVITIES_PREFIX = "/ruteta/activities/v1/"
    const val ACKS_PREFIX = "/ruteta/activity-acks/v1/"
    const val PAYLOAD_KEY = "payload"

    // Límit acordat: el rellotge també l'ha d'aplicar abans de publicar l'Asset.
    const val MAX_PAYLOAD_BYTES = 16 * 1024 * 1024

    fun activityId(path: String?): String? {
        if (path == null || !path.startsWith(ACTIVITIES_PREFIX)) return null
        val id = path.removePrefix(ACTIVITIES_PREFIX)
        return try {
            id.takeIf { UUID.fromString(it).toString().equals(it, ignoreCase = true) }
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
