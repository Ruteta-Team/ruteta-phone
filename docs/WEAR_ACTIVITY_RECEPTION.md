# Recepció d'activitats de Wear OS al mòbil

El paquet [`cat.ruteta.phone.wear`](../app/src/main/kotlin/cat/ruteta/phone/wear)
recupera les activitats que el rellotge publica a la Data Layer, les importa a
Room i publica una confirmació (ACK) que el rellotge pot recuperar més tard.

## Estat i contracte

Implementació del mòbil a `feature/watchSync`, amb comentaris nous en català.
Límit acordat amb l'usuari: **16 MiB (16.777.216 bytes)** de JSON UTF-8 per activitat.
S'ha contrastat amb `RouteTransferProtocol` i `WearRoutePhoneTransport` del projecte
del rellotge: coincideixen el límit, les rutes, la clau de l'Asset i els camps de l'ACK.

- Entrada: `/ruteta/activities/v1/<uuid>`, Asset amb clau `payload`.
- Sortida: `/ruteta/activity-acks/v1/<uuid>`, DataMap amb `activityId: String` i `schemaVersion: Int`.
- L'ACK confirma la persistència al mòbil. L'estat de pujada al servidor és independent.
- Es conserven els ACK reals. Cal acordar-ne la neteja abans d'ampliar el desplegament.

## Flux i responsabilitats

```mermaid
flowchart TD
    A["DataItem del rellotge"] --> B["WearActivityListenerService"]
    B --> C["WearReceiveScheduler"]
    D["MainActivity: recuperació en obrir"] --> C
    C --> E["WearActivityReceiveWorker"]
    E --> F["WearActivityReconciler: consulta persistent"]
    F --> G["WearActivityReceiver: lectura limitada"]
    G --> H["ActivityRepository + WearActivityImporter"]
    H --> I["Transacció Room"]
    I --> J{"Accepted"}
    J -->|Sí| K["DataItem ACK persistent"]
    J -->|No| L["Diagnòstic amb UUID i motiu"]
```

| Classe | Funcions principals | Responsabilitat |
| --- | --- | --- |
| `WearTransferProtocol` | `activityId` | Rutes, clau de l'Asset, límit en bytes i comprovació del UUID canònic de la ruta. |
| `WearPayloadReader` | `read` | Llegeix per blocs, rebutja el primer byte que supera el límit i exigeix UTF-8 vàlid. |
| `WearActivityListenerService` | `onDataChanged` | Filtra canvis d'activitats i espera que l'encàrrec a WorkManager sigui persistent abans de retornar. |
| `WearReceiveScheduler` | `schedule` | Encadena reconciliacions sense requisit de connexió a Internet. Un canvi durant una lectura provoca una passada posterior. |
| `WearActivityReceiveWorker` | `doWork` | Construeix les dependències de producció i demana reintents quan cal. |
| `WearActivityReconciler` | `reconcile`, `openAsset`, `publishAcknowledgment` | Consulta DataItems persistits, obre i tanca els recursos dels Assets i publica l'ACK. |
| `WearActivityReceiver` | `receive` | Coordina lectura, importació i confirmació, amb funcions injectades per provar errors. |
| `ActivityRepository` | `importCompleted` | Reutilitza la base real i programa la cua de pujada després d'una importació acceptada. |
| `WearActivityImporter` | `importCompleted` | Valida el contracte i el UUID esperat abans de la transacció. Reutilitza la comprovació de duplicats i conflictes existent. |
| `ActivitySyncQueue` | `uploadPending` | Executa només les activitats que admet l'uploader, abans de canviar-ne l'estat. |
| `SyncWorker` | `doWork` | Adapta el resultat de la cua a WorkManager. |
| `ActivityUploader` | `supports`, `upload` | Punt d'extensió per a l'API real, incloent-hi les mostres de pols. |
| `FakeActivityUploader` | `upload` | Manté el flux PHONE i rebutja WEAR també si s'invoca directament. |

La lectura, l'anàlisi del JSON i la persistència de recepció s'executen a
`Dispatchers.IO`. El worker recupera els elements amb `DataClient.getDataItems`;
no depèn que el buffer del callback continuï viu.

### Planificació i vida dels recursos

- El manifest registra el servei per a `DATA_CHANGED` sota el prefix d'activitats.
  El servei espera fins a 10 segons que WorkManager accepti l'encàrrec. L'obertura
  de `MainActivity` també programa una passada per recuperar elements pendents.
- WorkManager utilitza el nom `ruteta-wear-receive` i la política
  `APPEND_OR_REPLACE`. El reintent té un retard exponencial inicial de 30 segons.
- El reconciliador accepta el `payload` com a Asset directe o dins un `DataMap`.
  Tanca el flux i allibera tant la resposta de l'Asset com el buffer de la consulta.
  El lector comprova el límit sobre els bytes abans de descodificar el JSON.

