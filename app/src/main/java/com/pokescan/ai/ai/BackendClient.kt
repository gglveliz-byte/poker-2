package com.pokescan.ai.ai

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

data class AdviceRequest(
    val provider: String,
    val reasoning: String,
    val image: String
)

data class AdviceResponse(val move: String)

interface BackendClient {
    @POST("v1/advice")
    suspend fun advice(@Header("x-app-token") token: String?, @Body body: AdviceRequest): AdviceResponse
}
