# PokéScan AI

Copiloto overlay para Pokémon TCG Pocket: burbuja flotante → captura CameraX →
Gemini 4 Hydrogen / GPT-6 Luna → recomendación de 1 línea en el overlay.

Stack: Kotlin · Compose (M3 oscuro) · MVVM + StateFlow · Hilt · Firebase Auth/Firestore ·
Retrofit/OkHttp · CameraX · Foreground Service + SYSTEM_ALERT_WINDOW. minSDK 26 / targetSDK 34.

---

## 1. Firebase setup (obligatorio antes de compilar en serio)

El `app/google-services.json` incluido es un **PLACEHOLDER** para que el proyecto
compile; la app no funcionará contra Firebase hasta reemplazarlo.

1. Ve a https://console.firebase.google.com → **Agregar proyecto** (ej. `pokescan-ai`).
2. Agrega una app **Android** con package `com.pokescan.ai`.
3. Descarga el `google-services.json` real y reemplaza `app/google-services.json`.
4. **Authentication → Sign-in method**: habilita **Correo electrónico/contraseña** y **Google**.
5. Para Google Sign-In agrega tu huella **SHA-1** (debug y release) en
   Project settings → Your apps → Add fingerprint, y vuelve a descargar el JSON:
   ```bash
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
   ```
6. **Firestore Database** → Crear base de datos (modo producción) y publica las reglas
   mínimas incluidas en `firebase/firestore.rules`:
   ```
   match /users/{uid} { allow read, write: if request.auth != null && request.auth.uid == uid; }
   ```
   Puedes publicarlas con la CLI: `firebase deploy --only firestore:rules`
   (el `firebase.json` de la raíz ya apunta al archivo).
7. Las API keys de Gemini/OpenAI NO van aquí: se ingresan en la app
   (Panel → Configuración) y se guardan en `users/{uid}` de Firestore.

> Los model ids `gemini-4-hydrogen` y `gpt-6-luna` se envían tal cual a las APIs,
> según especificación. Si tu cuenta usa otros ids, cámbialos en `ConfigSheet.kt`
> y `UserPreferences.kt`.

## 2. Compilación

Requisitos: JDK 17, Android SDK 34 (Android Studio Koala o superior recommended).

```bash
# Opción A: Android Studio → Open → carpeta PokeScanAI → Sync → Run.

# Opción B: CLI (si el zip no trae gradlew, genera el wrapper una sola vez)
gradle wrapper --gradle-version 8.9
./gradlew assembleDebug          # APK debug
./gradlew installDebug           # instalar en dispositivo conectado
./gradlew assembleRelease        # APK release (minify + shrink activos)
```

APK debug: `app/build/outputs/apk/debug/app-debug.apk`

## 3. Troubleshooting SYSTEM_ALERT_WINDOW (Android 13+)

- **El toggle no abre nada / "Mostrar sobre otras apps" en gris**: si instalaste el
  APK por sideload, Android 13+ bloquea "ajustes restringidos". Ve a
  Ajustes → Apps → PokéScan AI → menú ⋮ → **Permitir ajustes restringidos**, y
  vuelve a intentar. (No aplica si instalas desde Android Studio/Play.)
- **Permiso concedido pero la burbuja no aparece**:
  ```bash
  adb shell appops set com.pokescan.ai SYSTEM_ALERT_WINDOW allow
  adb shell dumpsys appops | grep -A2 pokescan   # verificar
  ```
- **Xiaomi/MIUI/HyperOS**: además del permiso estándar, activa
  Ajustes → Apps → Permisos → **Mostrar ventanas emergentes en segundo plano**.
- **Samsung/OneUI**: Ajustes → Aplicaciones → ⋮ → Acceso especial →
  **Mostrar sobre otras aplicaciones** → PokéScan AI.
- **La burbuja muere a los minutos**: desactiva la optimización de batería para
  la app (Ajustes → Apps → PokéScan AI → Batería → Sin restricciones). El servicio
  es foreground con notificación permanente; si la ocultas/deniegas
  POST_NOTIFICATIONS el servicio sigue vivo, pero el OEM puede matarlo antes.
- **Android 14 (target 34)**: el servicio declara `foregroundServiceType="camera"`
  y el permiso `FOREGROUND_SERVICE_CAMERA`. El permiso de cámara debe estar
  concedido ANTES de arrancar el servicio (la app lo pide en ese orden); si ves
  `SecurityException: Starting FGS with type camera`, revoke y re-concede cámara
  desde el panel.
- **Long press sobre la burbuja** (600 ms) cierra el overlay; también el botón
  "Cerrar" de la notificación.

## 4. Notas de rendimiento

- JPEG al 60% con tope de 400KB (reduce dimensiones si hace falta) — `QuickCapture.kt`.
- Timeout total de red 4s (OkHttp `callTimeout` + `withTimeout`) — `AppModule.kt` / `AiRepository.kt`.
- Cache de última respuesta 5s anti doble-tap — `AiRepository.kt`.
- Spinner mínimo 1.5s en el overlay; la respuesta se muestra con fade-in,
  22sp con auto-size y `maxLines=1`.
- Fallback configurable: "Sin señal. Juega Pikachu EX".
