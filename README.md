<img src="app/src/main/res/drawable/ruteta_logo2.png" alt="Logotip de Ruteta" width="160" />

# Ruteta

Ruteta és una aplicació per planificar rutes de senderisme i córrer per Mallorca.

## Primers passos

### Requisits previs

- **Android Studio** amb suport per a Android Gradle Plugin (AGP) **9.5.3**, la versió configurada al projecte.
- **JDK 21** per executar Gradle. El projecte declara una eina Java d'Azul a `gradle/gradle-daemon-jvm.properties`. El codi Java i Kotlin es compila amb destinació JVM 11; això no substitueix el JDK necessari per executar Gradle.
- **Android SDK Platform 37**, instal·lada des de l'SDK Manager (`compileSdk` i `targetSdk` són 37).
- Un **dispositiu o emulador amb Android 9 (API 28) o superior**, d'acord amb el `minSdk` de l'aplicació.
- Connexió a Internet per descarregar les dependències durant la primera sincronització.

El repositori inclou el **Gradle Wrapper 9.6.0** (`gradlew` i `gradlew.bat`); no cal instal·lar Gradle per separat. Les versions de les dependències es mantenen a [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

### Obrir el projecte

1. Clona el repositori o descarrega'n una còpia local.
2. A Android Studio, selecciona **Open** i obre la carpeta `ruteta-phone`, que conté `settings.gradle.kts` i `gradlew`. Aquesta és l'arrel del projecte; no obris només la carpeta `app`.
3. Espera que finalitzi la sincronització de Gradle. La primera vegada es descarregaran el Gradle Wrapper i les dependències del projecte.
4. Si Android Studio demana la ubicació de l'Android SDK, selecciona la instal·lació local i comprova a l'**SDK Manager** que hi ha instal·lada l'API 37.

La ubicació local de l'SDK es desa a `local.properties`. Aquest fitxer depèn de cada ordinador i no s'ha de compartir al repositori.

### Configuració local

#### Signatura oficial de Ruteta per al desenvolupament

Per provar l'inici de sessió amb Google, instal·la la **signatura comuna oficial de l'equip** abans de compilar l'aplicació. El fitxer `debug.keystore` i la guia d'instal·lació es distribueixen en un ZIP a la carpeta privada de l'equip; no es distribueixen amb aquest repositori.

1. Obtén el ZIP de la carpeta privada de l'equip i segueix-ne la guia per instal·lar el `debug.keystore` a la carpeta `.android` del teu usuari (`%USERPROFILE%\.android` a Windows).
2. Comprova que el certificat utilitzat per a la variant `debug` té una emprempta **SHA-1** que comença i acaba amb aquests dígits:

   ```text
   98:CD:43:96:···:29
   ```

   Pots consultar-la amb `gradlew.bat :app:signingReport` a Windows o `./gradlew :app:signingReport` a macOS/Linux, des de l'arrel del projecte.

3. Torna a compilar i instal·lar l'aplicació després d'instal·lar la signatura.

Google identifica l'aplicació pel paquet (`cat.ruteta.phone`) i el certificat registrat a Google Cloud. Una clau de depuració generada automàticament en un altre ordinador no té la mateixa empremta i pot impedir l'inici de sessió. No afegeixis el keystore ni les seves contrasenyes al repositori.

#### Google i API de Ruteta

- L'identificador de client **web** de Google ja està configurat a `app/src/main/res/values/strings.xml`, al recurs `google_web_client_id`. És un identificador públic del projecte de l'equip.
- Per provar l'autenticació, utilitza un mòbil amb els serveis de Google o un emulador amb una imatge **Google Play**, i afegeix-hi un compte de Google.
- L'aplicació apunta per defecte a l'API de producció: `https://app-rutetapp-api-prd.azurewebsites.net`. Les proves de registre i les operacions de desament poden crear dades reals.
- La primera petició que necessita la base de dades pot tardar fins a un minut mentre Azure la reactiva.

Consulta la [guia d'autenticació](app/src/main/kotlin/cat/ruteta/phone/auth/README.md) per als passos de prova i els problemes habituals. El contracte vigent de l'API es manté al repositori germà: [`../ruteta-back/metodos_api.md`](../ruteta-back/metodos_api.md).

### Executar l'aplicació

1. Inicia un emulador des del **Device Manager**, o connecta un mòbil per USB amb la depuració USB activada i autoritza l'ordinador al dispositiu.
2. A Android Studio, selecciona la configuració d'execució **app** i el dispositiu de destinació.
3. Prem **Run**. Android Studio compilarà, instal·larà i obrirà l'aplicació.

També pots compilar des d'un terminal situat a l'arrel del projecte:

| Acció | Windows (PowerShell) | macOS / Linux |
| --- | --- | --- |
| Generar l'APK de depuració | `.\gradlew.bat :app:assembleDebug` | `./gradlew :app:assembleDebug` |
| Instal·lar al dispositiu connectat | `.\gradlew.bat :app:installDebug` | `./gradlew :app:installDebug` |

L'APK es genera a `app/build/outputs/apk/debug/app-debug.apk`. `assembleDebug` només compila; `installDebug` també instal·la l'aplicació, però cal obrir-la des del dispositiu.

Si la instal·lació falla perquè ja hi ha una versió signada amb un altre certificat, desinstal·la la versió anterior abans de tornar-ho a provar. La desinstal·lació esborra les dades locals de l'aplicació.

## Arquitectura

L'aplicació té un únic mòdul Android (`app`). La interfície es construeix amb Kotlin, Compose i Material 3. La navegació es defineix a `MainScaffold`, amb pantalles d'inici, mapa, gravació, biblioteca i perfil, i un flux d'autenticació.

Els paquets següents són relatius a `app/src/main/kotlin/cat/ruteta/phone/`:

| Paquet | Responsabilitat |
| --- | --- |
| `ui` i `navigation` | Pantalles, components, tema, ViewModels i navegació amb Navigation Compose. |
| `auth` | Accés amb Google Credential Manager i estat d'autenticació. |
| `data` | Repositoris, entitats i DAO de Room, sessió local i clients de l'API. |
| `data/routing`, `data/activities` i `data/fotos` | Integració remota de rutes, activitats, punts d'interès i fotografies. |
| `gps`, `recording` i `record` | Servei d'ubicació, control de la gravació, pauses i resum de l'activitat. |
| `routes` i `routes/follow` | Selecció de ruta, seguiment i càlcul del progrés sobre el traçat. |
| `sync` | Cua persistent de pujada d'activitats i execució amb WorkManager. |
| `wear` | Recepció, validació i confirmació d'activitats de Wear OS mitjançant Data Layer. |

`RutetaRoomDb` desa activitats, punts GPS, mostres de pols i rutes al mòbil. Els repositoris exposen operacions locals i remotes; els clients d'activitats i rutes utilitzen Retrofit i OkHttp. `SesionStore` conserva la sessió, i `AutenticacionRuteta` afegeix el token d'accés i coordina la renovació quan el servidor respon `401`.

## Sincronització i ús sense connexió

### Activitats del mòbil → API

La gravació desa els punts GPS a Room a mesura que arriben. Quan l'activitat queda finalitzada i pendent de pujada, es programa `SyncWorker`. El treball requereix connexió de xarxa i una sessió de Ruteta.

La cua passa per aquests estats:

```text
PENDING → SYNCING → SYNCED
              ├──→ PENDING (error temporal: reintent)
              └──→ FAILED  (error permanent)
```

La pujada envia l'activitat amb el seu identificador estable. Només es marca `SYNCED` quan l'API respon `200` o `201` i confirma el mateix identificador. Els errors temporals retornen l'activitat a `PENDING`; WorkManager aplica una espera exponencial a partir de 30 segons. Les dades i el treball programat persisteixen entre tancaments de l'aplicació i reinicis, tot i que Android decideix quan executar el treball.

### Wear OS → mòbil → API

El rellotge transfereix activitats acabades amb Google Play services Data Layer. El mòbil recupera els elements persistits, valida el format i desa l'activitat, els punts i el pols en una transacció de Room. Una retransmissió idèntica no duplica les dades; un contingut incompatible amb el mateix identificador es rebutja.

La confirmació (**ACK**) s'envia després d'acceptar les dades localment. Confirma la recepció al mòbil, no la pujada al servidor. Les activitats importades entren a la mateixa cua de sincronització que les del mòbil, amb origen `WEAR`.

Vegeu el [protocol i les comprovacions de recepció de Wear OS](docs/WEAR_ACTIVITY_RECEPTION.md).

### Rutes i dades locals

`SavedRouteRepository` permet desar i consultar traçats a Room sense connexió. La pujada d'una ruta i la descàrrega de rutes remotes són operacions explícites del repositori; no utilitzen la cua d'activitats. La descàrrega desa el detall complet de cada ruta per consultar-lo localment. Eliminar una ruta amb `deleteRoute` en aquest repositori elimina la còpia local.

Disposar del traçat local no implica haver descarregat la cartografia del mapa. El càlcul de rutes noves i les operacions amb l'API necessiten connexió.

### Consideracions de desenvolupament

- El worker real utilitza `RemoteActivityUploader`; el simulador `FakeActivityUploader` continua al codi, però no és el que instancia `SyncWorker`.
- Actualment, en compilacions de depuració, el worker activa automàticament el consentiment de salut abans de pujar una activitat del rellotge amb pols. És un comportament temporal de proves; el contracte del backend exigeix consentiment de salut per conservar aquestes mostres.
- La guia d'autenticació encara descriu la renovació de sessió com a pendent, però els clients de rutes i activitats ja utilitzen `AutenticacionRuteta`. Cal tenir present aquesta diferència en consultar la guia.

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

## Wear OS

- [Recepció d'activitats del rellotge al mòbil](docs/WEAR_ACTIVITY_RECEPTION.md)
