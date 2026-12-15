# Convertir una actividad en ruta

Una actividad es lo que se hizo (por ejemplo, una carrera de 8,5 km). Una ruta es un camino para hacer. **«Convertir en ruta»** crea, a partir del recorrido de una actividad, una ruta de senderismo o de caminar.

## Cómo se usa

En el resumen de una actividad del Perfil, menú ⋮ › **«Convertir en ruta»**. El diálogo pide:
- **Nom de la ruta**: por defecto, el título de la actividad (100 caracteres como máximo).
- **Tipus**: *Senderisme* (`foot-hiking`, opción por defecto) o *Caminar* (`foot-walking`).
- **Dificultat**: *Fàcil*, *Moderada* (por defecto) o *Difícil* (`FACIL`, `MODERADA`, `DIFICIL` en la API).
- **Visibilitat**: selector *Pública* / *Privada*, con el mismo estilo que Tipus y Dificultat; **Privada por defecto**. Una ruta sacada de una actividad dice por dónde se mueve el usuario, así que solo se publica si se marca.

El ⋮ de la actividad tiene **Convertir en ruta**, **Canviar el nom** y **Esborrar**. Publicar o hacer privada la ruta ya creada se hace desde el ⋮ de la ruta (rama `feature/menu-rutas`).

Al confirmar, **la ruta se guarda al momento en el móvil, sin red**: aparece en Perfil › Rutes y se puede hacer con «Començar». Después **se sube sola a Azure** cuando hay conexión, con la visibilidad elegida (`isPublic`). En Room queda con `isMine = true`.

## Por dentro

1. `ActivityTrackRepository` carga los puntos: primero de Room y, si no hay, de `GET /api/v1/activities/{id}`. Sin puntos locales y sin red, avisa de que hace falta conexión para descargar el recorrido.
2. `RutaDesdeActividad.convertir` (sin Android ni red, con pruebas en `RutaDesdeActividadTest`):
   - limpia los puntos con `RecorridoActividad`: fuera los saltos del GPS y los puntos repetidos;
   - deja el trazado en 25 000 puntos como máximo y los waypoints entre 2 y 50, siempre con el inicio y el final;
   - calcula el **tiempo estimado a pie** con la regla de Naismith (5 km/h y 1 h más cada 600 m de subida), porque el tiempo de la actividad (corriendo) no sirve para una ruta de senderismo;
   - devuelve la fila de Room (`saved_routes`, id `local_<uuid>`) y la petición de `POST /api/v1/routes`, con el mismo UUID como `clientId`.
3. `RutaConvertidaRepository.convertir` guarda primero la ruta en `saved_routes` y después la fila en la cola `pending_routes`, y programa `SyncWorker`.
4. `SyncWorker` ejecuta `RouteSyncQueue` después de actividades, waypoints y portadas. Las pruebas están en `RouteSyncQueueTest`:

| Respuesta | Qué hace |
|---|---|
| 200 / 201 | Guarda la ruta del servidor (`remote_<id>`), borra la local (`local_<uuid>`) y la fila de la cola. Si era la ruta marcada para hacer, se marca con su id nuevo. En la lista no sale dos veces. |
| Sin conexión, 401, 408, 429, 5xx | Suma un intento y reintenta más tarde (WorkManager con espera creciente). |
| Otro error (400, 403, 404, 409…) | La marca como fallida (`failed = 1`) y no la reintenta. La ruta sigue en el móvil y se puede hacer. |
| La ruta local ya no existe | El usuario la borró antes de subirla: se descarta sin subirla. |

Antes de subirla, la cola lee la ruta local y envía **el nombre y la visibilidad que tiene en ese momento**: si el usuario le cambió el nombre o la hizo pública/privada sin conexión, se sube así y no como se eligió al convertirla.

`RouteSyncQueue` no recibe el `SavedRouteDao` entero sino una interfaz pequeña (`RutasGuardadas`: leer, guardar y borrar una ruta), para que los tests no se rompan cada vez que el DAO gana un método.

Cada conversión tiene un UUID propio: convertir dos veces la misma actividad, por ejemplo una como senderismo y otra como caminar, da dos rutas. Los reintentos de una misma conversión no la duplican en el servidor, porque reutilizan su `clientId`.

## Base de datos local

> ⚠️ **Room pasa a la versión 6** con la tabla `pending_routes` (`MIGRATION_5_6`), justo después de la versión 5 del PR 50 (`isPublic` / `isMine` en `saved_routes`). Las versiones anteriores se migran sin perder datos. Si alguien más sube la versión de Room a la vez, hay que coordinar los números.

| Columna | Qué es |
|---|---|
| `clientId` | UUID de la conversión (clave) |
| `localRouteId` | `local_<clientId>`, la fila de `saved_routes` |
| `requestJson` | La petición de `POST /api/v1/routes` |
| `createdAt`, `attempts`, `lastError` | Orden y seguimiento de los intentos |
| `failed` | Rechazada de forma definitiva |

## Ficheros

| Fichero | Cambio |
|---|---|
| `data/activities/ActivityApiService.kt`, `ActivityTrackRepository.kt`, `RecorridoActividad.kt` | Puntos de la actividad (base compartida con la rama de volver a hacer, mismo commit) |
| `data/routing/RutaDesdeActividad.kt` | Conversión y `DificultadRuta` |
| `data/routing/PendingRouteEntity.kt` | Tabla `pending_routes` y su DAO |
| `data/routing/RutaConvertidaRepository.kt` | Guarda la ruta local y la pone en cola |
| `data/RutetaRoomDb.kt` | Versión 6 y `MIGRATION_5_6` |
| `sync/RouteSyncQueue.kt`, `sync/SyncWorker.kt` | Subida con reintentos |
| `ui/screens/ProfileScreen.kt` | Opción del menú ⋮, diálogo (con el selector «Visibilitat») y aviso |

## Pendiente

- No hay test de la migración en el dispositivo (`MigrationTestHelper`), porque el proyecto no exporta el esquema de Room.
- Una ruta rechazada de forma definitiva se queda solo en el móvil y la app todavía no lo indica en la tarjeta.
