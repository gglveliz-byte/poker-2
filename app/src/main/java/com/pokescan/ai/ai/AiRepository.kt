package com.pokescan.ai.ai

import android.os.SystemClock
import android.util.Base64
import com.pokescan.ai.data.UserPreferences
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AiRepository @Inject constructor(
    private val gemini: GeminiClient,
    private val openai: OpenAiClient,
    private val prefs: UserPreferences
) {
    companion object {
        const val SYSTEM_PROMPT =
            "Eres un asistente experto en Pokémon TCG Pocket. Recibirás una imagen de una " +
            "partida en curso. En máximo 12 palabras responde SOLO la mejor jugada ahora. " +
            "Formato estricto: \"Juega: [carta] → [acción]\". " +
            "Sin explicaciones, sin markdown, sin saltos de línea. " +
            "Máximo 3 segundos de latencia."

        private const val CACHE_MS = 5_000L      // anti doble envío
        private const val TIMEOUT_MS = 4_000L    // requisito: timeout de red 4s
    }

    private var lastResponse: String? = null
    private var lastAt = 0L

    /**
     * Captura → recomendación. Respuesta ≤12 palabras: llega en un único chunk,
     * por eso no se usa streaming (el handshake SSE solo añadiría latencia).
     */
    suspend fun recommend(jpeg: ByteArray): String {
        val cfg = prefs.config.value
        val now = SystemClock.elapsedRealtime()
        lastResponse?.let { cached ->
            if (now - lastAt < CACHE_MS) return cached
        }

        val base64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)
        val raw = try {
            withTimeout(TIMEOUT_MS) {
                if (cfg.model == "gpt-6-luna") {
                    openai.recommend(cfg.openaiKey, cfg.model, cfg.reasoning, base64)
                } else {
                    gemini.recommend(cfg.geminiKey, cfg.model, cfg.reasoning, base64)
                }
            }
        } catch (_: Exception) {
            null // timeout, red, HTTP error, key inválida → fallback
        }

        // Parseo: primera línea no vacía, sin markdown ni saltos
        val parsed = raw?.trim()
            ?.lineSequence()
            ?.map { it.trim().removePrefix("**").removeSuffix("**") }
            ?.firstOrNull { it.isNotBlank() }
            .orEmpty()

        val result = parsed.ifBlank { cfg.fallbackText }
        lastResponse = result
        lastAt = SystemClock.elapsedRealtime()
        return result
    }
}
