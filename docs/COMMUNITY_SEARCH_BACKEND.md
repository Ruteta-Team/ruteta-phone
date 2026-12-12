# Cerca de rutes de Comunitat: coordinació amb backend

## Objectiu i estat

La primera implementació Android de Comunitat consulta únicament rutes públiques del backend. La pantalla ja no utilitza les rutes locals de Room ni les rutes de mostra com a resultats.

La compilació de depuració i les proves unitàries passen. Encara falta verificar el flux complet contra el backend desplegat en un dispositiu. Aquest document no confirma el desplegament ni substitueix el contracte mantingut a `ruteta-back`.

La implementació segueix l'apartat 7 del resum `API-BACKEND.md` compartit per l'equip. La còpia de `../ruteta-back/metodos_api.md` consultada encara no documentava el catàleg públic ni el PATCH de rutes. Cal actualitzar o reconciliar aquestes referències amb el README del mòdul Rutas. No s'ha de mantenir un contracte diferent a cada repositori.

## Endpoints existents que necessita el mòbil

| Endpoint | Ús | Estat segons API-BACKEND.md |
| --- | --- | --- |
| `GET /api/v1/routes/public` | Llista i cerca de rutes públiques | Disponible en producció |
| `GET /api/v1/routes/{id}` | Detall complet en tocar una targeta | Disponible en producció |
| `PATCH /api/v1/routes/{id}` | Canviar la visibilitat d'una ruta pròpia | Disponible en producció; necessari per publicar contingut al catàleg |

No es demana un endpoint nou de llocs ni de geocodificació per aquesta fase.

## Com funciona la cerca per lloc

El mòbil inclou `app/src/main/assets/places/mallorca.json`, amb 53 municipis i 250 registres de nuclis de població procedents de la capa Nuclis INE d'IDEIB. La cobertura correspon a aquella font; no s'ha contrastat amb el nomenclàtor INE més recent. Les coordenades són centres aproximats derivats de les geometries, no punts d'inici de senderisme.

1. La persona escriu «Palma» i selecciona un suggeriment local.
2. El mòbil resol el suggeriment a coordenades i selecciona un radi.
3. Envia `lat`, `lng`, `radiusKm` i `sort=nearest` al catàleg públic.
4. El backend filtra i ordena per la distància en línia recta des d'aquelles coordenades fins al primer punt de cada ruta.

El nom «Palma» no s'envia automàticament a `q`. Si s'enviàs, s'exclourien rutes properes que no mencionen Palma al títol o descripció.

La persona pot afegir paraules separades, per exemple «castell», que sí s'envien com a `q`. No s'envien IDs de lloc, noms de municipi ni dades del catàleg al backend.

## Peticions de la primera versió

### Sense lloc seleccionat

```http
GET /api/v1/routes/public?limit=50&sort=newest
Authorization: Bearer <tokenAcceso>
```

No s'envien coordenades ni radi. Les rutes es mostren de més noves a més antigues.

### Amb lloc seleccionat

```text
GET /api/v1/routes/public?limit=50&sort=nearest&lat=<latitude>&lng=<longitude>&radiusKm=10
```

`latitude` i `longitude` es prenen del catàleg del mòbil. Els radis disponibles a la pantalla són 5, 10, 25 i 50 km; un nucli pot començar amb 5 km i un municipi amb 10 km. Els valors inicials provenen del catàleg.

### Amb lloc i paraules de ruta

```text
GET /api/v1/routes/public?limit=50&sort=nearest&lat=<latitude>&lng=<longitude>&radiusKm=10&q=castell
```

L'API aplica conjuntament el filtre geogràfic i el filtre de text. La cerca de text usa títol i descripció, totes les paraules, sense distingir accents ni majúscules, segons el contracte existent.

## Resposta del catàleg

S'espera `200 application/json` amb un array, també quan és buit (`[]`). No s'espera un embolcall amb `items`, `results` o metadades de paginació.

