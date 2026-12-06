package com.pokescan.ai.ai

import com.google.gson.annotations.SerializedName

// ---------- Gemini ----------
data class GeminiRequest(
    val contents: List<GContent>,
    val generationConfig: GGenerationConfig
)

data class GContent(val parts: List<GPart>)

data class GPart(
    val text: String? = null,
    @SerializedName("inline_data") val inlineData: GInlineData? = null
)

data class GInlineData(
    @SerializedName("mime_type") val mimeType: String,
    val data: String // JPEG base64
)

data class GGenerationConfig(
    val temperature: Double,
    val maxOutputTokens: Int,
    val thinkingConfig: GThinkingConfig
)

data class GThinkingConfig(val thinkingBudget: Int)

data class GeminiResponse(val candidates: List<GCandidate>?)
data class GCandidate(val content: GContent?)

// ---------- OpenAI ----------
data class OpenAiRequest(
    val model: String,
    val messages: List<OaMessage>,
    @SerializedName("max_completion_tokens") val maxCompletionTokens: Int,
    @SerializedName("reasoning_effort") val reasoningEffort: String
)

/** content: String (system) o List<OaPart> (user con imagen) */
data class OaMessage(val role: String, val content: Any)

data class OaPart(
    val type: String,
    val text: String? = null,
    @SerializedName("image_url") val imageUrl: OaImageUrl? = null
)

data class OaImageUrl(val url: String)

data class OpenAiResponse(val choices: List<OaChoice>?)
data class OaChoice(val message: OaResponseMessage?)
data class OaResponseMessage(val content: String?)
