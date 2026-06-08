package com.omniverse.tracker.data.api

import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query

interface GeminiApiService {
    @POST(GeminiConfig.MODEL_ENDPOINT)
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiApiResponse
}
