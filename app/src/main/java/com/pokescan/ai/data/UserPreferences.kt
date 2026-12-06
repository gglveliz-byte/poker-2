package com.pokescan.ai.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class Model(val id: String, val title: String) {
    GEMINI("gemini-4-hydrogen", "Gemini 4 Hydrogen"),
    OPENAI("gpt-6-luna", "GPT-6 Luna")
}

enum class Reason(val code: String, val title: String) {
    LOW("low", "Bajo"), MEDIUM("medium", "Medio"), HIGH("high", "Alto")
}

data class Settings(
    val model: Model = Model.GEMINI,
    val reason: Reason = Reason.LOW,
    val autoSend: Boolean = true,
    val geminiKey: String = "",
    val openAiKey: String = ""
) {
    val key get() = if (model == Model.GEMINI) geminiKey else openAiKey
}

@Singleton
class UserPreferences @Inject constructor(private val vault: KeyVault) {
    private fun doc(uid: String) = FirebaseFirestore.getInstance().collection("users").document(uid)

    suspend fun read(uid: String): Settings = withContext(Dispatchers.IO) {
        val snap = doc(uid).get().await()
        Settings(
            Model.entries.find { it.id == snap.getString("model") } ?: Model.GEMINI,
            Reason.entries.find { it.code == snap.getString("reasoning") } ?: Reason.LOW,
            snap.getBoolean("autoSend") ?: true,
            vault.get("$uid.gemini"),
            vault.get("$uid.openai")
        )
    }

    suspend fun save(uid: String, settings: Settings) = withContext(Dispatchers.IO) {
        doc(uid).set(mapOf(
            "model" to settings.model.id,
            "reasoning" to settings.reason.code,
            "autoSend" to settings.autoSend
        )).await()
        vault.put("$uid.gemini", settings.geminiKey)
        vault.put("$uid.openai", settings.openAiKey)
    }
}
