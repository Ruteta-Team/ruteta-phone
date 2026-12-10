# Activitats

Quan s'obre el perfil, [ProfileScreen](../../ui/screens/ProfileScreen.kt) demana les activitats del compte amb la sessió iniciada. El flux és `ProfileScreen → ProfileActivitiesViewModel → RemoteProfileActivityRepository → GET /api/v1/activities`.

1. [ActivityApiService](ActivityApiService.kt) usa el token d'accés de Ruteta de la sessió desada. Si l'API respon amb un 401, l'autenticador compartit pot renovar la sessió i repetir la petició una vegada. El temps màxim d'espera de lectura és de 90 segons per permetre que es desperti la base de dades.
2. [RemoteProfileActivityRepository](RemoteProfileActivityRepository.kt) llegeix la resposta com una llista de [RemoteActivitySummary](RemoteActivitySummary.kt). El servidor retorna fins a 500 resums, del més recent al més antic. Una resposta `200` amb `[]` indica que no hi ha activitats. En cas d'error HTTP, el repositori conserva l'estat i, si hi són, el codi i el `traceId`.
3. [ProfileActivitiesViewModel](../../ui/viewmodel/ProfileActivitiesViewModel.kt) exposa els estats de càrrega, resultat i error. El perfil mostra les activitats retornades, un missatge si la llista és buida o un botó per tornar-ho a provar si la petició falla.

El perfil formata `startedAt` amb `Fmt.activityDate` a partir dels mil·lisegons Unix i mostra les durades actives, que l'API retorna en segons. El recompte i el resum setmanal es calculen amb els resums rebuts. Si la llista arriba al límit, el recompte mostra «500+» i el resum setmanal pot ser parcial.

La llista retorna resums sense punts GPS ni mostres de pols. El detall complet es consulta amb `GET /api/v1/activities/{id}`, que encara no està connectat al perfil.

## Pujada des del mòbil i el rellotge

`SyncScheduler` programa la cua amb WorkManager quan hi ha xarxa. `SyncWorker` crea el client autenticat i executa `ActivitySyncQueue` amb `RemoteActivityUploader`, definit actualment al mateix fitxer `sync/SyncWorker.kt`.

La cua llegeix les activitats `PENDING` de Room, tant `PHONE` com `WEAR`. Durant la pujada passen a `SYNCING`. Cada petició fa `PUT /api/v1/activities/{id}` amb el mateix UUID local per permetre reintents sense duplicats.

`ActivityUploadRequest.kt` defineix el cos de la petició. Inclou origen, tipus, dates Unix en mil·lisegons, durada activa en mil·lisegons, distància activa en metres i punts GPS amb seqüència i índex de tram. Les activitats del rellotge també inclouen les mostres de pols. Les del mòbil ometen aquest camp.

### Tipus d'activitat

L'app, Room i l'API fan servir els mateixos noms: `RUNNING` i `WALKING`. `ActivityType.toUploadApiValue()` envia aquests mateixos noms. L'API també accepta `CYCLING`, que l'app encara no té (està comentat a la funció).

Des del script `0005` del backend (10-12-2026), l'API rebutja amb un 400 els noms antics (`CARRERA`, `EXCURSION` i `CAMINAR`) i qualsevol valor en minúscules. Fins al commit `d577eff` l'app enviava `CARRERA` i `EXCURSION`. Com que un 400 és un error permanent, aquelles activitats quedaven en `FAILED`. `SyncWorker` les torna a `PENDING` una sola vegada per instal·lació (`ActivityDao.requeueRejectedWith400`), i el Logcat (`RUTETA_SYNC`) diu quantes.

La lectura local continua admetent els noms antics mitjançant `ActivityType.fromStored()`, també els que arriben del rellotge (`CARRERA` i `EXCURSION`). Un tipus absent o desconegut es tracta com a `WALKING`.

### Resultats i reintents

- Una resposta 200 o 201 amb el mateix identificador confirma la pujada i marca l'activitat com a `SYNCED`.
- Si falta la confirmació de l'identificador, la cua manté l'activitat pendent.
- Els HTTP 401, 403, 408, 429 i 5xx es reintenten amb espera creixent de WorkManager.
- La resta d'errors HTTP es marquen com a permanents amb estat `FAILED`.
- Les excepcions durant la pujada es tracten com a temporals. La cancel·lació retorna l'activitat a `PENDING`.
- Sense token d'accés desat, el worker demana un reintent.
- La cua incrementa `attempts` i desa l'error. Una pujada confirmada deixa `lastError` a null.

### Consentiment de salut temporal

En compilacions depurables, abans de pujar una activitat del rellotge amb pols, el worker envia `PUT /api/v1/consentimientos/salud` amb `otorgado = true`. Si aquesta petició falla, la pujada queda pendent per reintentar-la. Aquest comportament és un bypass temporal per a les proves.

El backend només desa el pols amb consentiment de salut. Atorgar-lo després d'una pujada no recupera les mostres que el servidor ja havia omès. Repetir el PUT de l'activitat amb el mateix UUID tampoc modifica el registre existent.

## Limitacions i verificació

- Encara falta la pantalla de consentiment de salut.
- Les activitats que el simulador havia marcat com a `SYNCED` no tornen automàticament a la cua real.
- El perfil consulta el backend i no mostra les activitats locals pendents de pujar.
- El detall d'activitat i el seu mapa encara requereixen connectar l'endpoint de detall.
- La compilació debug ha passat i la consulta d'activitats del perfil s'ha verificat al dispositiu. La pujada completa del rellotge amb pols encara necessita comprovació al backend.

El contracte vigent és `../ruteta-back/metodos_api.md`, relatiu a l'arrel del projecte Android. Vegeu l'apartat «Actividades».
