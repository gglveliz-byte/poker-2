# Prueba rápida (sin Firebase y sin Render)

La app está compilada en **modo local**: entra directo, sin login, y usa el backend de tu PC.
Solo necesitas el teléfono y el PC en la misma Wi-Fi.

## 1. Pega tus claves

Doble clic en `ABRIR_CLAVES.bat` (o abre `server\.env`) y rellena:

```env
GEMINI_API_KEY=tu_clave_de_Gemini
OPENAI_API_KEY=tu_clave_de_OpenAI
```

Guarda y cierra el Bloc de notas. No hace falta tocar nada más.

## 2. Arranca el backend

Doble clic en `INICIAR_BACKEND.bat`. Deja la ventana abierta.

Comprueba en el navegador del PC:

```
http://192.168.0.35:3000/health
```

Debe devolver `"gemini":true` o `"openai":true` según la clave que hayas puesto.
Si Windows pregunta por el firewall, pulsa **Permitir** en redes privadas.

## 3. Instala la app

El APK listo está en:

```
apk\PokerScanAI-debug.apk
```

Pásalo al teléfono (cable, WhatsApp a ti mismo, Google Drive...) e instálalo.
Android pedirá permitir instalar apps de origen desconocido: acéptalo.

También puedes instalarlo por USB con el teléfono conectado y depuración activada:

```powershell
cd "C:\Users\HP\Downloads\PokeScan_AI_Project (1)\PokeScanAI"
$env:JAVA_HOME="C:\Users\HP\.jdks\jbr-21.0.11"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:installDebug
```

## 4. Prueba

1. Abre **PokerScan AI**. Entra directo, sin cuenta.
2. Pulsa **Configuración**: elige Gemini u OpenAI, razonamiento y guarda.
3. Pulsa **Activar burbuja flotante**.
4. Concede **Mostrar sobre otras apps** y el permiso de captura.
5. Abre tu mesa de póker y toca la burbuja flotante.
   La burbuja captura lo que hay en pantalla, así que debe estar abierta la mesa.
   El botón **Test Captura** captura la pantalla actual: si lo pulsas dentro de la app,
   la IA verá la app, no la mesa.

## Analizar una captura de la galería (sin burbuja)

1. Toma una captura de la mesa de póker (Power + Volumen abajo).
2. Abre **PokerScan AI**.
3. Pulsa **Analizar captura** y elige la captura.
4. Aparece la jugada recomendada: Fold, Check, Call, Apuesta o Subir.

Este modo no activa la transmisión de pantalla ni pide el permiso de captura.
La app no graba vídeo: solo envía esa imagen al servidor.
Funciona con cualquier mesa de póker (Texas Hold'em y variantes).

## Si no funciona

- Abre `http://192.168.0.35:3000/health` desde el navegador del teléfono.
  Si no carga, el teléfono no está en la misma Wi-Fi o el firewall bloquea Node.
- Si la IP del PC cambió, ejecuta `ipconfig`, mira la IPv4 de Wi-Fi, actualiza
  `BACKEND_URL` en `local.properties` y vuelve a compilar.
- Mira la ventana de `INICIAR_BACKEND.bat`: ahí sale el error real de la API.
- Si el modelo no existe en tu cuenta, cambia `GEMINI_MODEL` o `OPENAI_MODEL`
  en `server\.env`, cierra y vuelve a abrir el backend. No hace falta recompilar.

## Volver al modo Firebase + Render

En `local.properties`:

```properties
LOCAL_MODE=false
BACKEND_URL=https://tu-servicio.onrender.com/
```

Añade `app\google-services.json`, recompila e instala. Instrucciones completas en
`server\README.md` y en el `README.md` principal.
