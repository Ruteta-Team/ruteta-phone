# Arreglos de visibilidad y menú de rutas

Arreglos encontrados al probar juntos los PR 56, 57, 58 y 59 en `dev`. Van en un solo PR.
El detalle de cada funcionalidad sigue en `MENU_RUTAS.md` y en `CONVERTIR_ACTIVIDAD_RUTA.md`.

## 0. `dev` no compilaba

- **Causa:** en el merge del PR 59 se quedó la versión de `FeedScreen.kt` sin `FeedPostCard`
  (el Inicio pasó a mostrar rutas cercanas), pero el Perfil la sigue usando para la lista de
  actividades: `Unresolved reference 'FeedPostCard'`.
- **Arreglo:** se recupera tal como estaba antes del merge (con `showInteractions`), en su
  propio fichero, `ui/screens/FeedPostCard.kt`, para no tocar el `FeedScreen.kt` nuevo.

## 1. Interruptor «Ruta pública» en el detalle de la ruta

- **Causa:** `RouteVisibilityControl` (PR 59) duplicaba el menú ⋮ del PR 57:
  - pedía la ruta al servidor por su cuenta;
  - hacía el PATCH sin actualizar Room, la etiqueta Pública/Privada ni el ⋮, de modo que la
    pantalla mostraba dos estados distintos;
  - con las rutas aún no subidas (`local_…`) no hacía nada.
- **Arreglo:** se quita el componente. La visibilidad se cambia solo desde el ⋮ y la
  etiqueta «Visibilitat» muestra su estado.

## 2. Rutas de otros con la etiqueta «Privada» y con ⋮

- **Dónde:** Inicio («Rutes a prop teu · 25 km») y la búsqueda.
- **Causa:** esas listas usan la misma tarjeta que el Perfil (`UserRouteCard`), pero creaban el
  `UserRouteItem` sin `isPublic`, que por defecto es `false` (de ahí «Privada»). Además, la
  tarjeta mostraba el ⋮ siempre.
- **Arreglo:**
  - `UserRouteItem` tiene `isMine`, por defecto `false`. Una tarjeta a la que no se le dice que
    la ruta es tuya no deja publicarla ni borrarla.
  - El feed y la búsqueda pasan `isPublic` e `isMine` del detalle que devuelve el servidor.
  - La tarjeta y el detalle solo muestran la etiqueta y el ⋮ en las rutas propias. Las rutas
    de otros que salen en Inicio o en la búsqueda siempre son públicas.
- **De paso:** «Canviar el nom» desde el Perfil ya no rellena el campo con el « (Guardada)»
  que se añade al título de la tarjeta.

## 3. «Convertir en ruta»: selector de visibilidad

- El interruptor «Pública» pasa a ser un campo **Visibilitat** con dos opciones, *Pública* /
  *Privada*, con el mismo estilo que Tipus y Dificultat. **Privada** por defecto.

## Para probar

1. Perfil › Activitats: la lista de actividades se ve como antes (la app compila).
2. Abre una ruta propia: no aparece el interruptor «Ruta pública»; ⋮ › Publicar / Fer privada
   cambia la etiqueta Visibilitat.
3. Inicio › Rutes a prop teu: las rutas de otros no tienen ⋮ ni etiqueta «Privada». Al abrir una,
   tampoco aparecen la línea Visibilitat ni el ⋮.
4. Perfil › Rutes: tus rutas siguen con la etiqueta y el ⋮.
5. Perfil › Activitats › ⋮ › Convertir en ruta: «Visibilitat» aparece con Privada marcada.

## Ficheros

| Fichero | Cambio |
|---|---|
| `ui/screens/FeedPostCard.kt` | Tarjeta de actividad recuperada |
| `ui/components/RouteVisibilityControl.kt` | Eliminado |
| `ui/screens/RouteDetailScreen.kt` | Sin interruptor; Visibilitat solo en rutas propias |
| `ui/screens/ProfileScreen.kt` | `UserRouteItem.isMine`, etiqueta y ⋮ solo en rutas propias, selector Visibilitat |
| `ui/screens/NearbyFeedScreen.kt`, `CommunityProfileRouteCard.kt` | Pasan `isPublic` e `isMine` |
