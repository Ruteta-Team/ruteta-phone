# Catàleg de llocs de Mallorca

## Objectiu

Permetre que una persona cerqui «Palma», seleccioni el lloc i consulti rutes públiques que comencen a prop. El catàleg conté llocs, no rutes. Les rutes de Comunitat provenen exclusivament del backend; no s'hi barregen rutes locals ni dades de mostra.

Aquest document és una guia d'implementació; no descriu una funcionalitat ja implementada.

## Contracte de l'API

El resum `API-BACKEND.md` de `ruteta-docs`, apartat 7, documenta `GET /api/v1/routes/public` amb token. Abans d'implementar, rellegiu també `../ruteta-back/metodos_api.md` i el README del mòdul Rutas. Si discrepen, acordeu el contracte amb el responsable del backend abans de programar contra camps o endpoints nous. El resum compartit el desembre de 2026 inclou funcionalitats que no apareixien a la còpia del contracte llegida anteriorment.

| Paràmetre existent | Ús |
| --- | --- |
| `lat`, `lng` | Coordenades del lloc seleccionat; s'envien sempre juntes. |
| `radiusKm` | Radi en quilòmetres, fins a 500; necessita coordenades. |
| `sort=nearest` | Ordena per distància al punt inicial de la ruta; necessita coordenades. |
| `q` | Paraules del títol o descripció; han de coincidir totes, sense distingir accents ni majúscules. No és geocodificació. |
| `difficulty` | Una o diverses dificultats separades per comes. |
| `minDistanceKm`, `maxDistanceKm` | Longitud de la ruta, no distància al lloc. |
| `minDurationMin`, `maxDurationMin` | Durada estimada; exclouen rutes sense durada. |
| `minAscentM`, `maxAscentM` | Desnivell positiu. |
| `limit` | Entre 1 i 50; per defecte 50. No hi ha paginació documentada. |

Exemple de forma de petició, substituint les coordenades pels valors verificats del catàleg:

```text
GET /api/v1/routes/public?lat=<latitude>&lng=<longitude>&radiusKm=10&sort=nearest&limit=50
```

La resposta inclou `start`, `distanceFromUserMeters`, autor i mètriques. Encara que el camp es digui `distanceFromUserMeters`, amb un lloc seleccionat representa la distància des d'aquell lloc. Mostrau «Inici a 3,2 km de Palma», no «A 3,2 km de tu».

El resum indica que el catàleg encara no retorna `coverPhotoUrl`. No el pressuposeu ni feu una petició de detall per cada targeta només per obtenir una portada. El detall es consulta amb `GET /api/v1/routes/{id}` en obrir una ruta.

## Abast inicial

1. Municipis de Mallorca, amb noms oficials i variants habituals verificades.
2. En una ampliació, nuclis de població i barris que es cerquen independentment.
3. Després, punts d'inici habituals: colls, refugis, aparcaments autoritzats i altres accessos.

La primera versió cerca per distància a un punt representatiu. No afirma que la ruta sigui dins el terme municipal ni comprova si el recorregut travessa el lloc. La distància és en línia recta fins a l'inici de la ruta, no temps de conducció.

## Fitxer i model de dades

Proposta de destinació: `app/src/main/assets/places/mallorca.json`. El fitxer és versionat amb Git i s'inclou a l'APK; no necessita xarxa, permisos ni cap clau de servei per suggerir llocs.

Estructura proposada:

```json
{
  "schemaVersion": 1,
  "catalogVersion": "1.0.0",
  "updatedAt": "YYYY-MM-DD",
  "places": []
}
```

Cada element de `places` ha de tenir:

| Camp | Tipus | Regla |
| --- | --- | --- |
| `id` | string | Identificador estable, únic i independent del nom visible; no es reutilitza per a un altre lloc. |
| `name` | string | Nom de presentació amb accents i grafia revisada. |
| `municipalityId` | string | Referència al municipi del catàleg; els municipis es referencien a si mateixos. |
| `type` | string | `MUNICIPALITY`, `SETTLEMENT`, `NEIGHBOURHOOD` o `TRAILHEAD`. |
| `latitude`, `longitude` | number | Coordenades WGS84 verificades. Camps separats per evitar confondre l'ordre GeoJSON. |
| `aliases` | array de string | Noms alternatius reals, sense repetir el nom principal ni afegir variants sense verificar. |
| `defaultRadiusKm` | number | Valor de producte; proposta inicial de 10 per a municipis i ajust posterior amb casos reals. |
| `sourceId` | string | Referència a la font de les dades. |
| `verifiedAt` | string | Data de verificació `YYYY-MM-DD`. |

