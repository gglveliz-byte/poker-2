package com.pokescan.ai.service

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.*
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.pokescan.ai.R
import com.pokescan.ai.ai.AiRepository
import com.pokescan.ai.camera.QuickCapture
import com.pokescan.ai.data.OverlayState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filter
import javax.inject.Inject

@AndroidEntryPoint
class FloatingBubbleService : Service() {
    @Inject lateinit var ai: AiRepository
    @Inject lateinit var state: OverlayState
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var capture: QuickCapture? = null
    private var window: BubbleWindow? = null
    private var work: Job? = null
    private var once = false

    override fun onBind(intent: Intent?) = null

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (window != null) return START_NOT_STICKY
        try {
            val consent = requireNotNull(intent?.getParcelableExtra<Intent>("consent"))
            check(Settings.canDrawOverlays(this) && state.settings.value != null)
            once = intent?.getBooleanExtra("test", false) == true
            foreground()
            val manager = getSystemService(MediaProjectionManager::class.java)!!
            val projection = checkNotNull(manager.getMediaProjection(Activity.RESULT_OK, consent))
            capture = QuickCapture(this, projection) { stopSelf() }
            window = BubbleWindow(this, ::scan) { stopSelf() }
            state.active.value = true
            scope.launch {
                state.test.filter { it }.collect {
                    state.test.value = false
                    scan()
                }
            }
            if (once) scan()
        } catch (_: Exception) {
            state.notice.value = "No se pudo iniciar la captura. Comprueba los permisos."
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun foreground() {
        val channel = NotificationChannel("capture", "Captura de pantalla", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java)!!.createNotificationChannel(channel)
        val notification = NotificationCompat.Builder(this, channel.id)
            .setSmallIcon(R.drawable.pokescan)
            .setContentTitle("PokerScan AI")
            .setContentText("Mantén pulsada la burbuja para cerrar.")
            .setOngoing(true).build()
        ServiceCompat.startForeground(this, 12, notification,
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0)
    }

    private fun scan() {
        if (work?.isActive == true) return
        val ui = window ?: return
        val prefs = state.settings.value ?: return
        work = scope.launch {
            try {
                check(Settings.canDrawOverlays(this@FloatingBubbleService))
                ui.hide()
                delay(65)
                val jpeg = checkNotNull(capture).capture()
                if (!prefs.autoSend) {
                    val confirmation = CompletableDeferred<Unit>()
                    ui.message("Toca para enviar") { confirmation.complete(Unit) }
                    if (withTimeoutOrNull(15000) { confirmation.await() } == null) return@launch
                }
                ui.loading()
                val answer = async { ai.ask(jpeg, prefs) }
                delay(1500)
                ui.message(answer.await())
                delay(3800)
            } catch (_: Exception) {
                ensureActive()
                runCatching { ui.message("No se pudo capturar la pantalla") }
                delay(2200)
            } finally {
                if (isActive) {
                    if (once || !Settings.canDrawOverlays(this@FloatingBubbleService)) stopSelf()
                    else runCatching { ui.idle() }.onFailure { stopSelf() }
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        runCatching { capture?.close() }
        runCatching { window?.remove() }
        state.active.value = false
        state.test.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
