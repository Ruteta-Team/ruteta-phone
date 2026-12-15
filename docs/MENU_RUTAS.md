# Menú ⋮ de les rutes

Les rutes pròpies (`isMine = true`) tenen ara el mateix menú de tres punts que les
activitats. Surt a dos llocs:

- **Detall de la ruta**: el cercle de dalt a la dreta, on abans hi havia la paperera.
- **Perfil > Rutes**: a cada targeta, al costat de la dificultat.

## Opcions

| Opció | Què fa | Servidor |
|---|---|---|
| **Publicar** / **Fer privada** | Canvia la visibilitat (es mostra l'opció contrària a l'estat actual). Una ruta que només és al mòbil es puja a Azure quan es publica. | `PATCH /api/v1/routes/{id}` amb `isPublic` (o `POST /api/v1/routes` si encara no hi és) |
| **Canviar el nom** | Diàleg amb el nom actual. Es retalla, es treuen els espais repetits i es limita a 100 caràcters (límit de l'API). | `PATCH /api/v1/routes/{id}` amb `title` |
| **Esborrar la ruta** | Demana confirmació i l'esborra del compte i del mòbil. Si era la ruta seleccionada per seguir, es deixa de seguir. | `DELETE /api/v1/routes/{id}` |

L'etiqueta **Pública / Privada** del detall es manté, però el botó gran de text que
hi havia a sota desapareix: ara es canvia des del menú.

## Un sol lloc per canviar la visibilitat

Al detall de la ruta hi havia, a més del menú ⋮, un interruptor «Ruta pública»
(`RouteVisibilityControl`, arribat amb el PR 59). Es treu perquè:

- tornava a demanar la ruta al servidor pel seu compte i feia el PATCH sense actualitzar
  Room, l'etiqueta Pública/Privada ni el menú ⋮, de manera que la pantalla mostrava dos
  estats diferents;
- no feia res amb les rutes que encara no són al servidor (`local_…`).

Ara la visibilitat es canvia només des del ⋮ i l'etiqueta Pública/Privada en mostra l'estat.

## Detalls

- `MenuRuta` (`ui/components/MenuRuta.kt`) és un sol component que fan servir les dues
  pantalles. Rep `onRenamed`, `onPublicChanged` i `onDeleted` perquè la pantalla
  s'actualitzi sense haver de tornar a carregar.
- `SavedRouteRepository.renameRoute(id, title)`:
  - si la ruta és del servidor (`remote_<id>`) fa el PATCH i desa a Room el nom que torna el servidor;
  - si només és local, només actualitza Room (`SavedRouteDao.updateRouteTitle`).
- La visibilitat reutilitza `SavedRouteRepository.setRoutePublicStatus` (PR 50).
- Errors: sense connexió surt «Cal connexió per …»; qualsevol altre error mostra un
  missatge genèric en lloc de tancar l'app.

## Per provar

1. Perfil > Rutes: cada ruta pròpia té el ⋮ al costat de la dificultat.
2. ⋮ > Canviar el nom: el nom nou surt a la targeta i, en obrir-la, al detall.
3. Obre una ruta > ⋮ (dalt a la dreta) > Publicar: l'etiqueta passa a **Pública**.
   Torna a obrir el menú: ara posa **Fer privada**.
4. ⋮ > Esborrar la ruta > Esborrar: tornes enrere i la ruta ja no surt a la llista.
5. En mode avió, prova Publicar o Canviar el nom d'una ruta del servidor: ha de sortir
   l'avís de connexió.

## Tests

`NombreRutaTest`: neteja del nom (espais, límit de 100 caràcters, nom buit).

## Només a les rutes pròpies

A Inici («Rutes a prop teu») i a la cerca, les rutes d'altres persones sortien amb
l'etiqueta **Privada** i amb el ⋮. Causa: aquestes llistes fan servir la mateixa targeta
que el Perfil (`UserRouteCard`), però creaven el `UserRouteItem` sense `isPublic` (per
defecte `false`, d'aquí «Privada») i la targeta mostrava el menú sempre.

Ara:

- `UserRouteItem` té `isMine` (per defecte `false`) i les llistes hi passen `isPublic` i
  `isMine` del detall que torna el servidor.
- La targeta i el detall només mostren l'etiqueta Pública/Privada i el ⋮ si la ruta és teva.
  Les rutes dels altres que surten a Inici o a la cerca sempre són públiques.
- El diàleg «Canviar el nom» del Perfil ja no porta el « (Guardada)» que s'afegeix al títol
  de la targeta.
