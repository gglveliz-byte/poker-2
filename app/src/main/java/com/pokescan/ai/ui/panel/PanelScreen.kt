package com.pokescan.ai.ui.panel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.pokescan.ai.R
import com.pokescan.ai.ui.config.ConfigSheet

@Composable
fun PanelScreen(vm: PanelViewModel = hiltViewModel()) {
    val active by vm.bubbleActive.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showConfig by remember { mutableStateOf(false) }
    val toggle = rememberBubbleToggle(active, vm)
    val testCapture = rememberTestCapture(vm)

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = vm.user?.photoUrl ?: R.drawable.ic_bubble,
                contentDescription = "Avatar",
                modifier = Modifier.size(44.dp).clip(CircleShape)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("PokéScan AI", fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.primary)
                Text(vm.user?.email ?: "", fontSize = 13.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton({ vm.logout(context) }) {
                Icon(Icons.AutoMirrored.Filled.Logout, "Cerrar sesión",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.weight(0.6f))
        BubbleCard(active, toggle)
        Spacer(Modifier.weight(0.4f))
        if (ui.testing) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 3.dp)
                Spacer(Modifier.width(10.dp))
                Text("Capturando y analizando…", fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        AnimatedVisibility(visible = ui.testResult != null, enter = fadeIn(tween(300))) {
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                Text(
                    text = ui.testResult.orEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 22.sp)
                )
            }
        }
        Spacer(Modifier.weight(0.6f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton({ showConfig = true }, Modifier.weight(1f).height(52.dp)) {
                Icon(Icons.Filled.Settings, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Configuración", maxLines = 1, fontSize = 13.sp)
            }
            Button({ testCapture() }, Modifier.weight(1f).height(52.dp),
                enabled = !ui.testing) {
                Icon(Icons.Filled.PhotoCamera, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Test Captura", maxLines = 1, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showConfig) {
        ConfigSheet(
            config = config,
            saving = ui.saving,
            onDismiss = { showConfig = false },
            onSave = { vm.saveConfig(it) { showConfig = false } }
        )
    }
}

@Composable
private fun BubbleCard(active: Boolean, toggle: () -> Unit) {
    // Pulso continuo mientras la burbuja está activa
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f, targetValue = 1.04f, label = "scale",
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse)
    )
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Overlay de juego", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                if (active) "Burbuja activa sobre el juego" else "Activa la burbuja antes de abrir el juego",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = toggle,
                modifier = Modifier.fillMaxWidth().height(64.dp).graphicsLayer {
                    scaleX = if (active) pulse else 1f
                    scaleY = if (active) pulse else 1f
                },
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (active) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                    contentColor = if (active) MaterialTheme.colorScheme.onError
                        else MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(if (active) Icons.Filled.StopCircle else Icons.Filled.BubbleChart, null)
                Spacer(Modifier.width(10.dp))
                Text(if (active) "Desactivar burbuja" else "Activar burbuja flotante",
                    fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}
