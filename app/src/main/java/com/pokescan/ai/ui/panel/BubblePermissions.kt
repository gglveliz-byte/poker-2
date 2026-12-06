package com.pokescan.ai.ui.panel

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner

private fun granted(context: android.content.Context, perm: String) =
    ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

private fun toast(context: android.content.Context, msg: String) =
    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

/** Devuelve el toggle ON/OFF de la burbuja encadenando cámara → overlay → notificaciones. */
@Composable
fun rememberBubbleToggle(active: Boolean, vm: PanelViewModel): () -> Unit {
    val context = LocalContext.current
    val start = { vm.setBubble(context, true) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { start() } // la notificación es opcional: arranca igual si se deniega

    val ensureNotif = {
        if (Build.VERSION.SDK_INT >= 33 &&
            !granted(context, Manifest.permission.POST_NOTIFICATIONS)
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else start()
    }

    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) ensureNotif()
        else toast(context, "Activa 'Mostrar sobre otras apps' para usar la burbuja")
    }

    val ensureOverlay = {
        if (!Settings.canDrawOverlays(context)) {
            overlayLauncher.launch(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
            )
        } else ensureNotif()
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok ->
        if (ok) ensureOverlay() else toast(context, "La cámara es necesaria para capturar")
    }

    return remember(active) {
        {
            if (active) vm.setBubble(context, false)
            else if (granted(context, Manifest.permission.CAMERA)) ensureOverlay()
            else cameraLauncher.launch(Manifest.permission.CAMERA)
        }
    }
}

/** Permiso de cámara + captura de prueba sin salir del panel. */
@Composable
fun rememberTestCapture(vm: PanelViewModel): () -> Unit {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok ->
        if (ok) vm.testCapture(context, owner)
        else toast(context, "La cámara es necesaria para capturar")
    }
    return {
        if (granted(context, Manifest.permission.CAMERA)) vm.testCapture(context, owner)
        else launcher.launch(Manifest.permission.CAMERA)
    }
}
