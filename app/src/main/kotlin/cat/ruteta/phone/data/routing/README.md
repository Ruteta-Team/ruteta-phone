# Módulo de Enrutamiento (`cat.ruteta.phone.data.routing`)

Este paquete contiene la capa de datos y el cliente de red para el cálculo, previsualización e integración de rutas peatonales sobre el mapa interactivo en la aplicación Android Ruteta.

---

## 1. Responsabilidad y Arquitectura

El módulo se encarga de:
* Construir las peticiones DTO (`RoutePreviewRequest`) a partir de la lista de waypoints y el perfil seleccionado por el usuario.
* Comunicarse mediante **Retrofit 2** y **OkHttp 3** con la API en Azure (`POST api/v1/routes/preview`).
* Parsear respuestas en formato GeoJSON (`LineString`) y métricas (`distanceMeters`, `ascentMeters`, `estimatedDurationSeconds`).
* Manejar de forma resiliente las excepciones de red y transformar las respuestas de error JSON de la API en mensajes entendibles para el usuario.

---

## 2. Contrato de la API Backend

El contrato REST oficial utilizado por este módulo está definido y documentado en:
* 📄 [`ruteta-docs/API-BACKEND.md`](../../../../../../../../../ruteta-docs/API-BACKEND.md) (Apartado 5: *Previsualización de rutas*).
* 📄 `ruteta-back/src/Ruteta.Api/Modulos/Rutas/README.md`

### Endpoint de Previsualización:
* **Método**: `POST api/v1/routes/preview`
* **Host por defecto**: `https://app-rutetapp-api-prd.azurewebsites.net/`
* **Autenticación**: Requiere cabecera `Authorization: Bearer <token_acceso>`.

---

## 3. Estructura de Ficheros

| Fichero | Descripción |
|---|---|
| `RouteApiService.kt` | Interfaz Retrofit (`@POST("api/v1/routes/preview")`) y objeto `RouteNetworkClient` con la configuración de OkHttp, Gson y timeout. |
| `RoutePreviewModels.kt` | Data classes DTO (`RoutePreviewRequest`, `WaypointDto`, `RoutingProfile`, `RoutePreviewResponse`, `GeoJsonGeometry`, `RouteMetrics`). |
| `RouteRepository.kt` | Interfaz `RouteRepository` y clase `RemoteRouteRepository` que ejecuta las llamadas en `Dispatchers.IO`, parsea respuestas y extrae los códigos de error JSON. |
| `README.md` | Documentación técnica del paquete de enrutamiento. |

---

## 4. Gestión de Errores por Código (`codigo`)

`RemoteRouteRepository` analiza las respuestas no exitosas parseando el cuerpo de error JSON devuelto por la API:

```json
{
  "codigo": "RUTA_NO_ENCONTRADA",
  "title": "No hay un camino a pie entre los puntos..."
}
```

Mapeo de respuestas a mensajes en la UI:
* **HTTP 401**: `"Tu sesión ha caducado. Vuelve a iniciar sesión."`
* **`codigo == "RUTA_NO_ENCONTRADA"`**: `"No hay un camino a pie entre los puntos. Mueve los que estén lejos de un camino."`
* **`codigo == "RUTA_DEMASIADO_LARGA"`**: `"La ruta es demasiado larga. Acórtala."`
* **HTTP 429**: `"Demasiadas rutas seguidas. Espera unos segundos."`
* **HTTP 500..599**: `"El servicio de rutas no está disponible. Inténtalo más tarde."`
* **Fallback**: `"Error al calcular la ruta (HTTP <code/>)."`

---

## 5. Autenticación y Renovación de Token (Fase 2 - Pendiente de `dev`)

Cuando la PR #26 (`feature/inicio-sesion-api`) se fusione en `dev`, este módulo incorporará la clase `AutenticacionRuteta` que implementa `Interceptor` y `Authenticator` de OkHttp:
* **Interceptor**: Inyecta automáticamente el token de acceso `Bearer <token>` almacenado en `SesionStore`.
* **Authenticator**: Si la API responde `401`, renueva la sesión mediante `RutetaApi.renovar()` utilizando un cerrojo de concurrencia (`synchronized(BLOQUEO)`) para garantizar que nunca existan dos renovaciones simultáneas con el mismo token de renovación.

---

## 6. Pruebas y Verificación

1. **Pruebas unitarias**: `RouteViewModelTest` y `RemoteRouteRepositoryTest` en `app/src/test/kotlin/cat/ruteta/phone/`.
2. **Prueba de vista previa Compose**: `MapScreenPreview` utiliza un `PreviewRouteRepository` simulado para evitar instanciar OkHttpClient/Network durante la inspección en Layoutlib.