Afegiu un bloc `sources` al document amb `id`, títol, URL, llicència i atribució requerida per cada font. No ompliu coordenades aproximades inventades per completar el fitxer. Si un lloc no està verificat, manteniu-lo fora del catàleg de producció.

No canvieu `schemaVersion` per corregir un nom o coordenada; incrementau `catalogVersion`. Canviau l'esquema només quan l'estructura deixi de ser compatible amb el lector existent.

## Com preparar les dades

1. Seleccionau una font geogràfica oficial o oberta amb llicència compatible. Verificau les condicions vigents abans de copiar dades; anotau-ne l'atribució i la procedència.
2. Preparau la llista completa de municipis i revisau duplicats i grafies.
3. Definiu un criteri únic per al punt representatiu: per a municipis, el centre del nucli principal, no un centroide que pugui caure al mar o en una zona allunyada. Documentau qualsevol excepció.
4. Verificau cada punt en cartografia. Per a futurs trailheads, comprovau que el punt correspon a un accés real; no pressuposeu autorització d'accés o aparcament pel fet d'aparèixer al mapa.
5. Afegiu àlies habituals, com «Palma de Mallorca» per «Palma», després de revisar-los. La normalització ja resol accents i majúscules; no cal duplicar «Sóller» com «Soller».
6. Assignau identificadors estables i enllaçau nuclis i barris amb el municipi correcte.
7. Feu una segona revisió de les coordenades, fonts i noms abans de publicar el fitxer.

No genereu aquesta llista a partir de rutes privades ni de l'historial GPS dels usuaris.

## Implementació Android proposada

Paquet nou suggerit: `data/places`.

- `Place`: model del lloc, sense dependències de Compose ni Room.
- `PlaceCatalog`: model de l'arrel JSON i validació de la versió d'esquema.
- `PlaceCatalogRepository`: carrega l'asset una vegada en un dispatcher d'entrada/sortida, valida i conserva el resultat en memòria.
- `PlaceSearch`: normalització, coincidències i ordenació deterministes.
- ViewModel de Comunitat: conserva consulta de lloc, lloc seleccionat, radi, text de ruta, filtres i estat de la petició remota.

Utilitzau el serialitzador JSON ja adoptat pel projecte per aquest tipus de dades; no afegiu una biblioteca només per llegir aquest fitxer. No cal una taula Room ni una migració per al catàleg inicial. Conservau l'ID del lloc seleccionat amb l'estat de pantalla i resolgueu-lo de nou en carregar el catàleg. Si l'ID ja no existeix, retirau el filtre i informau-ne, sense triar un lloc diferent automàticament.

Si la càrrega falla, Comunitat encara ha de poder mostrar rutes públiques i cerca per títol. Mostrau un error recuperable per a la selecció de lloc; no la substituïu per dades inventades.

## Cerca local de llocs

Normalitzau només les claus de cerca: espais inicials/finals, espais repetits, minúscules amb `Locale.ROOT` i descomposició Unicode per eliminar diacrítics. Conservau sempre el nom original per mostrar-lo. Tractau de manera coherent apòstrofs i guionets; cobriu-ne els casos amb proves.

Ordre proposat de coincidències:

1. Nom principal exacte.
2. Àlies exacte.
3. Nom que comença amb la consulta.
4. Coincidència de prefixos de paraules del nom o dels àlies.
5. Altres coincidències parcials, si són útils en les proves de cerca.

Desempat estable pel nom normalitzat i després per `id`. Limitau les suggestions, per exemple a 8. Amb el catàleg petit, no cal un índex extern ni cerca difusa inicial. Les consultes buides poden mostrar llocs seleccionats recentment si s'implementa aquesta preferència, o simplement no mostrar suggeriments.

## Experiència d'usuari

