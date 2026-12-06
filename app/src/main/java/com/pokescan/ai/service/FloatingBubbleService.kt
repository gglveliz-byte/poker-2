package com.pokescan.ai.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.pokescan.ai.R
import com.pokescan.ai.ai.AiRepository
import com.pokescan.ai.camera.QuickCapture
import com.pokescan.ai.data.UserPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class FloatingBubbleService : Service(), LifecycleOwner {

    companion object {
        const val ACTION_STOP = "com.pokescan.ai.STOP_BUBBLE"
        private const val NOTIF_ID = 7
        private const val CHANNEL = "pokescan_bubble"
        private const val MIN_SPINNER_MS = 1500L
        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()
    }

    @Inject lateinit var ai: AiRepository
    @Inject lateinit var prefs: UserPreferences

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry

    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var card: View? = null
    private var busy = false
    private var pending: ByteArray? = null // captura retenida cuando auto-envío está OFF

    override fun onCreate() {
        super.onCreate()
        startForegroundCompat()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showBubble()
        _running.value = true
        scope.launch { prefs.load() } // por si el proceso fue recreado
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        removeCard()
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        _running.value = false
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Burbuja PokéScan", NotificationManager.IMPORTANCE_LOW)
        )
        val stopIntent = PendingIntent.getService(
            this, 0, Intent(this, javaClass).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_bubble)
            .setContentTitle("PokéScan AI activo")
            .setContentText("Toca la burbuja para capturar · mantén pulsada para cerrar")
            .setOngoing(true)
            .addAction(0, "Cerrar", stopIntent)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun showBubble() {
        val params = OverlayViews.bubbleParams(this)
        val view = OverlayViews.bubble(this)
        view.setOnTouchListener(
            BubbleTouchListener(wm, view, params, onTap = { capture() }, onLongPress = { stopSelf() })
        )
        wm.addView(view, params)
        bubble = view
    }

    private fun capture() {
        if (busy) return
        busy = true
        showCard(OverlayViews.spinnerCard(this))
        scope.launch {
            val start = SystemClock.elapsedRealtime()
            val bytes = runCatching {
                QuickCapture.capture(this@FloatingBubbleService, this@FloatingBubbleService)
            }.getOrNull()
            if (bytes == null) {
                showResult(prefs.config.value.fallbackText)
                busy = false
                return@launch
            }
            if (!prefs.config.value.autoSend) {
                pending = bytes
                showResult("Captura lista · toca para enviar")
                busy = false
                return@launch
            }
            send(bytes, start)
        }
    }

    private suspend fun send(bytes: ByteArray, start: Long) {
        showCard(OverlayViews.spinnerCard(this))
        val text = ai.recommend(bytes)
        val elapsed = SystemClock.elapsedRealtime() - start
        if (elapsed < MIN_SPINNER_MS) delay(MIN_SPINNER_MS - elapsed) // spinner mínimo 1.5s
        showResult(text)
        busy = false
    }

    private fun showResult(text: String) {
        val view = OverlayViews.resultCard(this, text)
        view.setOnClickListener {
            val bytes = pending
            if (bytes != null) {
                pending = null
                busy = true
                scope.launch { send(bytes, SystemClock.elapsedRealtime()) }
            } else {
                removeCard()
            }
        }
        showCard(view)
        if (pending == null) scope.launch {
            delay(4000)
            if (card === view) removeCard()
        }
    }

    private fun showCard(view: View) {
        removeCard()
        wm.addView(view, OverlayViews.cardParams(this))
        card = view
        view.alpha = 0f
        view.animate().alpha(1f).setDuration(250).start() // fade-in de la respuesta
    }

    private fun removeCard() {
        card?.let { runCatching { wm.removeView(it) } }
        card = null
    }
}
