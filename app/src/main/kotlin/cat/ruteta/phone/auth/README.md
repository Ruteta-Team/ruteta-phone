# Registro e inicio de sesión

La app entra en Ruteta con la cuenta de Google del usuario. Google solo confirma quién es; **quién está registrado y con qué nombre de usuario lo decide la API de Ruteta**, que guarda las cuentas en la base de datos. En el móvil solo se guarda la sesión.

## Cómo funciona

```
Botón de la app ──► Google (selector de cuentas) ──► token de Google
                                                        │
                                                        ▼
                                  API de Ruteta: POST /api/v1/cuentas/google
                                                        │
                                                        ▼
                         sesión de Ruteta (token de acceso + token de renovación)
                                guardada en el móvil (SesionStore)
```

| Botón | Qué hace |
|---|---|
| **Iniciar sesión** | Pide la cuenta de Google y pregunta a la API sin crear cuenta. Si existe, entra. Si no, avisa: «Esta cuenta de Google (…) aún no está registrada. Regístrate primero.» |
| **Registrarse** | Pide la cuenta de Google y pregunta a la API. Si ya existe, entra directamente. Si no, pasa a la pantalla del nombre de usuario. |
| **Registrarse → nombre de usuario** | Crea la cuenta en la API con el nombre elegido. Si ya lo tiene otra persona, avisa para que elija otro. |
| **Cerrar sesión** | Anula la sesión también en la API (el token guardado deja de valer) y la borra del móvil. |

Al abrir la app, si hay una sesión guardada, entra sin pedir nada.

## Ficheros

| Fichero | Qué es |
|---|---|
| `auth/GoogleAuthClient.kt` | Selector de cuentas de Google con Credential Manager. Devuelve el correo, el nombre y el **token de Google** (`idToken`), que caduca a la hora. |
| `auth/AuthViewModel.kt` | Lógica de los botones: llama a la API y decide a qué pantalla ir o qué aviso mostrar. |
| `auth/UsernameRules.kt` | Reglas del nombre de usuario: de 3 a 20 caracteres, minúsculas, números, `.` y `_`. Son las mismas que comprueba la API. |
| `data/RutetaApi.kt` | Llamadas a la API: iniciar sesión o registrarse, renovar la sesión y cerrarla. |
| `data/SesionStore.kt` | Sesión guardada en el almacenamiento privado de la app: tokens, nombre, nombre de usuario y correo. |
| `res/xml/reglas_copia.xml` y `reglas_copia_antiguas.xml` | Dejan la sesión fuera de las copias de seguridad de Android, para que los tokens no salgan del móvil. |

El contrato completo de la API (peticiones, respuestas y códigos de error) está en el repositorio `ruteta-back`, en `src/Ruteta.Api/Modulos/Cuentas/README.md`.

## Configuración

| Qué | Dónde | Valor |
|---|---|---|
| Identificador de cliente web de Google | `res/values/strings.xml` (`google_web_client_id`) | El del proyecto de Google Cloud del equipo: `878274850077-2n42odm6v25380a64a4iv9kq7n98gv6s.apps.googleusercontent.com`. No es secreto. |
| Dirección de la API | `data/RutetaApi.kt` | `https://app-rutetapp-api-prd.azurewebsites.net` |
| Firma de la app | Fichero `debug.keystore` de la carpeta `.android` de cada usuario | La **firma común del equipo** (huella SHA-1 `98:CD:43:96:26:69:63:77:CD:6B:85:D8:4E:9F:7E:9A:CB:98:AB:29`). Se reparte en un zip con su guía por la carpeta privada del equipo, no por el repositorio. |

Google solo deja entrar a la app si está firmada con una firma registrada en Google Cloud. Con otra firma, el selector de cuentas se cierra sin entrar.

## Cómo probarlo

Sirve un móvil real o el emulador de Android Studio con una imagen **con Google Play**.

1. Instalar la firma común (ver su guía).
2. En el móvil o el emulador, añadir una cuenta de Google en **Ajustes → Contraseñas, llaves de acceso y cuentas → Añadir cuenta → Google**, y completar el proceso hasta que la cuenta aparezca en la lista.
3. Instalar la app con **Run** desde Android Studio.
4. **Iniciar sesión**: debe avisar de que la cuenta no está registrada.
5. **Registrarse** y elegir un nombre de usuario: debe entrar.
6. **Cerrar sesión** e **Iniciar sesión** otra vez: debe entrar con el mismo nombre de usuario.

La primera petición puede tardar hasta un minuto: la base de datos se duerme cuando no se usa y tarda en despertar. La app espera hasta 90 segundos.

## Si algo falla

| Síntoma | Causa probable |
|---|---|
| Al pulsar el botón no pasa nada | El selector de Google se ha cancelado. Suele ser que no hay ninguna cuenta de Google en el dispositivo o que la app no está firmada con la firma común. |
| «No hay ninguna cuenta de Google disponible en este dispositivo» | Falta añadir una cuenta de Google en los ajustes del dispositivo. |
| «No se ha podido conectar con Ruteta» | Sin conexión a internet o la API no responde. |
| «Ha pasado demasiado tiempo. Vuelve a elegir tu cuenta de Google» | El token de Google caduca a la hora: si se deja la pantalla del nombre de usuario abierta más tiempo, hay que volver a empezar. |

## Pendiente

- **Renovar la sesión.** El token de acceso dura 15 minutos. Cuando otras pantallas llamen a la API (por ejemplo, para subir actividades), tendrán que enviar `Authorization: Bearer <tokenAcceso>` y, si reciben `401`, llamar a `RutetaApi.renovar(...)`, guardar los tokens nuevos con `SesionStore.guardarTokens(...)` y repetir la petición una vez. Si la renovación también responde `401`, hay que volver a la pantalla de inicio de sesión. Conviene que una sola parte de la app se encargue de renovar, para no hacer dos renovaciones a la vez con el mismo token.
- **`data/UserRepository.kt`** (usuarios guardados solo en el móvil) ya no se usa para la cuenta. Se puede borrar cuando no haga falta en ninguna otra parte.
