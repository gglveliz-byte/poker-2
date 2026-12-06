package com.pokescan.ai.ui.auth

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import com.pokescan.ai.R

@Composable
fun LoginScreen(activity: Activity, vm: AuthViewModel, state: Session) {
    var register by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var reset by remember { mutableStateOf<String?>(null) }
    val width = Modifier.fillMaxWidth()
    val shape = RoundedCornerShape(16.dp)
    val login = if (register) "Registrarme" else "Iniciar sesión"
    BoxWithConstraints(Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp)) {
        val compact = maxHeight < 560.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 10.dp)) {
            Spacer(Modifier.weight(1f))
            if (!compact) {
                Image(painterResource(R.drawable.pokescan), null, Modifier.size(68.dp))
                Text("PokerScan AI", style = MaterialTheme.typography.headlineMedium)
            }
            TabRow(if (register) 1 else 0) {
                listOf("Iniciar sesión", "Registrarme").forEachIndexed { index, title ->
                    Tab(register == (index == 1), onClick = { register = index == 1 },
                        text = { Text(title) })
                }
            }
            OutlinedTextField(email, { email = it }, width, label = { Text("Correo electrónico") },
                singleLine = true, shape = shape, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            OutlinedTextField(password, { password = it }, width, label = { Text("Contraseña") },
                singleLine = true, shape = shape, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            Button({ vm.email(email, password, register) }, width.height(48.dp),
                enabled = !state.busy && email.isNotBlank() && password.isNotEmpty()) {
                if (state.busy) CircularProgressIndicator(Modifier.size(20.dp)) else Text(login)
            }
            OutlinedButton({ vm.google(activity) }, width, enabled = !state.busy) {
                Text("Continuar con Google")
            }
            TextButton({ reset = email }, enabled = !state.busy) { Text("¿Olvidaste tu contraseña?") }
            Spacer(Modifier.weight(1.5f))
        }
    }
    reset?.let { address ->
        AlertDialog(onDismissRequest = { reset = null }, title = { Text("Recuperar contraseña") },
            text = {
                OutlinedTextField(address, { reset = it }, label = { Text("Correo electrónico") },
                    singleLine = true, shape = shape, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            }, confirmButton = {
                TextButton({ reset = null; vm.reset(address) }, enabled = address.isNotBlank()) { Text("Enviar") }
            }, dismissButton = { TextButton({ reset = null }) { Text("Cancelar") } })
    }
    state.notice?.let {
        AlertDialog(onDismissRequest = vm::dismiss, text = { Text(it) },
            confirmButton = { TextButton(vm::dismiss) { Text("Aceptar") } })
    }
}
