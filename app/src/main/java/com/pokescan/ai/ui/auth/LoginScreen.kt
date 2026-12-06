package com.pokescan.ai.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pokescan.ai.R

@Composable
fun LoginScreen(vm: AuthViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val activityContext = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPass by rememberSaveable { mutableStateOf(false) }
    var showReset by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.5f))
        Image(painterResource(R.drawable.ic_bubble), "Logo", Modifier.size(72.dp))
        Spacer(Modifier.height(8.dp))
        Text("PokéScan AI", fontSize = 28.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary)
        Text("Tu copiloto para Pokémon TCG Pocket", fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(0.5f))
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.surface) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Iniciar sesión") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Registrarme") })
        }
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = email, onValueChange = { email = it }, label = { Text("Email") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            shape = MaterialTheme.shapes.small
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it }, label = { Text("Contraseña") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (showPass) VisualTransformation.None
                else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton({ showPass = !showPass }) {
                    Icon(if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        "Mostrar contraseña")
                }
            }
        )
        TextButton({ showReset = true }, Modifier.align(Alignment.End)) {
            Text("¿Olvidaste tu contraseña?", fontSize = 13.sp)
        }
        ui.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, maxLines = 2)
            Spacer(Modifier.height(6.dp))
        }
        ui.message?.let {
            Text(it, color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp, maxLines = 2)
            Spacer(Modifier.height(6.dp))
        }
        if (ui.loading) {
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
            Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { vm.login(email, password) }, enabled = !ui.loading,
                modifier = Modifier.weight(1f).height(50.dp),
                colors = if (tab == 0) ButtonDefaults.buttonColors()
                    else ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface)
            ) { Text("Iniciar sesión", maxLines = 1, fontSize = 14.sp) }
            Button(
                onClick = { vm.register(email, password) }, enabled = !ui.loading,
                modifier = Modifier.weight(1f).height(50.dp),
                colors = if (tab == 1) ButtonDefaults.buttonColors()
                    else ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface)
            ) { Text("Registrarme", maxLines = 1, fontSize = 14.sp) }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { vm.googleSignIn(activityContext) }, enabled = !ui.loading,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Image(painterResource(R.drawable.ic_google), null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Continuar con Google", color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.weight(1f))
    }

    if (showReset) {
        var resetEmail by rememberSaveable { mutableStateOf(email) }
        AlertDialog(
            onDismissRequest = { showReset = false },
            shape = MaterialTheme.shapes.medium,
            title = { Text("Recuperar contraseña") },
            text = {
                OutlinedTextField(
                    value = resetEmail, onValueChange = { resetEmail = it },
                    label = { Text("Email") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = MaterialTheme.shapes.small
                )
            },
            confirmButton = {
                TextButton({ vm.resetPassword(resetEmail); showReset = false }) { Text("Enviar") }
            },
            dismissButton = { TextButton({ showReset = false }) { Text("Cancelar") } }
        )
    }
}
