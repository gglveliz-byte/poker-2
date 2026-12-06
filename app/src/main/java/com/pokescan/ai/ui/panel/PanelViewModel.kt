package com.pokescan.ai.ui.panel

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.pokescan.ai.ai.AiRepository
import com.pokescan.ai.camera.QuickCapture
import com.pokescan.ai.data.UserConfig
import com.pokescan.ai.data.UserPreferences
import com.pokescan.ai.service.FloatingBubbleService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PanelUiState(
    val testing: Boolean = false,
    val testResult: String? = null,
    val saving: Boolean = false
)

@HiltViewModel
class PanelViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val prefs: UserPreferences,
    private val ai: AiRepository
) : ViewModel() {

    val user get() = auth.currentUser
    val bubbleActive = FloatingBubbleService.running
    val config = prefs.config

    private val _ui = MutableStateFlow(PanelUiState())
    val ui = _ui.asStateFlow()

    init { viewModelScope.launch { prefs.load() } }

    fun setBubble(context: Context, active: Boolean) {
        val intent = android.content.Intent(context, FloatingBubbleService::class.java)
        if (active) ContextCompat.startForegroundService(context, intent)
        else context.stopService(intent)
    }

    fun logout(context: Context) {
        setBubble(context, false)
        prefs.clear()
        auth.signOut()
    }

    fun saveConfig(cfg: UserConfig, onSaved: () -> Unit) {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(saving = true)
            runCatching { prefs.save(cfg) } // caché local aplica aunque falle la red
            _ui.value = _ui.value.copy(saving = false)
            onSaved()
        }
    }

    fun testCapture(context: Context, owner: LifecycleOwner) {
        if (_ui.value.testing) return
        viewModelScope.launch {
            _ui.value = PanelUiState(testing = true)
            val result = runCatching { QuickCapture.capture(context, owner) }
                .mapCatching { ai.recommend(it) }
                .getOrElse { prefs.config.value.fallbackText }
            _ui.value = PanelUiState(testResult = result)
        }
    }
}
