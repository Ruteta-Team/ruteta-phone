# Punts d'interès, fotos i perfil

Aquest paquet connecta l'app amb els punts d'interès de les rutes i les activitats, les seves fotos i el perfil de l'usuari (nom complet i foto de perfil).

El contracte vigent és `ruteta-docs/API-BACKEND.md`, apartats 10 i 11. El detall és a `ruteta-back/src/Ruteta.Api/Modulos/PuntosInteres/README.md` i `ruteta-back/src/Ruteta.Api/Modulos/Cuentas/README.md`.

## Fitxers

| Fitxer | Responsabilitat |
| --- | --- |
| `FotosModels.kt` | Models de la petició i de la resposta, amb els mateixos noms de camp que l'API. `PoiOwner` indica si un punt és d'una ruta o d'una activitat. |
| `FotosApi.kt` | Endpoints Retrofit i clients HTTP: un amb el token de Ruteta i una memòria cau de disc de 50 MB, i un altre sense token per a les fotos de Google. |
| `ErrorFotos.kt` | Converteix les respostes d'error i els errors de xarxa en `ErrorFotos`, amb el text que es mostra a l'usuari. El text depèn de l'estat i del `codigo` de l'API. |
| `PreparadorFotos.kt` | Prepara una foto (de la càmera o de la galeria) abans de pujar-la. |
| `FotosCamara.kt` | Fitxers temporals on l'aplicació de càmera desa les fotos fetes des de Ruteta. |
| `CargadorFotos.kt` | Descarrega les fotos i les guarda a memòria. |
| `PoiRepository.kt` | Llistar, crear i esborrar punts d'interès, i pujar i esborrar fotos. |
| `ProfileRepository.kt` | Consultar el perfil, canviar el nom complet i pujar o treure la foto de perfil. |

Components de la interfície:

| Fitxer | Responsabilitat |
| --- | --- |
| `ui/components/FotoRuteta.kt` | Mostra una foto de Ruteta reduïda a la mida necessària. |
| `ui/components/SelectorFoto.kt` | Full inferior per afegir una foto: «Fer una foto» amb la càmera o «Triar de la galeria». |
| `ui/components/SeccionPuntosInteres.kt` | Secció de punts d'interès d'una ruta o d'una activitat: llista, punt nou, fotos, visor a pantalla completa i esborrat. |
| `ui/screens/ActivityPoisScreen.kt` | Pantalla d'una activitat pujada amb els seus punts d'interès. |

## On es veuen

