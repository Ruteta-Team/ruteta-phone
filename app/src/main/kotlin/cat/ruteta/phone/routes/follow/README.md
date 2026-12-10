# Seguimiento de ruta (`routes/follow`)

Mientras se graba una actividad con una ruta marcada, el mapa va borrando la línea lila a medida que el usuario avanza, y si no está en la ruta le dibuja el camino a pie hasta ella. No hace falta empezar en el punto de inicio: se entra por el punto más cercano.

## Archivos

| Archivo | Qué hace |
|---|---|
| `RouteGeo.kt` | Cálculos sobre la ruta: distancia entre puntos (haversine), metros acumulados, proyección de una posición sobre un tramo y búsqueda del punto más cercano. |
| `RouteProgressTracker.kt` | Recibe posiciones y decide la fase (`APPROACHING`, `ON_ROUTE`, `OFF_ROUTE` y `FINISHED`), lo que falta por recorrer y el punto por el que entrar. No usa Android ni la red, así que se prueba con tests normales. |
| `RouteFollower.kt` | Une el tracker con la app: escucha la grabación, la ruta marcada y el GPS, pide a la API el camino hasta la ruta y publica `state` para el mapa. |

## Cómo encaja

```
RecordingManager.session ─┐
RouteSelectionManager ────┼─► RouteFollower ─► RouteProgressTracker
GPS (posiciones ≤ 25 m) ──┘        │
                                   ├─► POST /api/v1/routes/preview (camino hasta la ruta)
                                   ▼
                          RouteFollower.state ─► MapScreen ─► script.js (Leaflet)
```

- **Cuándo funciona:** solo si hay a la vez una grabación abierta y una ruta marcada. Al guardar o descartar la actividad, o al desmarcar la ruta, `state` pasa a `null` y el mapa vuelve a enseñar la ruta entera.
- **Quién lo arranca:** el mapa de `ActiveRecordingScreen` (`MapScreen(followMarkedRoute = true)`) llama a `RouteFollower.attach(context)`. A partir de ahí sigue funcionando aunque la pantalla se apague, igual que `RecordingManager`.
- **Posiciones:** usa `GpsTrackingManager.accurateLocationFlow`, las mismas posiciones de 25 m de error o menos que se graban.

## Reglas del avance

| Regla | Valor | Por qué |
|---|---|---|
| Entrar en la ruta | a menos de 30 m (`JOIN_METERS`) | Margen para el error del GPS. Se entra por el punto más cercano, y lo anterior se da por recorrido. |
| Salirse de la ruta | a más de 50 m (`LEAVE_METERS`) | Para volver hay que acercarse a menos de 30 m. Con un solo límite, la línea parpadearía justo en él. |
| Terminar | cuando faltan 20 m o menos (`FINISH_METERS`) | No hace falta pisar el último punto exacto. |
| Avance | solo hacia delante | Un salto del GPS hacia atrás no devuelve la línea. |

**Rutas circulares y de ida y vuelta.** El inicio y el final coinciden, o el camino pasa dos veces por el mismo sitio. Por eso no se busca el punto más cercano de toda la ruta, sino la primera zona cercana a partir de donde va el usuario, en orden de paso (`RouteGeo.firstWithin`). Así, al empezar una circular en el inicio, no se da por terminada.

## Camino hasta la ruta

- Si el usuario está a más de 40 m de la ruta, `RouteFollower` pide a la API el camino a pie desde su posición hasta el punto de entrada: `POST /api/v1/routes/preview` con el perfil `foot-hiking`, que admite senderos (ver `metodos_api.md` de ruteta-back, apartado 10).
- Mientras llega la respuesta, o si no hay red o no hay camino, se dibuja una línea recta.
- Para no gastar peticiones (la API admite 20 por minuto), solo se vuelve a pedir si la posición o el punto de entrada se mueven más de 40 m, y como mucho una vez cada 15 s.
- Lo mismo se hace si el usuario se sale de la ruta: se le lleva al punto más cercano de lo que le queda.

**Limitación:** el punto de entrada es el más cercano en línea recta, no por camino. Casi siempre coincide; con un barranco o una valla en medio podría no ser el mejor sitio para entrar.

## En el mapa (`assets/site/script.js`)

| Función | Qué dibuja |
|---|---|
| `updateRouteFollow(remaining, approach, color)` | La ruta, solo lo que falta (línea lila continua), y el camino hasta ella (discontinuo). No mueve la vista. |
| `clearRouteFollow()` | Quita el camino hasta la ruta. |

Durante el seguimiento, `MapScreen` no llama a `showRoute` (dibujaría la ruta entera y movería la vista); usa `updateRouteFollow`.

### Flecha de dirección en el marcador

El marcador del usuario es una gota como la chincheta del logo, lila con el mapa claro y dorada con el oscuro (sigue a `setDarkMode`), con la punta hacia donde va, para saber hacia qué lado de la ruta avanza. Mientras no hay dirección es un punto redondo del mismo color. La posición GPS es el centro de la parte redonda, no la punta.

- `MapScreen` pasa a `updateUserLocation(lat, lng, precisión, centrar, bearing)` el rumbo del GPS (`Location.bearing`), solo si se mueve a 0,5 m/s o más. Parado, el GPS da direcciones al azar.
- Sin rumbo del GPS, `script.js` lo calcula con el desplazamiento desde la última posición, cuando se ha movido al menos 8 m.
- Parado, se queda la última dirección.
- Estilos en `style.css` (`.user-location`, `.user-dot`, `.user-heading`). Los colores son variables (`--user-fill`, `--user-core` y `--user-glow`) que cambian con `body.dark-theme`.
- Es la dirección de avance, no la de la brújula: gira al caminar, no al girar el móvil en la mano.

## Mapa en la pantalla de la ruta (`RouteMapSnippet`)

La pantalla de detalle de una ruta (la del botón «Iniciar ruta») ya ponía una WebView con Leaflet encima del dibujo del trazado (`RouteSketch`), pero solo se veía el dibujo. Leaflet calcula el tamaño del mapa al crearlo, y la WebView todavía podía medir 0; sin recalcularlo, no carga ninguna tesela ni dibuja la línea.

Ahora se recalcula el tamaño y se encuadra la ruta (`window.fitRoute`) al terminar de cargar la página, otra vez a los 300 ms y cada vez que la vista cambia de tamaño. Si aun así falla (sin red, sin Leaflet o teselas bloqueadas), el motivo sale en el Logcat con la etiqueta `RouteMapSnippet` y el dibujo del trazado sigue visible. El mismo componente se usa en las tarjetas de rutas del Perfil.

## Cómo comprobarlo

- **Tests:** `./gradlew :app:testDebugUnitTest --tests "cat.ruteta.phone.routes.follow.*"`. Prueban entrar por la mitad, que el avance no vuelva atrás, salirse y volver, terminar, y las rutas circulares.
- **En el móvil:** marca una ruta, ponte a unos cientos de metros de ella y pulsa Grabar. Tiene que aparecer el camino discontinuo hasta la ruta. Al llegar desaparece, y la línea lila se acorta a medida que avanzas.
- **Logcat:** filtra por `RUTETA_FOLLOW`. Sale cuándo empieza el seguimiento y si falla el cálculo del camino.
- **Sin salir de casa:** en el emulador, *Extended controls → Location → Routes* reproduce un recorrido.
