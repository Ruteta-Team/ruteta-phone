package cat.ruteta.phone.data

enum class ActivityType(val label: String) {
    RUNNING("Córrer"),
    WALKING("Caminar"),
    CYCLING("Ciclisme");
    companion object {
        /** Conserva la lectura de les activitats i els enviaments anteriors al canvi de noms. */
        fun fromStored(value: String?): ActivityType? = when (value) {
            "RUNNING", "CARRERA", "CORRER" -> RUNNING
            "WALKING", "HIKING", "EXCURSION", "CAMINAR" -> WALKING
            "CYCLING", "CICLISME", "CICLISMO" -> CYCLING
            else -> null
        }
    }
}
