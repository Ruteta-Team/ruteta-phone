# Ruteta

Ruteta és una aplicació per planificar rutes de senderisme i córrer per Mallorca.

## Mòduls

- `androidApp`: aplicació Android.
- `shared`: codi Compose Multiplatform compartit per Android i desktop.
- `desktopApp`: aplicació desktop per JVM.

## Compilar i executar

- Android: `./gradlew :androidApp:assembleDebug`
- Desktop: `./gradlew :desktopApp:run`
- Tests compartits JVM: `./gradlew :shared:jvmTest`
- Tests Android host: `./gradlew :shared:testAndroidHostTest`
