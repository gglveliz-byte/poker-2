# PokerScan AI

Proyecto Android para teléfonos con Android 8.0 o superior. Paquete `com.pokerscan.ai`.
Se instala aparte de la otra app (`com.pokescan.ai`), así que pueden convivir en el mismo teléfono.
Analiza una mesa de póker desde una captura de la galería o desde la burbuja flotante.
La burbuja usa MediaProjection solo para tomar un fotograma; no graba vídeo.

## Prueba rápida sin Firebase ni Render

La app incluye un modo local para probar solo con el PC y el teléfono en la misma Wi-Fi.
Pega tus claves en `server/.env`, ejecuta `INICIAR_BACKEND.bat` e instala
`apk/PokerScanAI-debug.apk`. Los pasos completos están en `PRUEBA_RAPIDA.md`.

## Analizar una captura (sin burbuja)

1. Toma una captura de la mesa de póker.
2. Abre la app y pulsa **Analizar captura**.
3. Elige la imagen de la galería.
4. La app muestra la jugada: Fold, Check, Call, Apuesta o Subir.

Este modo no activa MediaProjection ni muestra el icono de transmisión.

## 1. Conectar Firebase

1. Instala Android Studio, JDK 17, Android SDK Platform 35 y Build Tools 35.0.0.
   Abre la carpeta que contiene `settings.gradle.kts`. Gradle Wrapper descarga Gradle 8.11.1.
2. En [Firebase Console](https://console.firebase.google.com/) crea o selecciona tu proyecto.
   Registra una aplicación Android con el identificador exacto `com.pokerscan.ai`.
3. Ejecuta `./gradlew :app:signingReport` o `.\gradlew.bat :app:signingReport` en PowerShell.
   Añade las huellas SHA-1 y SHA-256 de la variante debug a la aplicación en Firebase.
   Si firmas con otro certificado, añade también sus huellas.
4. En Authentication habilita Correo electrónico/contraseña y Google. Elige el correo de soporte.
   Descarga el archivo actualizado y colócalo en `app/google-services.json`.
   El cliente OAuth web del JSON genera el recurso `default_web_client_id`.
5. Crea la base de datos predeterminada de Cloud Firestore en modo producción.
   Publica `firebase/firestore.rules` en la pestaña Reglas de una base dedicada a esta app.
   En una base compartida integra el bloque de usuarios con las reglas existentes antes de publicar.
   Con Firebase CLI y una base dedicada también puedes ejecutar lo siguiente desde la raíz.

```sh
firebase login
firebase deploy --only firestore:rules --project TU_ID_DE_PROYECTO
```

La ruta `users/{uid}` guarda únicamente modelo, razonamiento y envío automático.
Las claves de IA permanecen cifradas con Android Keystore en este dispositivo por usuario.
Al reinstalar o cambiar de teléfono, introduce las claves de nuevo.
El proyecto se puede compilar sin el JSON para revisar el acceso. Para autenticarte,
usar el panel y probar la captura debes añadir el JSON real y volver a compilar.

## 2. Compilar e instalar

En Windows PowerShell, desde la raíz del proyecto, con un teléfono autorizado por USB.

```powershell
.\gradlew.bat clean :app:assembleDebug
.\gradlew.bat :app:installDebug
```

En macOS o Linux usa los siguientes comandos.

```sh
chmod +x gradlew
./gradlew clean :app:assembleDebug
./gradlew :app:installDebug
```

El APK generado queda en `app/build/outputs/apk/debug/app-debug.apk`.
Si usas la terminal configura ANDROID_HOME con la ruta del SDK o crea local.properties con sdk.dir.
Si Android indica una firma incompatible, usa el certificado anterior o desinstala la compilación
previa tras guardar lo que necesites. Desinstalar borra las claves locales.

## 3. Usar la burbuja

- Inicia sesión y abre Configuración. Sin backend, pega tu clave del proveedor elegido y guarda.
  Con backend, las claves se configuran en el servidor y la app oculta esos campos.
- En Bajo, Gemini usa `low` y GPT-6 Luna usa `none`. Medio y Alto usan `medium` y `high`.
- Activa la burbuja y concede el acceso especial y el permiso de captura. En Android 14+
  elige solo la aplicación de póker cuando el sistema lo permita. Deja la mesa visible.
- Toca para capturar, arrastra para mover y mantén pulsado para cerrar. Con envío automático
  desactivado toca la tarjeta para confirmar en 15 segundos. Sin confirmación se descarta la imagen.
- Test Captura inicia una sesión temporal si no hay una activa. Selecciona la pantalla que quieres
  probar. Una pantalla sin mesa permite comprobar el flujo, pero la jugada puede carecer de sentido.
- Solo se conecta la superficie de captura al tocar. La imagen se procesa en memoria y se comparte
  con el proveedor elegido. Evita capturar datos privados o claves. No se guarda en Firestore.
- El indicador dura al menos 1,5 s mientras avanza la consulta. El objetivo de 3 s depende del
  dispositivo, la conexión y el modelo. La llamada expira a los 4 s. La caché dura 5 s por configuración.
- Si la API falla o no respeta el formato, se muestra el texto fijo de `fallback` en
  `app/src/main/res/values/styles.xml`. Puedes cambiarlo y recompilar. Ese mensaje no analiza la mesa.

## 4. Permisos y diagnóstico en Android 13 o superior

| Síntoma | Solución |
| --- | --- |
| No aparece la burbuja | Abre Ajustes → Aplicaciones → Acceso especial → Mostrar sobre otras apps → PokerScan AI. Activa el permiso, vuelve y pulsa de nuevo. |
| Android abre una lista de aplicaciones | Selecciona PokerScan AI manualmente. El permiso SYSTEM_ALERT_WINDOW es un acceso especial. |
| No aparece la notificación | Revisa Ajustes → Notificaciones → PokerScan AI. El permiso de notificaciones es independiente de la superposición. |
| La captura se detiene al bloquear o cambiar la sesión | Vuelve a activar la burbuja y acepta el diálogo del sistema. Android 14+ requiere consentimiento nuevo por sesión. |
| Pantalla negra o sin superposición | Comprueba Test Captura. Algunas apps bloquean capturas o ventanas superpuestas. Respeta esa restricción. |
| Google no inicia sesión | Verifica el paquete, las huellas del certificado y el cliente web. Descarga de nuevo el JSON tras activar Google y recompila. |
| No se guardan los ajustes | Comprueba que la base predeterminada y las reglas corresponden al proyecto del JSON. |
| Aparece el texto de respaldo | Revisa la red, la clave, la cuota y el acceso al modelo. Prueba el nivel Bajo. |

Para consultar el permiso con ADB y abrir su pantalla de ajustes, usa lo siguiente.

```sh
adb shell appops get com.pokerscan.ai SYSTEM_ALERT_WINDOW
adb shell am start -a android.settings.action.MANAGE_OVERLAY_PERMISSION -d package:com.pokerscan.ai
```

## 5. Backend en la nube con .env (opcional)

La carpeta `server/` contiene un backend Node para desplegar en Render con las claves de IA
en variables de entorno, fuera del APK. La app se conecta añadiendo `BACKEND_URL` en
`local.properties` y recompilando. Instrucciones completas en `server/README.md`.