- **Ruta guardada** (`RouteDetailScreen`): la secció apareix sota la descripció. Només hi és a les rutes guardades a l'API, que tenen l'identificador local `remote_<id>`. Les rutes de mostra no poden tenir punts d'interès.
- **Activitat** (`ProfileScreen`, pestanya d'activitats): en tocar una activitat s'obre `ActivityPoisScreen`.
- **Perfil** (`ProfileScreen`):
  - L'avatar mostra la foto de perfil. Si no n'hi ha o encara es carrega, es veuen les inicials.
  - En tocar l'avatar s'obre el mateix full que als punts d'interès: fer una foto o triar-ne una de la galeria. Si l'usuari n'ha pujat una, també la pot treure.
  - El menú de configuració permet editar el nom complet.

## Punts d'interès

- Un punt nou es desa a la **ubicació actual**, si l'app té el permís i el GPS respon en 10 segons. Si no, en una ruta es desa a l'inici de la ruta. En una activitat cal la ubicació, perquè el resum de l'activitat no porta el recorregut.
- Cada punt porta un `clientId` UUID que es manté mentre el diàleg és obert. Si es repeteix la petició, l'API no duplica el punt.
- Només l'autor d'un punt el pot esborrar i hi pot afegir fotos (`isMine`). La pantalla amaga aquestes accions en els punts dels altres.
- Límits de l'API: 100 punts per ruta o activitat i 10 fotos per punt. A partir de 10 fotos, la pantalla ja no ofereix afegir-ne més.

## Waypoints durant la gravació (com a Wikiloc)

A la pantalla de gravació (`ActiveRecordingScreen`) hi ha el botó «Afegir waypoint» (`ui/components/BotonWaypoint.kt`). Hi és en tots els tipus d'activitat (córrer, caminar i ciclisme), tant en marxa com en pausa.

- La posició es pren **en prémer el botó** amb `gps/UbicacionPrecisa.kt`: s'usa l'última posició del GPS si té 25 m d'error o menys (el mateix límit que el recorregut) i és de fa 15 segons com a molt. Si no, es demana una posició nova i s'espera 10 segons com a màxim, amb el botó en «Buscant la posició…». Parat, el GPS no envia posicions noves, per això no n'hi ha prou de descartar les antigues. Si no s'aconsegueix, l'app avisa i no obre el diàleg.
- El diàleg demana un nom (per defecte «Waypoint N»), una descripció opcional i una foto opcional (càmera o galeria, amb `SelectorFoto`).
- Mentre es grava, l'activitat encara no és al servidor i l'API no hi accepta punts. Per això `WaypointRepository` desa el waypoint a Room, a la taula `pending_waypoints` (`data/waypoints/`). Si porta foto, la prepara en aquell moment amb `PreparadorFotos` i en desa el JPEG a `files/waypoints/<clientId>.jpg`.
- `SyncWorker`, després de pujar les activitats, executa `WaypointSyncQueue`. Per a cada waypoint amb l'activitat ja `SYNCED`:
  1. crea el punt d'interès amb el seu `clientId`, de manera que la API no el duplica si es repeteix;
  2. apunta l'id que retorna l'API (`remotePoiId`), per no tornar-lo a crear si falla la foto;
  3. puja la foto amb el seu propi `clientId`;
  4. esborra la fila i el JPEG local.
- Sense connexió, amb la sessió caducada, amb massa peticions (429) o amb un error del servidor (5xx), es torna a provar més tard. Si l'error és definitiu (400, 403, 404, 413 o el límit de punts), es descarta. Si l'activitat queda `FAILED` o s'esborra, els seus waypoints també es descarten.
- Si es descarta una gravació, Room n'esborra els waypoints, però no els JPEG. `WaypointRepository.limpiarFotosSueltas()`, que `SyncWorker` crida cada vegada, esborra les fotos de `files/waypoints/` que ja no són de cap waypoint i tenen més d'una hora.
- Si desar el waypoint falla per qualsevol motiu (per exemple, sense espai), l'app ho avisa i continua gravant.
- Un cop pujats, els waypoints es veuen a la pantalla de l'activitat del perfil (`ActivityPoisScreen`), com els altres punts d'interès.

## Fotos

- En afegir una foto, `SelectorFoto` obre un full inferior amb dues opcions. Cap de les dues demana permisos.
  - **Fer una foto**: obre l'aplicació de càmera del mòbil (`TakePicture`). La càmera desa la foto en un fitxer temporal de la memòria cau de Ruteta, compartit amb el `FileProvider` del manifest (`res/xml/rutas_fotos.xml`). El fitxer s'esborra quan la foto ja està preparada. Els fitxers que queden d'una foto que no s'ha arribat a pujar s'esborren al cap d'una hora.
  - **Triar de la galeria**: el selector de fotos del sistema (`PickVisualMedia`).
- Si Android tanca l'app mentre es fa servir la càmera, en tornar la foto arriba igualment al punt d'interès: el punt i el fitxer es guarden en l'estat de la pantalla.
- Abans de pujar-la, `PreparadorFotos`:
  - gira la foto com s'ha de veure: `ImageDecoder` ja aplica l'orientació de l'EXIF;
  - la redueix a 1920 píxels pel costat llarg;
  - pinta sobre blanc les imatges amb transparència;
  - la torna a comprimir en JPEG al 85 %. Si encara passa de 4,5 MB, baixa la qualitat fins que hi cap.

  Cal fer-ho perquè l'API treu l'EXIF dels JPEG per privacitat (és on hi ha la ubicació GPS), i amb l'EXIF es perd l'orientació. A més, la pujada passa de diversos MB a pocs centenars de KB.
- La foto es puja com a formulari `multipart/form-data`, amb els camps `file` i `clientId`.
- **Les fotos no són públiques.** `CargadorFotos` les demana a l'API amb el token, amb el client autenticat. Les fotos de perfil de Google (adreces `https://`) es demanen amb un client sense token, perquè el token de Ruteta no surti mai cap a un altre lloc.
- Cada foto es redueix en descodificar-la a la mida on es mostrarà: 300 píxels a les miniatures, 256 a l'avatar i 1920 al visor. Les fotos ja descarregades es guarden a memòria i al disc (l'API permet guardar-les un dia).

## Foto de portada

Cada ruta o activitat pot tenir com a portada una de les fotos dels seus waypoints, o cap.

