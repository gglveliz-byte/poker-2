package com.pokescan.ai.ui.config

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pokescan.ai.data.UserConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigSheet(
    config: UserConfig,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (UserConfig) -> Unit
) {
    var model by rememberSaveable { mutableStateOf(config.model) }
    var reasoning by rememberSaveable { mutableStateOf(config.reasoning) }
    var geminiKey by rememberSaveable { mutableStateOf(config.geminiKey) }
    var openaiKey by rememberSaveable { mutableStateOf(config.openaiKey) }
    var autoSend by rememberSaveable { mutableStateOf(config.autoSend) }
    var fallback by rememberSaveable { mutableStateOf(config.fallbackText) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        // Sin scroll: spacing compacto para caber completo en pantallas de 6"
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Configuración", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            SectionLabel("Modelo")
            Row(Modifier.fillMaxWidth()) {
                RadioOption("Gemini 4 Hydrogen", model == "gemini-4-hydrogen",
                    Modifier.weight(1f)) { model = "gemini-4-hydrogen" }
                RadioOption("GPT-6 Luna", model == "gpt-6-luna",
                    Modifier.weight(1f)) { model = "gpt-6-luna" }
            }
            SectionLabel("Razonamiento")
            Row(Modifier.fillMaxWidth()) {
                RadioOption("Bajo (rápido)", reasoning == "bajo", Modifier.weight(1f)) {
                    reasoning = "bajo"
                }
                RadioOption("Medio", reasoning == "medio", Modifier.weight(1f)) {
                    reasoning = "medio"
                }
                RadioOption("Alto", reasoning == "alto", Modifier.weight(1f)) {
                    reasoning = "alto"
                }
            }
            Spacer(Modifier.height(4.dp))
            KeyField("API Key Gemini", geminiKey) { geminiKey = it }
            KeyField("API Key OpenAI", openaiKey) { openaiKey = it }
            OutlinedTextField(
                value = fallback, onValueChange = { fallback = it },
                label = { Text("Texto fallback (si falla el modelo)", fontSize = 12.sp) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodySmall
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Auto-enviar al capturar", Modifier.weight(1f), fontSize = 14.sp)
                Switch(checked = autoSend, onCheckedChange = { autoSend = it })
            }
            Button(
                onClick = {
                    onSave(
                        UserConfig(
                            model = model,
                            reasoning = reasoning,
                            geminiKey = geminiKey.trim(),
                            openaiKey = openaiKey.trim(),
                            autoSend = autoSend,
                            fallbackText = fallback.ifBlank { "Sin señal. Juega Pikachu EX" }
                        )
                    )
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = MaterialTheme.shapes.small
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text("Guardar", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.secondary)
}

@Composable
private fun RadioOption(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit
) {
    Row(
        modifier.clickable(onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect,
            modifier = Modifier.size(34.dp))
        Text(label, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun KeyField(label: String, value: String, onChange: (String) -> Unit) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        textStyle = MaterialTheme.typography.bodySmall,
        visualTransformation = if (visible) VisualTransformation.None
            else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton({ visible = !visible }, Modifier.size(28.dp)) {
                Icon(
                    if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    null, Modifier.size(18.dp)
                )
            }
        }
    )
}
