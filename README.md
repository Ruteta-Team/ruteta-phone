# Ruteta Auth

Proyecto Android (Kotlin + Jetpack Compose) con solo las pantallas de **bienvenida, inicio de sesión,
registro y perfil**. El acceso es **únicamente con Google**, mediante **Credential Manager**.

- `applicationId` / paquete: `cat.ruteta.auth` (distinto del de Ruteta, para poder tener ambas apps instaladas)
- Versiones de AGP, Kotlin, Compose y Gradle: las mismas que tu proyecto original.

## Antes de ejecutar: configurar Google (obligatorio)

Sin esto el botón de Google devolverá un error. La app lo detecta y te lo dice en pantalla.

1. En [Google Cloud Console](https://console.cloud.google.com/) crea (o elige) un proyecto.
2. Configura la **pantalla de consentimiento de OAuth** (Google Auth Platform). Si queda en modo
   "Pruebas", añade tu cuenta de Google como **usuario de prueba**.
3. **Credenciales → Crear credenciales → ID de cliente de OAuth → Android**
   - Nombre del paquete: `cat.ruteta.auth`
   - Huella SHA-1 del certificado de depuración: `./gradlew signingReport` (variante `debug`)
   - Este ID no se copia en ningún sitio: Google lo asocia por paquete + SHA-1.
4. **Credenciales → Crear credenciales → ID de cliente de OAuth → Aplicación web**
   - Copia el ID de cliente (`xxxx.apps.googleusercontent.com`).
   - Pégalo en `app/src/main/res/values/strings.xml`, en `google_web_client_id`.
5. Prueba en un dispositivo o emulador **con Google Play Services** y una cuenta de Google añadida.

Para una build `release` (o desde Google Play) necesitas además registrar el SHA-1 de esa firma
como otro cliente de Android.

## Cómo funciona

| Pantalla | Qué hace |
|---|---|
| Bienvenida | **LOG IN** y **REGISTER** abren directamente el selector de cuentas de Google. |
| LOG IN | Si la cuenta de Google **no está registrada → error**. Si lo está → perfil. |
| REGISTER | Si la cuenta ya estaba registrada → error ("inicia sesión"). Si es nueva → pantalla de nombre de usuario. |
| Nombre de usuario | Pide el **nombre de usuario**. El **nombre** se toma de la cuenta de Google, y el usuario se sugiere a partir de él (`Edu Aguiló` → `eduaguilo`). |
| Perfil | Avatar con iniciales, nombre, `@usuario` y actividades de ejemplo firmadas con el nombre del usuario. Cerrar sesión desde el engranaje. |

Cualquier error (cuenta no registrada, ya registrada, usuario en uso, fallo de Google...) sale en un
aviso que baja desde la parte superior y se cierra solo a los 4 segundos o al tocarlo.

La sesión se guarda: al reabrir la app, si había sesión se entra directo al perfil.

Se usa `GetSignInWithGoogleOption` (el flujo del botón "Sign in with Google") tanto en login como en
registro. Es el que permite elegir cualquier cuenta del dispositivo o añadir una nueva; el otro
(`GetGoogleIdOption` con `filterByAuthorizedAccounts`) solo ofrece cuentas ya usadas en la app y
no sirve para registrar a nadie nuevo. Qué cuenta está "registrada" lo decide la app, no Google.

## Limitación importante: no hay backend

Los usuarios se guardan **solo en el dispositivo** (`LocalUserRepository`, SharedPreferences).
Una cuenta registrada en un móvil **no existe** en otro, ni tras desinstalar la app.

`UserRepository` es una interfaz con funciones `suspend` pensada para esto: para usar Firebase,
Supabase o tu propia API, crea otra implementación y cámbiala en `AuthViewModel`. La UI no cambia.
Con un backend real, además, deberías enviarle el `idToken` de Google y **verificarlo en el servidor**
(aquí no se usa porque no hay servidor).

Los usuarios se identifican por el correo de la cuenta de Google.

## Si algo falla

- **El selector se cierra solo / "cancelado" sin que hayas hecho nada**: casi siempre es SHA-1 o
  nombre de paquete mal puestos en el cliente de Android, o tu cuenta no está como usuario de prueba.
- **"No hay ninguna cuenta de Google disponible"**: el dispositivo no tiene ninguna cuenta añadida.
- **"Falta configurar google_web_client_id"**: no has pegado el ID de cliente web (paso 4).

## Estructura

```
app/src/main/kotlin/cat/ruteta/auth/
├── MainActivity.kt
├── auth/        GoogleAuthClient (Credential Manager), AuthViewModel, UsernameRules
├── data/        UserProfile, UserRepository (+ LocalUserRepository)
├── navigation/  RutetaApp (NavHost)
└── ui/          theme/, components/, screens/
```

Los datos de ejemplo del perfil (estadísticas, actividades y rutas) son los de tu diseño original;
no son reales.