### Resultats i diagnòstic

| Cas | Comportament |
| --- | --- |
| `Accepted`, inclòs un reenviament idèntic | Publica el mateix ACK urgent a la Data Layer. `ACK_STORED` indica que `putDataItem` ha acabat correctament. El lliurament al rellotge és posterior. |
| `INVALID_PATH`, `MISSING_ASSET`, `TOO_LARGE`, `INVALID_UTF8` | Registra el motiu i continua amb el següent element. |
| `InvalidPayload`, `UnsupportedVersion`, `ConflictingActivity` | L'importador rebutja l'activitat i el reconciliador continua sense publicar un ACK nou. Un UUID del JSON diferent del de la ruta dona `InvalidPayload`. |
| Excepció de consulta, lectura, persistència o publicació | WorkManager torna a executar la reconciliació. Si l'error afecta un element concret, la passada actual continua amb la resta. |
| `PLAY_SERVICES_UNAVAILABLE` | El worker acaba amb `Result.failure()`. Un nou canvi o una nova obertura de l'app pot programar una altra passada. |

Per seguir una recepció al mòbil, filtra Logcat per `RutetaWearReceive` i cerca
l'UUID de l'activitat. Els errors de planificació del servei es registren amb
`reason=ENQUEUE_<tipus>`. La cancel·lació del worker es propaga a WorkManager.

Si el procés mor després del commit i abans de l'ACK, la següent reconciliació
reimporta el mateix contingut i torna a publicar el mateix ACK. No sobreescriu
l'estat de pujada d'una activitat ja importada. Un conflicte no publica un ACK nou;
un ACK anterior del contingut acceptat continua conservat.

## Revisió del diff per etapes

1. **Protecció de la cua i extensió de l'uploader**
   - `sync/ActivityUploader.kt`, `FakeActivityUploader.kt`, `ActivitySyncQueue.kt` i `SyncWorker.kt`.
   - `supports` admet PHONE per defecte. El simulador no consumeix activitats WEAR,
     encara que ja hi hagués un worker programat.
   - `upload` rep activitat, GPS i pols. El flux PHONE conserva la simulació actual.
2. **Recepció i persistència**
   - Classes noves de `wear/`, servei al manifest i reconciliació a `MainActivity`.
   - Wearable passa de `debugImplementation` a `implementation`.
   - S'afegeix `kotlinx-coroutines-play-services` amb la mateixa versió de coroutines del projecte.
   - `ActivityRepository.importCompleted` i `WearActivityImporter.importCompleted`
     accepten el UUID esperat del transport.
3. **Comprovacions executables**
   - `debug/WearReceiveChecks.kt`, invocat pel receptor de proves existent.
   - Es manté la prova de migració v1 a v2.
   - No s'ha modificat el fixture JSON que ja estava preparat a l'índex de Git.

Els fitxers nous es poden revisar directament a Android Studio. `git diff` només
mostra els fitxers seguits; `git status --short` mostra també els nous.

## Validació feta el 30/11/2026

Verificat en un Motorola edge 30 neo:

- Compilació debug i release correctes. Recompilació debug final amb les noves proves.
- Sincronització Gradle correcta; inspeccions dels fitxers nous sense errors de compilació.
- Migració Room v1 a v2: es conserven les dades antigues i els camps nous esperats.
- Importació repetida: una activitat, quatre punts GPS, dos segments i dues mostres de pols.
- Fallada sintètica de publicació de l'ACK després del commit; reobertura de Room
  i reintent acceptat sense duplicació.
- Payload malformat, coordenades invàlides, versió incompatible, UTF-8 invàlid,
  UUID de ruta diferent i contingut conflictiu: sense ACK nou ni canvis a les dades.
- Lectura d'un flux sintètic gran: s'atura exactament a 16 MiB + 1 byte.
- Cua de pujada amb una activitat PHONE i una WEAR: PHONE es processa;
  WEAR continua PENDING amb zero intents.
- Publicació real a Play Services del mateix ACK sintètic dues vegades:
  una única entrada consultable amb UUID i versió correctes.

Les proves fan servir una base temporal i UUID aleatoris. Només s'elimina
l'ACK sintètic creat per la prova. No publiquen un DataItem d'activitat de
producció ni escriuen activitats sintètiques a `ruteta_room.db`.

### Comprovacions pendents

Encara no s'ha verificat una activitat real completa des del rellotge fins a la
base de producció del mòbil. La coincidència del codi del protocol i la prova
d'ACK local no substitueixen aquesta comprovació.

La prova sense Internet tampoc es dona per verificada: en el primer intent
`svc data disable` va deixar una xarxa cel·lular INTERNET activa, comprovada amb
`dumpsys connectivity`. Es va restaurar Wi-Fi i dades mòbils. Cal repetir-la
comprovant l'absència d'una xarxa d'Internet, amb Bluetooth entre dispositius actiu.