- **Triar-la:** al visor d'una foto (`SeccionPuntosInteres`, en tocar una miniatura) hi ha una estrella. Si es toca, la foto passa a ser la portada; si es torna a tocar, es treu. A les miniatures, la portada es marca amb una estrella groga. 
- **Portada automàtica:** quan es puja una foto a una ruta o activitat que no té portada (ni cap canvi de portada pendent), aquesta foto passa a ser la portada. Ho fan `SeccionPuntosInteres` i `WaypointSyncQueue` (fotos dels waypoints de la gravació) amb `PortadaRepository.primeraFoto()`. Si l'usuari la treu amb l'estrella, no se'n torna a posar cap fins que no es pugi una altra foto.
- **On es veu:** a la targeta de la ruta del perfil (`UserRouteCard`) i a la capçalera del detall de la ruta (`RouteDetailScreen`), amb `ui/components/PortadaRuta.kt`. Primer es veu el mapa amb el traçat. Si es llisca cap a l'esquerra, apareix la foto de portada, i dos punts indiquen la pàgina. Sense portada, només es veu el mapa.
- **On es desa:** `PortadaRepository.elegir()` la desa al mòbil (`Portadas`), perquè la targeta la mostri de seguida, i l'apunta com a **pendent** (id de la foto, o `QUITAR`). `SyncWorker` envia els pendents amb `PUT` o `DELETE /api/v1/routes/{id}/cover` (o `/activities/{id}/cover`) i els reintenta sense connexió, amb 401, 429 o 5xx. Amb 400, 403 o 404 el canvi es descarta i també es treu del mòbil. El contracte és a `ruteta-docs/API-BACKEND.md`, apartat 10.
- **Mana el servidor:** en descarregar rutes i activitats, `Portadas.desdeServidor` aplica `coverPhotoUrl`, també quan és `null` (sense portada), llevat que hi hagi un canvi d'aquest mòbil pendent d'enviar. Així es veu en un mòbil la portada que s'ha canviat en un altre. Si s'esborra la foto o el waypoint que era portada, es treu la portada (el servidor també ho fa sol).
- **El mapa** és `ui/components/MapaEstatico.kt` (a través de `RouteMapSnippet`): un mapa amb carrers de veritat, com un Google Maps sense moure, fet amb tesel·les d'OpenStreetMap i la ruta dibuixada al damunt, amb el punt d'inici en verd i el final en vermell. Es dibuixa amb Compose, sense WebView. Abans era un WebView amb Leaflet que dins les targetes sovint no arribava a pintar el mapa i es quedava els tocs. Calcula el zoom perquè la ruta hi càpiga i només descarrega les tesel·les necessàries, amb memòria cau en memòria i a disc (`cacheDir/teselas_osm`, 20 MB). S'identifica amb una capçalera pròpia, com demana OpenStreetMap, i mostra l'atribució «© OpenStreetMap». Sense connexió es veu `RouteSketch`.

## Base de dades local i canvis de branca

Aquesta branca puja la base de dades de Room de la versió 3 a la 4 (taula `pending_waypoints`). Si després s'instal·la una versió de l'app sense aquesta taula (per exemple, una altra branca que encara no té aquests canvis), Room no sap baixar de versió i l'app es tanca en obrir-se. La base no està corrompuda. Per tornar a una versió anterior, cal esborrar les dades de l'app (Configuració > Aplicacions > Ruteta > Emmagatzematge > Esborrar dades) o desinstal·lar-la. Les activitats que ja eren al servidor no es perden. Un cop aquests canvis siguin a `dev`, totes les branques tindran la versió 4. A partir d'aquí, `fallbackToDestructiveMigrationOnDowngrade` fa que en una baixada de versió es torni a crear la base local en lloc de tancar l'app.

## Foto de perfil

`fotoPerfilUrl` ja porta la foto que s'ha de mostrar:

- Si comença per `/`, és la que ha pujat l'usuari. Es demana a l'API amb el token, i l'adreça canvia amb cada foto nova.
- Si comença per `https://`, és la del compte de Google.
- Si és `null`, no hi ha foto.

El perfil es consulta cada vegada que s'obre la pantalla. El nom i la foto es guarden a `SesionStore` perquè es vegin de seguida quan es torna a obrir l'app.

## Pendent

- Mostrar al mapa de la gravació els waypoints que s'han marcat.
- Triar la posició d'un punt nou sobre el recorregut quan s'afegeix després d'acabar l'activitat.
- Mostrar els punts d'interès al mapa de la ruta i de la gravació.
- Quan el nom canvia, la resta de l'app no l'actualitza fins que es torna a obrir l'app.
