# Ruteta

Ruteta és una aplicació per planificar rutes de senderisme i córrer per Mallorca.

## Mòduls

- `app`: aplicació Android.

## Documentació

- Registre i inici de sessió amb Google i l'API de Ruteta: [`app/src/main/kotlin/cat/ruteta/phone/auth/README.md`](app/src/main/kotlin/cat/ruteta/phone/auth/README.md).
## Compilar i executar

- Android: `./gradlew :app:assembleDebug`
- Desktop: `./gradlew :desktopApp:run`
- Tests compartits JVM: `./gradlew :shared:jvmTest`
- Tests Android host: `./gradlew :shared:testAndroidHostTest`
