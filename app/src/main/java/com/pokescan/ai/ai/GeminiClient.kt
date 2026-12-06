package com.pokescan.ai.ai

import com.google.gson.JsonObject
import com.pokescan.ai.data.Settings
import okhttp3.ResponseBody
import retrofit2.http.*

interface GeminiClient {
    @Streaming
    @Headers("Api-Revision: 2026-05-20", "Accept: text/event-stream")
    @POST("v1beta/interactions")
    suspend fun generate(@Header("x-goog-api-key") key: String, @Body body: JsonObject): ResponseBody
}

internal fun geminiBody(s: Settings, image: String) = mapOf(
    "model" to s.model.id,
    "system_instruction" to PROMPT,
    "input" to listOf(
        mapOf("type" to "text", "text" to "Analiza esta captura de una mesa de póker y responde SOLO con la mejor jugada."),
        mapOf("type" to "image", "mime_type" to "image/jpeg", "data" to image)
    ),
    "generation_config" to mapOf("thinking_level" to s.reason.code),
    "stream" to true,
    "store" to false
)
