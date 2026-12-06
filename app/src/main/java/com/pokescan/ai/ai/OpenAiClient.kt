package com.pokescan.ai.ai

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import javax.inject.Inject
import javax.inject.Singleton

interface OpenAiApi {
    @POST("v1/chat/completions")
    suspend fun complete(
        @Header("Authorization") authorization: String,
        @Body body: OpenAiRequest
    ): OpenAiResponse
}

@Singleton
class OpenAiClient @Inject constructor(private val api: OpenAiApi) {

    /** Devuelve el texto crudo o null si la API no trae choices. */
    suspend fun recommend(apiKey: String, model: String, reasoning: String, jpegBase64: String): String? {
        if (apiKey.isBlank()) return null
        val effort = when (reasoning) { "medio" -> "medium"; "alto" -> "high"; else -> "low" }
        val request = OpenAiRequest(
            model = model,
            messages = listOf(
                OaMessage("system", AiRepository.SYSTEM_PROMPT),
                OaMessage(
                    "user",
                    listOf(
                        OaPart(type = "text", text = "Analiza esta captura de la partida."),
                        OaPart(
                            type = "image_url",
                            imageUrl = OaImageUrl("data:image/jpeg;base64,$jpegBase64")
                        )
                    )
                )
            ),
            maxCompletionTokens = 400,
            reasoningEffort = effort
        )
        val response = api.complete("Bearer $apiKey", request)
        return response.choices?.firstOrNull()?.message?.content
    }
}