1. L'usuari escriu a «Cercar un lloc» i veu suggeriments locals amb nom, tipus i municipi quan calgui desambiguar.
2. Selecciona «Palma»; es mostra un filtre «Palma · 10 km».
3. La llista consulta el backend amb les coordenades del lloc i el radi. El nom del lloc no s'envia automàticament com a `q`.
4. Una cerca separada «Paraules de la ruta» permet afegir, per exemple, «castell». En aquest cas s'envien coordenades i `q=castell` conjuntament.
5. El radi ofereix 5, 10, 25 i 50 km. L'usuari pot canviar-lo; la pantalla no l'amplia silenciosament quan no hi ha resultats.
6. «A prop meu» és una alternativa explícita al lloc seleccionat. Només aquesta acció necessita la ubicació del dispositiu. Si es denega el permís, la cerca per lloc continua funcionant.
7. Sense ubicació ni lloc, consultau les rutes més noves; no envieu `nearest` ni `radiusKm`.

El text lliure d'un lloc no seleccionat no activa un filtre geogràfic. Editar-lo després d'una selecció ha de retirar o invalidar explícitament la selecció anterior, per no cercar amb coordenades ocultes d'un lloc diferent.

## Peticions i concurrència

- Els suggeriments de lloc es calculen localment, sense peticions per pulsació.
- La selecció d'un lloc dispara una consulta remota. Els canvis de `q` es poden agrupar amb uns 300–500 ms d'espera.
- Cancel·lau la consulta anterior quan canviïn lloc, radi, ordre o filtres. Només el resultat corresponent a la selecció actual pot actualitzar la pantalla.
- Utilitzau el client autenticat i la renovació de sessió existent; no creeu un segon mecanisme de tokens.
- Respectau el temps d'espera de lectura necessari per al primer accés a Azure, segons el contracte.
- Separau càrrega, resultats, absència de resultats i error amb «Tornar-ho a provar». No presenteu dades anteriors com si fossin del lloc nou.
- Amb 50 resultats, indicau que es mostren fins a 50 rutes. No oferiu pàgines ni un recompte total que l'API no proporciona.
- No registreu coordenades ni dades de salut als logs, tal com exigeix el contracte.

## Proves i criteris d'acceptació

### Dades i cerca local

- IDs únics, noms no buits, fonts resolubles i municipis referenciats existents.
- Coordenades finites, rangs globals vàlids i revisió que pertanyen a Mallorca; radi positiu dins el màxim admès.
- «Soller» troba «Sóller» i «Palma de Mallorca» troba «Palma».
- Majúscules, accents, espais, apòstrofs i homònims tenen resultats coherents i estables.
- Esquema desconegut o JSON invàlid produeixen un error controlat.

### Integració amb Comunitat

- Seleccionar Palma envia les coordenades del catàleg, `radiusKm` i `sort=nearest`, sense `q=Palma` automàtic.
- Afegir «castell» envia `q=castell` sense perdre el filtre geogràfic.
- Esborrar la ubicació elimina tots dos camps de coordenades i el radi; l'ordre torna a un valor vàlid sense ubicació.
- Una resposta antiga no substitueix els resultats d'una selecció més recent.
- La denegació del permís GPS no impedeix cercar municipis.
- El buit i la manca de xarxa no introdueixen rutes locals ni mostres a Comunitat.
- La distància al lloc i la longitud total de ruta tenen etiquetes i unitats diferents.
- Les rutes privades no apareixen: la selecció de visibilitat correspon al servidor, no a filtrar una llista local de rutes pròpies.

## Ordre de treball

1. Confirmar el contracte vigent i resoldre discrepàncies entre documents.
2. Triar i documentar la font geogràfica i la llicència.
3. Crear i revisar el JSON de municipis.
4. Implementar lector i cerca local amb les proves de dades i normalització.
5. Integrar selector de lloc, radi i estat al ViewModel de Comunitat.
6. Connectar els paràmetres a `/api/v1/routes/public` i provar errors i concurrència.
7. Verificar manualment casos reals a Palma, Sóller i un municipi amb poques rutes; revisar etiquetes i accessibilitat.
8. Actualitzar la documentació i registrar les limitacions observades abans d'ampliar el catàleg.

## Evolució posterior

Afegir nuclis i trailheads segons consultes reals revisades. Si cal actualitzar llocs sense una versió nova de l'app, proposar al backend un catàleg descarregable amb versió i memòria cau. Això requereix un contracte nou; no inventar un endpoint `/places` a la implementació actual. La cerca per límits municipals o proximitat a qualsevol tram del recorregut també queda fora de la primera versió.