Exemple de forma de resposta; dades il·lustratives:

```json
[
  {
    "id": 31,
    "title": "Castell de Bellver",
    "description": "Volta pel bosc",
    "difficulty": "MODERADA",
    "profile": "foot-walking",
    "roundTrip": false,
    "distanceMeters": 3400,
    "ascentMeters": 110,
    "descentMeters": 110,
    "estimatedDurationSeconds": 2700,
    "start": { "latitude": 39.5696, "longitude": 2.6502 },
    "distanceFromUserMeters": 1240,
    "author": { "id": 7, "username": "joana.ferrer", "photoUrl": null },
    "isMine": false,
    "createdAt": "2026-12-10T18:00:00Z"
  }
]
```

| Camp | Ús actual al mòbil |
| --- | --- |
| `id` | Identificador numèric estable; clau de la targeta i de la petició de detall. |
| `title` | Títol visible. |
| `difficulty` | Dificultat de la targeta. |
| `distanceMeters`, `ascentMeters` | Longitud i desnivell positiu, en metres. |
| `estimatedDurationSeconds` | Durada estimada en segons, nullable. |
| `distanceFromUserMeters` | Distància des del lloc seleccionat fins a l'inici de la ruta, en metres; nullable sense coordenades. |
| `author.id`, `author.username` | Identitat de l'autor; ara es mostra el nom d'usuari. |
| `isMine` | Es rep com a informació de propietat; no substitueix les comprovacions de permisos al servidor. |

Els altres camps del contracte es poden continuar retornant encara que aquesta primera pantalla no els utilitzi. No cal retornar geometria per cada targeta.

El camp `distanceFromUserMeters` conserva el nom del contracte existent. Quan les coordenades corresponen a Palma, el mòbil mostra «Inici a … km de Palma», no distància al dispositiu. La distància al lloc no és la longitud de la ruta.

## Visibilitat i permisos

- El catàleg ha de retornar exclusivament rutes amb `isPublic=true`, incloses les pròpies si són públiques.
- Les rutes noves neixen privades per defecte (`isPublic=false`).
- La publicació d'una ruta pròpia s'actualitza amb `PATCH /api/v1/routes/{id}` i `{ "isPublic": true }`; tornar-la privada usa `false`. El contracte indica `200` amb el detall complet.
- El servidor comprova la propietat abans de permetre canvis. Un `isMine` retornat al client no és una autorització per modificar dades.
- Si una ruta deixa de ser pública entre la llista i l'obertura, el detall no ha d'exposar-la a un altre usuari: `404 RUTA_NO_EXISTE`, segons el contracte.
- Els punts d'interès i les fotos han de respectar la visibilitat actual de la ruta. Les peticions protegides continuen necessitant token encara que la ruta sigui pública.

El mapa ofereix «Ruta pública» al desar (privada per defecte). El detall consulta el servidor i només mostra l'interruptor al propietari; actualitza l'estat visible després de confirmar el PATCH.

## Detall de ruta

En tocar una targeta es fa `GET /api/v1/routes/{id}`. El mòbil necessita el detall del contracte existent, especialment geometria real, mètriques, descripció, perfil i data de creació. No genera un recorregut a partir de la targeta del catàleg.

La geometria segueix GeoJSON: coordenades `[longitud, latitud]` o `[longitud, latitud, altitud]`. El llistat de Comunitat no necessita que el backend enviï totes les geometries de cop.

## Autenticació, errors i latència

