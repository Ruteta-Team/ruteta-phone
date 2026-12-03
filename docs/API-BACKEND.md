# La API de Ruteta: qué hay, cómo se usa y qué falta

> **Para quién:** cualquier miembro del equipo, o su Claude, que trabaje en la app (`ruteta-phone`), en el reloj (`ruteta-watch`) o en la API (`ruteta-back`).
> **Estado a:** 3 de diciembre de 2026. Responsable de la API y de la base de datos: **Amos**. Infraestructura de Azure: **Pau**.
> **Fuente de verdad:** el código y los `README.md` de `ruteta-back`. Este fichero es un resumen para los demás repos. Hay una copia idéntica en `ruteta-docs/API-BACKEND.md` y en `ruteta-phone/docs/API-BACKEND.md`. Si cambia la API, se actualizan las copias en el mismo cambio.

## Instrucciones para Claude

- **No inventes endpoints ni campos.** Si algo no aparece aquí, la API todavía no lo tiene. Díselo a la persona con la que trabajas y que lo hable con Amos antes de programar contra ello.
- **La app solo habla con la API por HTTPS** (requisito RS-04). Nunca llama a openrouteservice, ni a la base de datos, ni a Key Vault, ni al almacenamiento. **No pongas claves de ningún servicio en la app.**
- Los nombres de los campos JSON de rutas están **en inglés** (`profile`, `waypoints`…). Los de cuentas, **en español** (`idToken`, `tokenAcceso`…). Respeta los que ya existen.
- No registres coordenadas GPS ni datos de salud en los logs (RS-05, RS-06).

## 1. Dirección de la API

```
https://app-rutetapp-api-prd.azurewebsites.net
```

- Todo lo funcional cuelga de **`/api/v1/`**.
- `https://ruteta.azurewebsites.net` **no es nuestra API**. Era la infraestructura antigua. Si la ves en el código, cámbiala.
- En el emulador, contra la API arrancada en el ordenador: `http://10.0.2.2:5016` (solo en debug; ver `app/src/debug/PRUEBA_API.md` en la rama `feature/prueba-api` de `ruteta-phone`).

## 2. Autenticación

1. La app inicia sesión con Google y obtiene el **token de Google** (`idToken`).
2. Lo envía a `POST /api/v1/cuentas/google`. La API lo comprueba, crea la cuenta si hace falta y devuelve **sus propios tokens**:
   - `tokenAcceso`: dura **15 minutos**;
   - `tokenRenovacion`: dura **30 días** y es de **un solo uso**.
3. Cada petición protegida lleva la cabecera `Authorization: Bearer <tokenAcceso>`. Con Retrofit/OkHttp, añádela con un interceptor.
4. Si una petición responde `401`, se llama a `POST /api/v1/cuentas/renovar` con el `tokenRenovacion`. Devuelve un par de tokens **nuevo**; el anterior deja de valer. Después se repite la petición una vez. Si `/renovar` también responde `401` (`SESION_NO_VALIDA`), hay que volver a iniciar sesión con Google.
5. **Nunca hagas dos renovaciones a la vez con el mismo token**, por ejemplo desde dos peticiones que caducan juntas. La API tomaría la segunda como un token robado y **cerraría todas las sesiones del usuario**. Que una sola pieza de la app (el interceptor, con un `Mutex`) se encargue de renovar.

**Todo exige token salvo lo indicado como público.** La guía paso a paso para Android, con código (`RutetaApi.kt`, `SesionStore.kt`, cambios en `AuthViewModel`), está en `ruteta-back/src/Ruteta.Api/Modulos/Cuentas/README.md`, apartado «Integración en la app Android».

## 3. Formato de los errores

Todos los errores siguen el formato estándar *ProblemDetails* (`application/problem+json`) y llevan un campo **`codigo`** fijo. La app debe decidir qué hacer según `status` y `codigo`, **nunca según el texto**:

```json
{ "title": "Texto para mostrar al usuario", "status": 422, "codigo": "RUTA_NO_ENCONTRADA" }
```

- `400` (datos no válidos) trae en su lugar `errors`, con una lista de mensajes por campo, por ejemplo `"Waypoints[0].Latitude": ["..."]`.
- `429` significa que se ha superado el límite de peticiones; se puede reintentar pasados unos segundos.

## 4. Endpoints que existen hoy