Cal mesurar el JSON d'una activitat llarga real al rellotge i comprovar que
l'exportador respecta el límit compartit; la prova del mòbil utilitza un flux sintètic.

## Procediment reproduïble

Des de l'arrel del projecte, amb el número de sèrie del mòbil:

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleRelease
$phoneSerial = "<serial-mobil>"
android run app/build/outputs/apk/debug/app-debug.apk --device=$phoneSerial
adb -s $phoneSerial shell am broadcast -a cat.ruteta.debug.IMPORT_WEAR -n cat.ruteta.phone/cat.ruteta.phone.debug.WearImportProbeReceiver
adb -s $phoneSerial logcat -d -s RutetaWearImport:V RutetaWearReceiveProbe:V
```

El receptor de proves només existeix a debug i requereix `android.permission.DUMP`.
El resultat esperat són els missatges PASS de migració, lectura limitada,
persistència/reintents, cua i disponibilitat del DataItem ACK. Un FAIL requereix revisió.

Per completar la prova amb el rellotge:

1. Instal·lar els dos APK amb `applicationId=cat.ruteta.phone` i el mateix certificat,
   en un únic mòbil i rellotge emparellats.
2. Finalitzar una activitat real. Buscar `RutetaWearReceive` al log del mòbil i
   inspeccionar `ruteta_room.db` amb Database Inspector.
3. Comprovar una sola fila d'activitat, tots els punts i les mostres de pols,
   `source=WEAR`, `syncStatus=PENDING` i `attempts=0`.
4. Amb l'agent del rellotge, reenviar exactament el mateix UUID i JSON. Comprovar
   els mateixos recomptes i el mateix ACK. La publicació del rellotge a Play Services
   per si sola no és una confirmació de recepció.
5. Desconnectar i reconnectar els dispositius. Verificar que el rellotge pot
   recuperar l'ACK persistent i que elimina el seu DataItem d'activitat quan correspon.
6. Repetir sense Internet al mòbil i amb Bluetooth disponible. Comprovar primer
   la xarxa activa; restaurar la connectivitat inicial al final.
7. Provar una activitat amb payload invàlid i un reenvíament conflictiu. No s'han
   d'alterar les dades anteriors ni publicar confirmacions noves d'èxit.

## Connexió futura amb el backend

La implementació real d'`ActivityUploader` haurà d'admetre WEAR explícitament,
enviar GPS i pols, associar l'activitat al compte autenticat i usar l'UUID com a
clau d'idempotència. Només la resposta confirmada del servidor ha de retornar
`UploadResult.Success` i permetre passar a SYNCED.

## Best Practices and Security Alignment Update: entrada Data Layer

- **Àrea:** abast del servei exportat i validació de les dades d'entrada.
- **Prioritat:** alta per a la integritat de la recepció.
- **Acció:** es reutilitza el servei IPC de Play Services, amb filtre DATA_CHANGED
  limitat al prefix d'activitats. No s'afegeix un Binder propi ni es redirigeixen Intents.
- **Abast:** `AndroidManifest.xml`, dependències Wearable/coroutines, classes de
  `wear/`, `MainActivity`, repositori/importador, cua/uploader i proves debug.
- **Validació:** UUID de ruta i JSON, versió, UTF-8 estricte i límit abans de carregar
  tot l'Asset; logs de producció amb UUID i motiu, sense traçats GPS ni mostres.
- **Mecanisme d'accés:** l'interlocutor local és Play Services, no l'APK del rellotge.
  S'utilitza l'autenticació del `WearableListenerService` de la biblioteca i la
  identitat d'aplicació/certificat de Data Layer; un permís de signatura propi de
  Ruteta al servei impediria l'accés de Play Services.

Diff del punt d'entrada exportat:

```diff
--- a/app/src/main/AndroidManifest.xml
+++ b/app/src/main/AndroidManifest.xml
@@ -26,6 +26,19 @@
             </intent-filter>
         </activity>
 
+        <!-- Entrada de Play Services: WearableListenerService valida el remitent IPC. -->
+        <service
+            android:name="cat.ruteta.phone.wear.WearActivityListenerService"
+            android:exported="true">
+            <intent-filter>
+                <action android:name="com.google.android.gms.wearable.DATA_CHANGED" />
+                <data
+                    android:scheme="wear"
+                    android:host="*"
+                    android:pathPrefix="/ruteta/activities/v1/" />
+            </intent-filter>
+        </service>
+
         <service
             android:name="cat.ruteta.phone.gps.LocationTrackingService"
             android:foregroundServiceType="location"
```

Referències: [esdeveniments Data Layer](https://developer.android.com/training/wearables/data/events),
[Assets i sincronització](https://developer.android.com/training/wearables/data/sync),
[DataClient](https://developers.google.com/android/reference/com/google/android/gms/wearable/DataClient).
