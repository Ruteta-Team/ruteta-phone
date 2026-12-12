# Pantallas (`ui/screens`)

## Grabar (`RecordScreen.kt`)

Es la pestaña central de la barra inferior. Según el estado de `RecordingManager`, enseña una de estas tres pantallas:

| Estado | Pantalla | Qué hay |
|---|---|---|
| No hay grabación | `RecordPickerScreen` | El mapa con la ubicación y la ruta marcada, si hay alguna, y los botones Córrer y Caminar. |
| Grabando o en pausa | `ActiveRecordingScreen` | El mapa con el seguimiento de la ruta, el cronómetro, las métricas y los botones de pausar, reanudar y finalizar. |
| Finalizada, sin guardar | `FinishedActivityScreen` | El resumen, con los botones de guardar y descartar. |

Las acciones llegan por parámetro desde `MainScaffold`, conectadas a `ActivityRecorder` y `RecordingManager`; las previews de Compose no graban nada.

### Cabecera de `RecordPickerScreen`

Solo lleva, centrado, el indicador de precisión del GPS: verde si la última posición tiene 25 m de error o menos (la que se grabaría), y naranja si no.

Antes había también una X de cerrar y un botón de capas del mapa. Se quitaron (10-12-2026) porque no hacían nada: `MainScaffold` no pasaba `onClose`, y Grabar es una pestaña, así que no hay nada que cerrar. El de capas tenía el `onClick` vacío. Si en el futuro se quiere cambiar el tipo de mapa (por ejemplo, satélite o topográfico), habría que añadir otra capa de teselas en `assets/site/script.js` y una función para cambiarla desde Android.

## Puntos de interés y fotos

Las pantallas que los muestran usan los componentes de `ui/components` (`SeccionPuntosInteres`, `SelectorFoto` y `FotoRuteta`). El funcionamiento completo está en [`data/fotos/README.md`](../../data/fotos/README.md).

| Pantalla | Qué hay |
|---|---|
| `RouteDetailScreen` | Debajo de la descripción, los puntos de interés de la ruta con sus fotos. Solo en las rutas guardadas en la API (`remote_<id>`). |
| `ActivityPoisScreen` | Se abre al tocar una actividad en el perfil: título, fecha, métricas y sus puntos de interés con sus fotos. El menú ⋮ deja cambiarle el nombre y borrarla (ver [`data/activities/README.md`](../../data/activities/README.md)). |
| `ProfileScreen` | El avatar muestra la foto de perfil. Al tocarlo se puede hacer una foto, elegirla de la galería o quitar la propia. El menú de configuración tiene «Editar el nom». |

## Consentimiento de salud y frecuencia cardíaca

Al iniciar sesión, `MainScaffold` consulta el consentimiento de salud del usuario. Si todavía no
consta como respondido, muestra el diálogo `HealthConsentDialog`. «Acceptar i permetre» envía
`PUT /api/v1/consentimientos/salud` con `otorgado = true`; «Ara no» lo envía con
`otorgado = false`. La respuesta se recuerda localmente para no mostrar el diálogo inicial otra
vez para ese usuario. El consentimiento se puede consultar y cambiar desde el menú de ajustes de
`ProfileScreen`: si está desactivado se ofrece activarlo y si está activado se puede retirarlo;
retirarlo informa de que se eliminarán las muestras de frecuencia cardíaca ya guardadas.

La opción del perfil es el único control de consentimiento del servidor. `SyncWorker` no concede
el permiso automáticamente antes de subir actividades de Wear OS: si el usuario selecciona «Ara
no» o retira el consentimiento, el backend recibe ese estado y decide cómo tratar las muestras de
pulso según su contrato.
