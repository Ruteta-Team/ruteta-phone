# Rutes

Aquest paquet conté el client HTTP per calcular i guardar rutes i el repositori que les desa a Room per consultar-les sense connexió.

El contracte vigent és `../ruteta-back/metodos_api.md`, relatiu a l'arrel del projecte Android. Els apartats «Previsualización de rutas» i «Rutas guardadas» descriuen els camps, les validacions i els errors.

## Fitxers

| Fitxer | Responsabilitat |
| --- | --- |
| `RouteApiService.kt` | Endpoints Retrofit i configuració del client autenticat. |
| `RoutePreviewModels.kt` | Perfils, punts de pas, geometria GeoJSON i mètriques de previsualització. |
| `RouteRepository.kt` | Càlcul del traçat i tractament dels errors de previsualització. |
| `RemoteSavedRoutes.kt` | Models de pujada i resposta, conversió a Room i comprovació de respostes HTTP. |
| `SavedRouteRepository.kt` | Pujada, descàrrega, consulta local i persistència de la ruta seleccionada. |

## Endpoints

| Mètode | Endpoint | Ús |
| --- | --- | --- |
| POST | `/api/v1/routes/preview` | Calcula el traçat i les mètriques sense guardar la ruta. |
| POST | `/api/v1/routes` | Guarda una ruta al compte autenticat. |
| GET | `/api/v1/routes` | Retorna fins a 500 resums de les rutes de l'usuari. |
| GET | `/api/v1/routes/{id}` | Retorna el detall complet, incloent-hi el traçat. |

El client utilitza el token de `SesionStore` i l'interceptor i autenticador `AutenticacionRuteta`. La renovació dels tokens està sincronitzada entre les peticions. El temps màxim d'espera de lectura és de 90 segons per permetre que es desperti la base de dades.

## Pujada des del mapa

Quan es guarda una ruta planificada, `MapScreen` construeix una entitat amb els punts de pas, el GeoJSON i les mètriques originals de la previsualització. Envia també el perfil. El camp `roundTrip` s'envia sempre a `false`, perquè l'app ja no ofereix rutes circulars (el xip «Ruta circular» s'ha tret del mapa).

`SavedRouteRepository.uploadRoute()` envia la petició i desa el detall retornat pel servidor a Room. El mapa confirma el guardat després de completar aquests passos. Actualment aquesta acció necessita connexió i una pujada correcta.

La petició inclou un `clientId` UUID estable mentre es manté el traçat en edició. Els reintents del mateix guardat reutilitzen aquest identificador. El servidor retorna 201 si crea la ruta i 200 si ja existeix per al mateix usuari. Els identificadors locals antics es converteixen de manera determinista a UUID.

Les dificultats locals es converteixen a `FACIL`, `MODERADA` o `DIFICIL`. Les coordenades del GeoJSON s'envien en ordre longitud, latitud i, quan hi és, altitud.

## Descàrrega i perfil

`downloadRoutes()` consulta la llista del compte autenticat i descarrega cada detall de manera seqüencial. `downloadRoute(id)` permet descarregar una ruta concreta. Els detalls es desen a Room amb l'identificador local `remote_<id>`.

La còpia local inclou el traçat, els punts de pas, les mètriques i el perfil d'elevació extret de les altituds disponibles. Els camps de temps estimat absents es desen com a zero. La conversió a `RouteDetail` mostra «No disponible» quan falta una durada positiva.

El perfil inicia la descàrrega i observa Room. Mostra càrrega, error amb reintent i llista buida. S'ha eliminat `sampleUserRoutes` del perfil.

## Comportament actual i feina pendent

- El perfil mostra totes les rutes de la memòria local. Les rutes de mostra seleccionades anteriorment poden continuar desades a Room.
- La cerca encara incorpora `sampleRoutes`. Seleccionar una d'aquestes rutes pot desar-la localment mitjançant `RouteSelectionManager`.
- La descàrrega afegeix o actualitza les rutes rebudes. Encara no elimina còpies locals de rutes esborrades al servidor.
- La memòria local de rutes encara no està separada per compte.
- L'eliminació actual només esborra la còpia local. L'endpoint DELETE del servidor encara no està connectat.
- La llista està limitada a 500 rutes i no té paginació implementada.
- La pujada de rutes encara no disposa d'una cua persistent de reintents.
- Les respostes HTTP de guardat i descàrrega no correctes generen una `HttpException`. El perfil mostra un missatge genèric amb reintent.
- La previsualització conserva el tractament específic dels errors de ruta i de xarxa de `RemoteRouteRepository`.

## Verificació

La compilació `:app:assembleDebug` ha passat després d'integrar la pujada i la descàrrega. Cal verificar al dispositiu el cicle complet de guardar una ruta al backend, recuperar-la al perfil i obrir-ne el traçat.

Les proves existents inclouen `RouteViewModelTest`, `RemoteRouteRepositoryTest` i `SavedRouteRepositoryTest`. Les previsualitzacions Compose del mapa utilitzen un repositori simulat per evitar peticions HTTP a Layoutlib.
