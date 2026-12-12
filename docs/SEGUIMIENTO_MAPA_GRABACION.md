# El mapa sigue al usuario mientras graba

## Qué hace

Mientras se graba una actividad (`ActiveRecordingScreen`), la cámara del mapa sigue la última posición del GPS. El usuario queda en el centro de la parte del mapa que se ve, es decir, por encima del panel inferior del cronómetro y los botones, y no en el centro de la pantalla, donde lo taparía el panel.

## Cuándo deja de seguir

Si el usuario arrastra el mapa con el dedo, el seguimiento se para, para que pueda mirar otra zona sin que el mapa lo devuelva a su posición. Aparece entonces arriba a la izquierda, debajo de la etiqueta del tipo de actividad, un botón redondo con el icono de mi ubicación. Al pulsarlo, el mapa vuelve a centrarse y a seguir al usuario.

El zoom, con los botones o con dos dedos, no para el seguimiento.

## Cómo está hecho

- **`assets/site/script.js`** (Leaflet):
  - `window.setFollowUser(activo, altoPanel)` activa o desactiva el seguimiento. `altoPanel` es el alto, en px CSS, que tapa el panel inferior.
  - Con el seguimiento activo, `updateUserLocation` mueve el mapa con `panToUser`, que desplaza el centro la mitad de `altoPanel` hacia abajo.
  - El evento `dragstart` solo salta cuando arrastra el usuario, no con `panTo` ni `setView`. Desactiva el seguimiento y llama a `AndroidBridge.onUserMovedMap()`.
- **`ui/screens/MapScreen.kt`**: tiene tres parámetros nuevos, que por defecto dejan el mapa como antes:
  - `followUserLocation: Boolean = false`: si la cámara sigue al usuario.
  - `followBottomInsetDp: Int = 0`: alto que tapa el panel inferior. En el WebView, 1 dp equivale a 1 px CSS.
  - `onUserMovedMap: () -> Unit = {}`: se llama cuando el usuario arrastra el mapa, a través de `MapJavaScriptBridge`.
- **`ui/screens/ActiveRecordingScreen.kt`**: guarda el estado `siguiendoUbicacion`, que empieza en `true`, mide el alto del panel inferior con `onSizeChanged` y muestra el botón de centrar cuando el seguimiento está parado.

Fuera de la grabación, como en la pestaña Mapa o en la elección del tipo de actividad, no cambia nada.
