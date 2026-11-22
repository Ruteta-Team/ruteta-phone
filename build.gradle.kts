plugins {
    // Evita que los plugins se carguen varias veces en el classloader de cada subproyecto
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
}