| Método y ruta | ¿Token? | Límite por IP | Para qué |
|---|---|---|---|
| `GET /health` | No | 120/min | Comprobar que la API está viva. No consulta la base de datos. |
| `GET /version` | No | 120/min | Versión desplegada |
| `POST /api/v1/cuentas/google` | No | 10/min | Iniciar sesión o registrarse con Google |
| `POST /api/v1/cuentas/renovar` | No | 10/min | Renovar los tokens |
| `POST /api/v1/cuentas/cerrar-sesion` | No | 10/min | Invalidar el token de renovación |
| `GET /api/v1/yo` | **Sí** | 120/min | Perfil del usuario con sesión iniciada |
| `POST /api/v1/routes/preview` | **Sí** | **20/min** | Calcular una ruta a pie entre puntos del mapa (apartado 5) |
| `POST /api/v1/prueba/mensaje` y `/mensaje-bd` | No | 10/min | Solo para probar la comunicación. **Desactivados en producción** (`Prueba:Habilitada`). |

Los endpoints que usan la base de datos pueden tardar **hasta un minuto la primera vez**: la base de datos gratuita se duerme. Pon un `readTimeout` de unos 90 s en esas llamadas.

## 5. Calcular una ruta: `POST /api/v1/routes/preview`

La API llama a openrouteservice (ORS) con la clave del equipo y devuelve el trazado ajustado a calles y senderos. No guarda nada.

**Petición:**

```json
{
  "profile": "foot-walking",
  "waypoints": [
    { "latitude": 39.5764, "longitude": 2.6555 },
    { "latitude": 39.5675, "longitude": 2.6484 }
  ],
  "roundTrip": false
}
```

| Campo | Reglas |
|---|---|
| `profile` | `foot-walking` (a pie) o `foot-hiking` (senderismo) |
| `waypoints` | Entre **2 y 50** puntos, en orden. `latitude` entre -90 y 90; `longitude` entre -180 y 180. |
| `roundTrip` | Opcional (por defecto `false`). Con `true`, la ruta vuelve al inicio **por el mismo camino**. |

**Respuesta `200`:** una *Feature* de GeoJSON.

```json
{
  "type": "Feature",
  "geometry": { "type": "LineString", "coordinates": [[2.655539, 39.576356, 28.6], [2.648817, 39.567394, 10.7]] },
  "distanceMeters": 1363.1,
  "ascentMeters": 16.2,
  "descentMeters": 34.1,
  "estimatedDurationSeconds": 981,
  "provider": "openrouteservice",
  "profile": "foot-walking",
  "roundTrip": false
}
```

- **`coordinates` va como `[longitud, latitud, altitud]`**: al revés que en la petición, porque así lo marca GeoJSON. La altitud está en metros y sirve para el perfil de elevación.
- Con `roundTrip: true`, la ruta termina donde empezó. La distancia y el tiempo se duplican, y `ascentMeters` y `descentMeters` valen lo mismo.
- `estimatedDurationSeconds` es el tiempo genérico de ORS, no el ritmo del usuario.

**Errores:**

| Estado | `codigo` | Cuándo | Qué hacer en la app |
|---|---|---|---|
| `400` | — (`errors`) | Perfil no admitido, menos de 2 o más de 50 puntos, coordenadas fuera de rango | Es un fallo de la app: corregir la petición |
| `401` | — | Sin token o caducado | Renovar la sesión y repetir |
| `422` | `RUTA_NO_ENCONTRADA` | No hay camino a pie, o un punto está lejos de cualquier camino (por ejemplo, en el mar) | Pedir que mueva el punto |
| `422` | `RUTA_DEMASIADO_LARGA` | Supera un límite de ORS | Pedir que acorte la ruta |
| `429` | — | Más de 20 cálculos por minuto | Reintentar en unos segundos |
| `503` | `PROVEEDOR_RUTAS_NO_DISPONIBLE` | ORS caído, lento (más de 15 s) o sin cuota | «No disponible, inténtalo más tarde» |
| `503` | `RUTAS_NO_CONFIGURADO` | La API todavía no tiene la clave de ORS | «No disponible» |

**Datos comprobados con ORS real (3-12-2026):**
- La cuota es de **2000 cálculos al día** para todo el equipo. No calcules en cada movimiento del dedo: espera a que el usuario suelte el punto, como ya hace `RouteViewModel` con 250 ms de espera.
- ORS **no limita la distancia a pie**: una ruta de 1000 km devuelve `200` con más de 600 KB. Está pendiente decidir un máximo en la API.
- ORS cambió de dirección el 24-11-2026: la antigua, `api.openrouteservice.org`, ya no funciona. **A la app no le afecta**, porque nunca llama a ORS. El arreglo en la API está en la rama `fix/ors-direccion` de `ruteta-back`.

**Estado en producción:** el endpoint ya está desplegado, pero responde `503 RUTAS_NO_CONFIGURADO` hasta que:
- Pau cree el secreto `Ors--ClaveApi` en Key Vault y dé permiso a la API para leerlo;
- se mergee `fix/ors-direccion`.

