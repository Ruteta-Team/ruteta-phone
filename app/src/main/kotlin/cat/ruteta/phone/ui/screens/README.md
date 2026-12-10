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
