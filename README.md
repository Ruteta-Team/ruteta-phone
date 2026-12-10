# Ruteta

Ruteta és una aplicació per planificar rutes de senderisme i córrer per Mallorca.

## Mòduls

- `app`: aplicació Android.

## Documentació

- Registre i inici de sessió amb Google i l'API de Ruteta: [`app/src/main/kotlin/cat/ruteta/phone/auth/README.md`](app/src/main/kotlin/cat/ruteta/phone/auth/README.md).
- Punts d'interès, fotos i perfil: [`app/src/main/kotlin/cat/ruteta/phone/data/fotos/README.md`](app/src/main/kotlin/cat/ruteta/phone/data/fotos/README.md).
## Textos en castellà pendents de traduir

Revisió del 9 de desembre de 2026. Els diàlegs de confirmar la finalització, tancar sessió i guardar una ruta ja estan en català. Queden els missatges següents, mostrats com a errors, avisos o notificacions. No s'inclouen comentaris, logs ni noms interns.

Les rutes següents són relatives a `app/src/main/kotlin/cat/ruteta/phone/`.

| Fitxer | Textos pendents |
| --- | --- |
| `auth/AuthViewModel.kt` | «Esta cuenta de Google (…) aún no está registrada. Regístrate primero.»; «Ese nombre de usuario ya está en uso. Prueba con otro.»; «Ha pasado demasiado tiempo. Vuelve a elegir tu cuenta de Google.»; «Error inesperado: …». |
| `auth/GoogleAuthClient.kt` | «No hay ninguna cuenta de Google disponible en este dispositivo.»; «No se pudo conectar con Google. Inténtalo de nuevo.»; «Error inesperado: …»; «Tipo de credencial no soportado.»; «No se pudo leer la respuesta de Google.». En depuració també: «Google cerró el selector sin devolver cuenta (…)» i «Si no lo has cancelado tú, revisa SHA-1, ID de cliente web y usuarios de prueba.». |
| `data/RutetaApi.kt` | «No se ha podido conectar con Ruteta. Revisa la conexión.». Els errors retornats pel servidor també poden arribar en castellà; cal revisar-los al backend o mapar els codis a textos locals. |
| `data/routing/RouteRepository.kt` | «El servidor devolvió una ruta vacía o incompleta.»; «Tu sesión ha caducado. Vuelve a iniciar sesión.»; «No hay un camino a pie entre los puntos. Mueve los que estén lejos de un camino.»; «La ruta es demasiado larga. Acórtala.»; «Demasiadas rutas seguidas. Espera unos segundos.»; «El servicio de rutas no está disponible. Inténtalo más tarde.»; «Error al calcular la ruta (HTTP …).»; «Sin conexión con el servidor de rutas.»; «Error de red al conectar con el servicio de rutas.»; «Error inesperado al calcular la ruta.». |
| `ui/viewmodel/RouteViewModel.kt` | «No se pudo calcular la ruta.». També pot mostrar el missatge original de l'excepció. |
| `ui/screens/MapScreen.kt` | Toasts: «¡Ruta guardada con éxito para uso offline!» i «Error al guardar la ruta: …». Botó: «Reintentar» → «Tornar-ho a provar». |
| `gps/LocationTrackingService.kt` | Errors GPS: «Permiso de ubicación revocado»; «Sin permiso de ubicación para grabar». Notificació Android: «Grabando actividad…»; canal «Grabación de actividades» i descripció «Aviso fijo mientras se graba una actividad con el GPS». |

### Altres textos visibles i d'accessibilitat

- `MapScreen.kt`: descripció desada «Ruta detallada trazada en el mapa con OpenRouteService.» i títols generats amb «Senderismo» / «A pie». El text «Vista previa del mapa» només apareix a la previsualització.
- Les activitats i rutes de mostra encara contenen títols en castellà, com «Paseo por Son Moix», «Caminata por el Paseo Marítimo» i «Ruta de los Miradores de Valldemossa».
- Descripcions per a lectors de pantalla: «Notificaciones», «Me gusta», «Comentarios» (`FeedScreen.kt`); «Ir a mi ubicación», «Cerrar aviso» (`MapScreen.kt`); «Configuración» (`ProfileScreen.kt`); «Cerrar», «Capas del mapa» (`RecordScreen.kt`); «Volver» (`RegisterScreen.kt` i `RouteDetailScreen.kt`); «Quitar ruta del mapa» (`RouteDetailScreen.kt`); «Buscar», «Limpiar» (`SearchScreen.kt`).
- «Guardar», «Descartar», «Compartir», «Ruta marcada» i «Ruta eliminada» són formes vàlides en català i no necessiten traducció pel fet de coincidir amb el castellà.

## Compilar i executar

- Android: `./gradlew :app:assembleDebug`

## Wear OS

- [Recepció d'activitats del rellotge al mòbil](docs/WEAR_ACTIVITY_RECEPTION.md)