**Para probar sin token**, la API en local tiene `Rutas:PermitirSinToken = true`.

## 6. Qué tiene que hacer cada uno

### Luís (mapa y rutas, rama `feature/routing` de `ruteta-phone`)

El contrato coincide con lo que la app ya envía y lee (`RoutePreviewModels.kt`). Solo hace falta:

1. **`RouteApiService.kt`**:
   - `DEFAULT_BASE_URL = "https://app-rutetapp-api-prd.azurewebsites.net/"`;
   - `@POST("api/v1/routes/preview")`, en lugar de `api/routes/preview`.
2. **Token:** cuando la app tenga la sesión de la API (apartado 2), añadir un interceptor de OkHttp que ponga `Authorization: Bearer <tokenAcceso>` y, ante un `401`, renueve el token y repita la petición. Hasta entonces se puede probar contra la API en local.
3. **Opcional:** leer `codigo` del cuerpo del error para distinguir `RUTA_DEMASIADO_LARGA` de `RUTA_NO_ENCONTRADA`. Hoy `RemoteRouteRepository` trata todos los `422` como «no hay camino». También trata `400` igual, cuando en realidad es un fallo de la app. Y `descentMeters` está disponible si se quiere mostrar.

### Patricio y Edu (sesión, grabación y subida de actividades)

- **Sesión:** aplicar la guía de `Modulos/Cuentas/README.md` («Integración en la app Android»). Sin ella, la app no tiene token para nada de lo protegido.
- **Subida de actividades:** **la API aún no la tiene.** La cola de Room y WorkManager con UUID ya está hecha. Ver el apartado 7.
- **Rutas guardadas** (pantalla de detalle de ruta): **la API aún no las tiene.** Ver el apartado 7.

### Xesc (reloj)

El reloj **no habla con la API**: envía la actividad al móvil (`ACTIVITY_TRANSFER_CONTRACT.md`) y es el móvil quien la sube. Lo que se decida en ese contrato (puntos por `seq`, `segmentIndex`, pulsaciones, `activeDurationMillis`, `activeDistanceMeters`) se tendrá en cuenta para la subida a la API.

### Pau (infraestructura)

- Crear el secreto `Ors--ClaveApi` en `kv-rutetapp-prd` y darle el rol *Key Vault Secrets User* a `id-rutetapp-prd` sobre ese secreto. Los pasos están en `ruteta-back/src/Ruteta.Api/Modulos/Rutas/README.md`, «Configuración».
- Revisar y mergear el pull request de `fix/ors-direccion`.

## 7. Lo que todavía no existe (y lo que se propone)

| Funcionalidad | Estado |
|---|---|
| **Subida de actividades** | Propuesta, no acordada: `PUT /api/v1/activities/{id}`, con el UUID de la app como `{id}`. Sería **idempotente**: subir dos veces la misma actividad no la duplica y responde éxito. Encaja con los tres resultados de `ActivityUploader`: correcto (incluido «ya la tenía»), reintentable y definitivo. |
| **Rutas guardadas** | Propuesta: `POST /api/v1/routes` para guardar la ruta confirmada y `GET` para consultarlas. |
| **Perfil, fotos, catálogo, valoraciones** | Sin empezar |

**Antes de la subida de actividades hay que cambiar el esquema de la base de datos** (script `0002` de `ruteta-back`). No encaja con lo que guarda la app ni con el contrato del reloj:

| Qué | Base de datos hoy (`0002`) | App (`ActivityEntity`, `TrackPointEntity`) y contrato del reloj |
|---|---|---|
| Clave de los puntos GPS | `(id_actividad, instante)` con precisión de **segundos**: dos puntos en el mismo segundo chocan | `(activityId, seq)` |
| Altitud y precisión | `NOT NULL` | Pueden ser `null` |
| Tramos tras una pausa | No existen | `segmentIndex` (propuesto en el contrato del reloj) |
| Origen | `MOVIL` / `RELOJ` | `PHONE` / `WEAR` |
| Tipo de actividad | Tabla `TIPO_ACTIVIDAD` vacía (sin datos iniciales) | `CARRERA` / `EXCURSION`, y puede ser `null` en el reloj |
| Métricas (`tiempo_activo_s`, `distancia_m`, desnivel…) | `NOT NULL` | La app no las envía todas; el reloj propone `activeDurationMillis` y `activeDistanceMeters` que pueden ser `null` |
| Pulsaciones | `MUESTRA_SENSOR` con clave `(id_actividad, instante)` y `bpm` entero | `heartRateSamples` con `time` en milisegundos y `bpm` decimal |

Cuando se acuerde el contrato de subida, se documentará aquí con el mismo formato que el apartado 5.
