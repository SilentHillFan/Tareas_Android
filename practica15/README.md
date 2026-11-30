# Práctica 15 — Notificaciones Locales y Push Notifications

Aplicación en **Kotlin + Jetpack Compose** que configura y dispara **notificaciones locales**
(NotificationChannel, NotificationManager, PendingIntent) e integra **Firebase Cloud Messaging (FCM)**
para recibir mensajes push, mostrar el token del dispositivo, procesar el *data payload* y navegar
por **deep link**.

- **Paquete / applicationId:** `com.example.practica15`
- **minSdk:** 24 · **targetSdk / compileSdk:** 37

---

## Parte A — Notificaciones locales

| Elemento | Ubicación |
|---|---|
| Canales y construcción de notificaciones | `NotificacionHelper.kt` |
| Botones por nivel de importancia y permiso | `ui/Pantallas.kt` → `PantallaInicio` |
| Pantalla de destino de la notificación | `ui/Pantallas.kt` → `PantallaDetalle` |
| `PendingIntent` y deep link | `NotificacionHelper.crearPendingIntent()` |

**Tres canales** registrados al arrancar (obligatorio desde Android 8.0):

| Canal | Id | Importancia |
|---|---|---|
| Urgente | `canal_urgente` | `IMPORTANCE_HIGH` (sonido + vibración) |
| General | `canal_normal` | `IMPORTANCE_DEFAULT` (sonido) |
| Informativo | `canal_baja` | `IMPORTANCE_LOW` (solo bandeja) |

Al tocar la notificación, el `PendingIntent` (`FLAG_IMMUTABLE`) abre `MainActivity` con la URI

```
practica15://detalle/{pantalla}?id={id}&origen={origen}
```

declarada en el `AndroidManifest.xml` **y** en la ruta del `NavHost`, que resuelve la navegación
hacia `PantallaDetalle`. Si el deep link no casa, existe un respaldo por extras
(`pantalla`, `id`, `origen`).

**Permiso `POST_NOTIFICATIONS` (Android 13+):** se solicita en tiempo de ejecución con
`ActivityResultContracts.RequestPermission()`; en versiones anteriores se comprueba
`NotificationManagerCompat.areNotificationsEnabled()`.

---

## Parte B — Firebase Cloud Messaging

### Configuración de Firebase (obligatorio antes de compilar)

1. Entrar a [console.firebase.google.com](https://console.firebase.google.com/) con la cuenta del
   estudiante.
   > **Requisito previo:** la cuenta de Google debe tener activada la **verificación en 2 pasos
   > (MFA)**; sin ella, Firebase Console no deja entrar y la API `addFirebase` devuelve
   > `403 PERMISSION_DENIED`.
2. **Crear proyecto** (por ejemplo `practica15-ayala`). Google Analytics es opcional y puede
   desactivarse.
3. En *Project settings → Your apps → Add app*, elegir **Android**:
   - **Android package name:** `com.example.practica15` (debe coincidir exactamente con el
     `applicationId` de `app/build.gradle.kts`).
   - Registro de nickname opcional (`practica15`).
4. Descargar el archivo **`google-services.json`** y colocarlo en:
   ```
   practica15/app/google-services.json
   ```
   > El archivo de esta práctica (`project_id: practica-15-ayala`,
   > `package_name: com.example.practica15`) viene incluido en el repositorio
   > para que el proyecto compile al clonarlo. **Si desarrollas tu propia app,
   > genera tu propio archivo** repitiendo los pasos 1–4 con tu cuenta: los
   > valores (project number, app id y api key) son propios de cada proyecto.

### Integración en Gradle

- Plugin `com.google.gms.google-services` (`google-services` **4.6.0**):
  declarado con `apply false` en `build.gradle.kts` (raíz) y aplicado en `app/build.gradle.kts`.
- Dependencias con **Firebase BoM 35.2.0**:
  ```kotlin
  implementation(platform(libs.firebase.bom))
  implementation(libs.firebase.messaging)
  ```

### Componentes de la Parte B

| Elemento | Ubicación |
|---|---|
| Recepción de mensajes (`onMessageReceived`, `onNewToken`) | `MiFirebaseMessagingService.kt` |
| Estado compartido (token + último payload) | `EstadoFirebase.kt` |
| Token en pantalla con botones *Copiar* / *Actualizar* | `ui/Pantallas.kt` → tarjeta FCM |
| Registro del servicio | `AndroidManifest.xml` (`MESSAGING_EVENT`) |

**Flujo de un mensaje push:**

1. El usuario abre la app y ésta pide el **token FCM** (`FirebaseMessaging.getInstance().token`).
2. Se copia el token y se envía un mensaje desde **Firebase Console**
   (*Cloud Messaging → New campaign → Single device → Registration token*) o desde **Postman**.
3. `onMessageReceived` procesa el **data payload** (`pantalla`, `id`, `titulo`, `mensaje`),
   lo publica en la interfaz y muestra una notificación construida con `NotificacionHelper`.
4. Al tocar la notificación, el `PendingIntent` navega por deep link a `PantallaDetalle`
   con los datos recibidos.

### Campos del data payload

| Clave | Descripción |
|---|---|
| `pantalla` | Nombre del destino (`push`, `detalle`, …) |
| `id` | Identificador que se muestra en la pantalla de destino |
| `titulo` | Título de la notificación (opcional) |
| `mensaje` | Cuerpo de la notificación (opcional) |

Ejemplo de payload para enviar desde Firebase Console → *Additional options → Custom data*:

```
pantalla = push
id       = 42
titulo   = Push de prueba
mensaje  = Navegacion por deep link
```

> **Nota sobre segundo plano:** cuando el mensaje llega con la app en segundo plano, el sistema
> muestra la notificación y, al tocarla, entrega el *data payload* como extras al `Intent` de
> `MainActivity`. El respaldo por extras de `AppNavegacion` se encarga de navegar a
> `PantallaDetalle`. Con la app en primer plano, `onMessageReceived` construye la notificación
> con el deep link directamente.

---

## Estructura del proyecto

```
practica15/
├── app/src/main/java/com/example/practica15/
│   ├── MainActivity.kt                  # NavHost, intents pendientes y deep links
│   ├── NotificacionHelper.kt            # Canales, notificación y PendingIntent
│   ├── MiFirebaseMessagingService.kt    # Servicio FCM (Parte B)
│   ├── EstadoFirebase.kt                # Token y último payload recibido
│   └── ui/
│       ├── Pantallas.kt                 # PantallaInicio y PantallaDetalle
│       └── theme/                       # Tema Compose
├── app/src/main/AndroidManifest.xml     # Permisos, deep link y servicio FCM
├── gradle/libs.versions.toml            # Versiones (google-services, firebase-bom)
└── README.md
```

## Compilar e instalar

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
