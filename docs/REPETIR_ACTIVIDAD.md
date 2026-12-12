# Volver a hacer una actividad

En el resumen de una actividad del Perfil, a la derecha de la distancia, hay un botón redondo lila con el ▶ en oscuro (`RepetirActividadButton`, en `ActivitySummarySheet.kt`). Al pulsarlo:

1. Se carga el recorrido de la actividad con `ActivityTrackRepository`.
2. Se limpia y se aligera con `RecorridoActividad.puntosParaSeguir`.
3. Se marca como ruta a seguir con `RouteSelectionManager.select`, sin contexto, así que no se guarda en Room ni aparece en Perfil > Rutes.
4. Se cierra la hoja y se abre Grabar (`onRepeat` → `onNavigateToRecord`).

Al empezar a grabar, `RouteFollower` va borrando la línea lila a medida que se avanza, igual que con una ruta guardada (ver `routes/follow/README.md`).

**No sube nada a Azure.** Si la actividad se grabó en este móvil, sus puntos están en Room y no hace falta conexión.

## De dónde salen los puntos

`ActivityTrackRepository.puntos(id)`:
- Primero mira Room (`ActivityDao.getPoints`), donde están las actividades grabadas en este móvil.
- Si no hay puntos, por ejemplo si se grabó en otro móvil o en el reloj, los pide a `GET /api/v1/activities/{id}`, que devuelve `trackPoints` (añadido a `ActivityApiService`).

Sin conexión y sin puntos locales, la hoja muestra: «Aquesta activitat no està guardada en aquest mòbil i cal connexió per descarregar-ne el recorregut.»

## Limpieza del recorrido

`RecorridoActividad`, sin Android ni red, con pruebas en `RecorridoActividadTest`:
- Descarta las coordenadas fuera de rango o en (0, 0) y los puntos repetidos seguidos.
- Descarta los saltos del GPS: un punto que exigiría ir a más de 50 m/s (unos 180 km/h) desde el último punto bueno. Sin hora fiable, el límite es de 500 m.
- Deja como mucho 25 000 puntos, repartidos por igual, conservando siempre el inicio y el final.

## Ficheros

| Fichero | Cambio |
|---|---|
| `data/activities/ActivityApiService.kt` | `GET api/v1/activities/{id}` con `RemoteActivityDetail` y `RemoteTrackPoint` |
| `data/activities/ActivityTrackRepository.kt` | Puntos desde Room o desde la API |
| `data/activities/RecorridoActividad.kt` | Limpieza y reparto de los puntos |
| `ui/screens/ActivitySummarySheet.kt` | Hueco `distanceAction` junto a la distancia y `RepetirActividadButton` |
| `ui/screens/ProfileScreen.kt` | `ProfileActivitySummarySheet` pone el botón y abre Grabar |
