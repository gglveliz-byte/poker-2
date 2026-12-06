package com.pokescan.ai.ai

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import com.google.gson.Gson
import com.pokescan.ai.BuildConfig
import com.pokescan.ai.R
import com.pokescan.ai.data.Model
import com.pokescan.ai.data.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

internal const val PROMPT = """Eres un experto en póker (Texas Hold'em y variantes). Analiza la captura de la mesa y recomienda la mejor jugada ahora.
Ten en cuenta tu mano, las cartas comunitarias, el bote, tu stack, tu posición y las acciones disponibles.
Responde en español, máximo 12 palabras, sin explicaciones.
Responde SOLO con la jugada: Fold, Check, Call, Apuesta X o Subir a X."""

class AiRepository @Inject constructor(
    private val gemini: GeminiClient,
    private val openAi: OpenAiClient,
    private val backend: BackendClient,
    private val gson: Gson,
    @ApplicationContext context: Context
) {
    private val fallback = context.getString(R.string.fallback)
    private val mutex = Mutex()
    private var cachedFor: Settings? = null
    private var last = ""
    private var expires = 0L

    suspend fun ask(jpeg: ByteArray, config: Settings, fresh: Boolean = false): String = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!fresh && cachedFor == config && SystemClock.elapsedRealtime() < expires) return@withLock last
            try {
                require(jpeg.size in 1..399999)
                val useBackend = BuildConfig.BACKEND_URL.isNotBlank()
                require(useBackend || config.key.isNotBlank())
                val image = Base64.encodeToString(jpeg, Base64.NO_WRAP)
                val move = if (useBackend) {
                    val response = backend.advice(
                        BuildConfig.APP_TOKEN.ifBlank { null },
                        AdviceRequest(
                            provider = if (config.model == Model.GEMINI) "gemini" else "openai",
                            reasoning = config.reason.code,
                            image = image
                        )
                    )
                    response.move.trim().also { require(validMove(it)) }
                } else {
                    val response = when (config.model) {
                        Model.GEMINI -> gemini.generate(config.key, gson.toJsonTree(geminiBody(config, image)).asJsonObject)
                        Model.OPENAI -> openAi.generate("Bearer ${config.key}", gson.toJsonTree(openAiBody(config, image)).asJsonObject)
                    }
                    response.use { readMove(it.source()) }
                }
                ensureActive()
                last = move
                cachedFor = config
                expires = SystemClock.elapsedRealtime() + 5000
                move
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                fallback
            }
        }
    }
}
