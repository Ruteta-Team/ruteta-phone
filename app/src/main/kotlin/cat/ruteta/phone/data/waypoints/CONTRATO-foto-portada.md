# Propuesta de contrato: foto de portada de rutas y actividades

Para Amos (backend). La app elegirá como portada una de las fotos de los puntos de interés (waypoints) de la ruta o actividad, o ninguna.

## Endpoints nuevos

| Método | Endpoint | Cuerpo | Respuesta |
| --- | --- | --- | --- |
| PUT | `/api/v1/routes/{id}/cover` | `{ "photoId": 31 }` | 200 con la ruta (`RemoteSavedRoute`) |
| DELETE | `/api/v1/routes/{id}/cover` | — | 204 (la ruta se queda sin portada) |
| PUT | `/api/v1/activities/{id}/cover` | `{ "photoId": 31 }` | 200 con el resumen de la actividad |
| DELETE | `/api/v1/activities/{id}/cover` | — | 204 |

- `photoId` tiene que ser una foto de un punto de interés de esa misma ruta o actividad. Si no lo es: 400 `codigo = "FOTO_NO_ES_DE_LA_RUTA"`.
- Solo el autor de la ruta o actividad puede cambiar la portada: si no, 403 `codigo = "SIN_PERMISO"`.
- Si se borra la foto o su punto de interés, la portada vuelve a quedar vacía (`null`).

## Campo nuevo en las respuestas

`GET /api/v1/routes`, `GET /api/v1/routes/{id}` y `GET /api/v1/activities` añaden:

```json
"coverPhotoUrl": "/api/v1/photos/31"   // o null si no hay portada
```

Es la misma URL relativa que `RemotePhoto.url`: la app la pide con el token, igual que las demás fotos.
