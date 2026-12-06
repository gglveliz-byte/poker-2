package com.pokescan.ai.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalPreferences @Inject constructor(
    @ApplicationContext context: Context,
    private val vault: KeyVault
) {
    private val prefs = context.getSharedPreferences("local", Context.MODE_PRIVATE)

    fun read(): Settings = Settings(
        model = Model.entries.find { it.id == prefs.getString("model", null) } ?: Model.GEMINI,
        reason = Reason.entries.find { it.code == prefs.getString("reasoning", null) } ?: Reason.LOW,
        autoSend = prefs.getBoolean("autoSend", true),
        geminiKey = vault.get("local.gemini"),
        openAiKey = vault.get("local.openai")
    )

    fun save(settings: Settings) {
        prefs.edit()
            .putString("model", settings.model.id)
            .putString("reasoning", settings.reason.code)
            .putBoolean("autoSend", settings.autoSend)
            .apply()
        vault.put("local.gemini", settings.geminiKey)
        vault.put("local.openai", settings.openAiKey)
    }
}
