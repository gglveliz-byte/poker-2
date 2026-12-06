package com.pokescan.ai.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** Config persistida en Firestore: users/{uid} */
data class UserConfig(
    val model: String = "gemini-4-hydrogen",
    val reasoning: String = "bajo",
    val geminiKey: String = "",
    val openaiKey: String = "",
    val autoSend: Boolean = true,
    val fallbackText: String = "Sin señal. Juega Pikachu EX"
)

@Singleton
class UserPreferences @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val _config = MutableStateFlow(UserConfig())
    val config: StateFlow<UserConfig> = _config.asStateFlow()

    private fun doc() = auth.currentUser?.uid?.let {
        firestore.collection("users").document(it)
    }

    /** Carga desde Firestore a la caché en memoria (la usa el servicio sin latency). */
    suspend fun load() {
        val d = doc() ?: return
        runCatching {
            d.get().await().toObject(UserConfig::class.java)?.let { _config.value = it }
        }
    }

    suspend fun save(cfg: UserConfig) {
        _config.value = cfg
        doc()?.set(cfg)?.await()
    }

    fun clear() {
        _config.value = UserConfig()
    }
}