- Totes les peticions del catàleg i detall porten el token de Ruteta.
- S'utilitza `AutenticacionRuteta`, amb renovació coordinada i repetició després de `401`, sense introduir un mecanisme nou de tokens.
- El client té 90 segons de temps d'espera de lectura per a la reactivació de la base de dades d'Azure.
- Cal conservar els errors ProblemDetails i els codis del contracte. Paràmetres no vàlids retornen `400` amb `errors`; excés de peticions, `429`.
- El mòbil cancel·la cerques substituïdes per una selecció nova i espera aproximadament 400 ms abans de cercar paraules de ruta.
- Una fallada de xarxa mostra error i reintent. No s'utilitzen rutes locals com a alternativa.
- No es registren URL de cerca amb coordenades en el nou client HTTP del mòbil. Cal evitar també exposar coordenades GPS o dades de salut als logs del backend.

Actualment la pantalla mostra un error genèric de càrrega o de detall. El tractament específic de cada codi al text de la UI es pot ampliar, mantenint el format d'errors actual del servidor.

## Límits i ampliacions

| Funcionalitat | Primera versió del mòbil |
| --- | --- |
| Selecció d'un lloc del catàleg local | Implementada |
| Radi de cerca i ordre per proximitat | Implementats amb lloc seleccionat |
| Paraules del títol/descripció | Implementades via `q` |
| Sense lloc: ordre per novetat | Implementat |
| Actualitzar i tornar-ho a provar | Implementats |
| Ubicació del dispositiu, «A prop meu» | Implementada; s'utilitza en entrar si ja hi ha permís. Coordenades arrodonides a 3 decimals abans d'enviar-les. |
| Selector d'ordenació i filtres avançats | Implementats: dificultat i mínims/màxims de longitud, durada i desnivell. |
| Paginació | No disponible al contracte; el mòbil demana fins a 50 i no inventa pàgines ni recompte total |
| Portades al catàleg públic | `coverPhotoUrl` disponible segons confirmació de backend (PR #26); es mostra amb `FotoRuteta` i token. |
| Cercar per límits municipals o per qualsevol tram de la ruta | Fora de l'abast; ara es compara el punt inicial |

La paginació continua pendent de contracte; no s'inventa al client. Les portades ja formen part de la resposta confirmada per l'equip backend.

## Comprovacions conjuntes abans de donar-ho per acabat

1. Confirmar que `/routes/public` i `PATCH /routes/{id}` estan disponibles a producció i documentats a la referència mantinguda del backend.
2. Crear rutes privades i públiques de dos comptes, amb inicis dins i fora d'un radi conegut.
3. Verificar que la llista no mostra cap ruta privada, ni pròpia ni aliena.
4. Cercar sense coordenades i comprovar l'ordre `newest`.
5. Enviar les coordenades d'un lloc, comprovar el radi sobre l'inici de ruta i l'ordre `nearest`.
6. Comparar `distanceFromUserMeters` amb una comprovació independent; confirmar que són metres en línia recta.
7. Afegir `q` i comprovar que es combina amb la proximitat i ignora accents/majúscules.
8. Confirmar resposta buida `[]` quan no hi ha coincidències i màxim de 50 elements amb `limit=50`.
9. Obrir una ruta pública aliena i comprovar el detall. Tornar-la privada amb el compte propietari i verificar que el mateix detall ja retorna `404` a l'altre compte.
10. Verificar tokens caducats, manca de xarxa, `429` i primera petició després d'inactivitat d'Azure.
11. Comprovar que no es necessiten coordenades del dispositiu ni permisos GPS per cercar un lloc seleccionat del catàleg.

## Fitxers Android de referència

- `app/src/main/kotlin/cat/ruteta/phone/data/places/PlaceCatalog.kt`: lectura, validació i cerca local de llocs.
- `app/src/main/assets/places/mallorca.json`: dades geogràfiques i atribució.
- `app/src/main/kotlin/cat/ruteta/phone/ui/viewmodel/CommunityViewModel.kt`: peticions de catàleg i detall, paràmetres i estat de pantalla.
- `app/src/main/kotlin/cat/ruteta/phone/ui/screens/CommunitySearchScreen.kt`: selecció de lloc, radi, paraules i resultats.
- `docs/PLACE_CATALOG.md`: pla i criteris del catàleg local.
