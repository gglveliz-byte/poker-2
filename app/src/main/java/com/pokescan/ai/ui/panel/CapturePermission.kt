package com.pokescan.ai.ui.panel

import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.pokescan.ai.BuildConfig
import com.pokescan.ai.data.OverlayState
import com.pokescan.ai.service.FloatingBubbleService

@Composable
fun rememberCapturePermission(state: OverlayState): (Boolean) -> Unit {
    val context = LocalContext.current
    var test by rememberSaveable { mutableStateOf(false) }
    val manager = remember { context.getSystemService(MediaProjectionManager::class.java)!! }
    val projection = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null && Settings.canDrawOverlays(context)) {
            val intent = Intent(context, FloatingBubbleService::class.java)
                .putExtra("consent", data).putExtra("test", test)
            runCatching { context.startForegroundService(intent) }.onFailure {
                state.notice.value = "No se pudo iniciar la captura. Vuelve a activar la burbuja."
            }
        } else state.notice.value = "Captura cancelada."
    }
    val notify = rememberLauncherForActivityResult(RequestPermission()) {
        projection.launch(manager.createScreenCaptureIntent())
    }
    fun request() {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notify.launch(Manifest.permission.POST_NOTIFICATIONS)
        else projection.launch(manager.createScreenCaptureIntent())
    }
    val overlays = rememberLauncherForActivityResult(StartActivityForResult()) {
        if (Settings.canDrawOverlays(context)) request()
        else state.notice.value = "Activa «Mostrar sobre otras apps» para PokerScan AI."
    }
    return { once ->
        test = once
        when {
            state.settings.value?.key.isNullOrBlank() && BuildConfig.BACKEND_URL.isBlank() ->
                state.notice.value = "Guarda la clave del modelo en Configuración."
            state.active.value -> state.test.value = true
            Settings.canDrawOverlays(context) -> request()
            else -> {
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                runCatching { overlays.launch(intent) }.onFailure {
                    state.notice.value = "Abre Ajustes y permite mostrar PokerScan AI sobre otras apps."
                }
            }
        }
    }
}
