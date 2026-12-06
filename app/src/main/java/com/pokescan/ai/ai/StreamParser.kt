package com.pokescan.ai.ai

import com.google.gson.JsonParser
import okio.BufferedSource

internal fun readMove(source: BufferedSource): String {
    val text = StringBuilder()
    var complete = false
    while (!complete) {
        val line = source.readUtf8Line() ?: break
        if (!line.startsWith("data:")) continue
        val data = line.substring(5).trim()
        if (data == "[DONE]") break
        val event = JsonParser.parseString(data).asJsonObject
        when (event["event_type"]?.asString ?: event["type"]?.asString) {
            "step.delta", "content.delta" -> {
                val delta = event["delta"].asJsonObject
                if (delta["type"]?.asString == "text") text.append(delta["text"].asString)
            }
            "response.output_text.delta" -> text.append(event["delta"].asString)
            "interaction.completed", "response.completed", "response.output_text.done" -> complete = true
            "error", "interaction.failed", "response.failed", "response.incomplete" -> error("API")
        }
        require(text.length <= 240)
    }
    val move = text.toString().trim()
    require(complete && validMove(move))
    return move
}

internal fun validMove(move: String): Boolean =
    move.isNotBlank() &&
        move.split(Regex("""\s+""")).size <= 12 &&
        move.none { it in "*`#\r\n" }
