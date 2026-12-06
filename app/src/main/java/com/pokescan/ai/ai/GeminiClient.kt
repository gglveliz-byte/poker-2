package com.pokescan.ai.ai

import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import javax.inject.Inject
import javax.inject.Singleton

interface GeminiApi {
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generate(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body body: GeminiRequest
    ): GeminiResponse
}

@Singleton
class GeminiClient @Inject constructor(private val api: GeminiApi) {

    /** Devuelve el texto crudo o null si la API no trae candidatos. */
    suspend fun recommend(apiKey: String, model: String, reasoning: String, jpegBase64: String): String? {
        if (apiKey.isBlank()) return null
        // Razonamiento: bajo = sin thinking (latencia mínima), medio/alto = presupuesto creciente
        val budget = when (reasoning) { "medio" -> 512; "alto" -> 2048; else -> 0 }
        val request = GeminiRequest(
            contents = listOf(
                GContent(
                    parts = listOf(
                        GPart(text = AiRepository.SYSTEM_PROMPT),
                        GPart(inlineData = GInlineData("image/jpeg", jpegBase64))
                    )
                )
            ),
            generationConfig = GGenerationConfig(
                temperature = 0.2,
                maxOutputTokens = 256 + budget,
                thinkingConfig = GThinkingConfig(budget)
            )
        )
        val response = api.generate(model, apiKey, request)
        return response.candidates?.firstOrNull()?.content?.parts
            ?.firstOrNull { !it.text.isNullOrBlank() }?.text
    }
}
