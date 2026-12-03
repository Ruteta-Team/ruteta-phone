# Ruteta – app Android (`ruteta-phone`)

App Android (Kotlin) de Ruteta para planificar, grabar y registrar rutas de senderismo y running por Mallorca. Es un proyecto de 6 personas de la UIB. La API está en `ruteta-back`, la documentación en `ruteta-docs` y la app del reloj (Wear OS) en `ruteta-watch`.

## Integración con la API

Todo lo que la app necesita saber de la API (dirección, inicio de sesión y tokens, formato de los errores, endpoints que existen, contrato del cálculo de rutas y lo que todavía falta) está en:

@docs/API-BACKEND.md

Reglas clave:
- La app **solo** habla con la API por HTTPS (`https://app-rutetapp-api-prd.azurewebsites.net/api/v1/...`). Nunca con openrouteservice, la base de datos ni Azure directamente, y nunca con claves de servicios en el código.
- No programes contra endpoints que no estén en ese documento. Si hace falta uno nuevo, se acuerda antes con Amos, que lleva la API.
