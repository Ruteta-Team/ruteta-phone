package com.example.ruteta

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform