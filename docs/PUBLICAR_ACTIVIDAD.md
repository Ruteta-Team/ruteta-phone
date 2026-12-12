# Publicar una actividad como ruta

En el resumen de una actividad del Perfil, el menú ⋮ tiene la opción **«Publicar»**. Abre un diálogo con:
- **Nom de la ruta**: por defecto, el título de la actividad (100 caracteres como máximo).
- **Pública**: interruptor activado por defecto. Se envía como `isPublic`; si se desactiva, solo la ve el usuario.

Al confirmar, se cargan los puntos de la actividad (`ActivityTrackRepository`: Room y, si no hay, `GET /api/v1/activities/{id}`), se monta la petición con `ActividadComoRuta` y `SavedRouteRepository.routeFromActivity` la envía con `POST /api/v1/routes`. La ruta que devuelve el servidor se guarda en Room como `remote_<id>`, así que aparece en Perfil > Rutes y se puede hacer con «Començar».

**Necesita conexión.** Sin red, la hoja muestra «Cal connexió per publicar la ruta. Torna-ho a provar quan en tinguis.» Los demás errores (trazado no válido, sesión caducada…) salen con el texto de `ErrorFotos`.

## Conversión (`data/routing/ActividadComoRuta.kt`)

Sin Android ni red, con pruebas en `ActividadComoRutaTest`. La limpieza de puntos es la de `RecorridoActividad` (`RecorridoActividadTest`).

| Paso | Regla |
|---|---|
| Limpieza | Descarta coordenadas imposibles, puntos repetidos seguidos y saltos del GPS: más de 50 m/s, o más de 500 m sin hora fiable. |
| Trazado | Como mucho 25 000 puntos `[lon, lat, alt]`, repartidos, con el inicio y el final. Si la altitud falta o está fuera de -500…9000 m, solo lleva longitud y latitud. |
| Waypoints | De 2 a 50, repartidos por el recorrido, siempre con el inicio y el final. |
| Perfil | `foot-walking`. La API no tiene perfil de correr. |
| `clientId` | El id de la actividad. Si se repite la publicación, el servidor devuelve la misma ruta y no crea otra. |
| Métricas | La distancia se calcula con el trazado. El desnivel y el tiempo en movimiento de la actividad se guardan como desnivel y tiempo estimado de la ruta. |

## Ficheros

| Fichero | Cambio |
|---|---|
| `data/activities/ActivityApiService.kt`, `ActivityTrackRepository.kt`, `RecorridoActividad.kt` | Puntos de la actividad (base compartida con la rama de volver a hacer la actividad, mismo commit) |
| `data/routing/ActividadComoRuta.kt` | Petición de `POST /api/v1/routes` |
| `data/routing/SavedRouteRepository.kt` | `routeFromActivity(...)` |
| `data/fotos/ErrorFotos.kt` | Mensajes de `TRAZADO_NO_VALIDO` e `ID_RUTA_EN_USO` |
| `ui/screens/ProfileScreen.kt` | Opción del menú ⋮, diálogo y aviso «Ruta publicada» |
