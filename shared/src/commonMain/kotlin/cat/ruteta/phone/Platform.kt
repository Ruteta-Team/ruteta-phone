package cat.ruteta.phone

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
