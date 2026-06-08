package com.example.network

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// --- Gemini REST API Request & Response structures with Moshi ---

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<Content>,
    val generationConfig: GenerationConfig? = null,
    val systemInstruction: Content? = null
)

@JsonClass(generateAdapter = true)
data class Content(
    val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class Part(
    val text: String? = null
)

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    val responseMimeType: String? = null,
    val responseSchema: ResponseSchema? = null,
    val temperature: Float? = null
)

@JsonClass(generateAdapter = true)
data class ResponseSchema(
    val type: String, // Should be "OBJECT" or "ARRAY" etc.
    val properties: Map<String, SchemaProperty>? = null,
    val required: List<String>? = null,
    val items: ResponseSchema? = null
)

@JsonClass(generateAdapter = true)
data class SchemaProperty(
    val type: String,
    val description: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<Candidate>?
)

@JsonClass(generateAdapter = true)
data class Candidate(
    val content: Content?
)

/**
 * Expected JSON response schema structure parsed from Gemini model output.
 */
@JsonClass(generateAdapter = true)
data class TrackPredictionResult(
    @Json(name = "estimatedLatestChapterOrEpisode") val estimatedLatestChapterOrEpisode: String,
    @Json(name = "releaseIntervalMinutes") val releaseIntervalMinutes: Long,
    @Json(name = "predictedNextReleaseTimeIso") val predictedNextReleaseTimeIso: String,
    @Json(name = "status") val status: String,
    @Json(name = "synopsis") val synopsis: String
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateTrackMetadata(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiRetrofitClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    // Create a robust okhttp client with longer timeouts for API calls
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(45, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    var mockService: GeminiApiService? = null
    var apiAvailableOverride: Boolean? = null

    val service: GeminiApiService
        get() = mockService ?: realService

    private val realService: GeminiApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
        retrofit.create(GeminiApiService::class.java)
    }

    val moshiParser: Moshi = moshi

    /**
     * Checks if the Gemini API key is valid (not empty/placeholder).
     */
    fun isApiKeyAvailable(): Boolean {
        apiAvailableOverride?.let { return it }
        val key = BuildConfig.GEMINI_API_KEY
        return !key.isNullOrBlank() && 
               key != "MY_GEMINI_API_KEY" && 
               key != "GEMINI_API_KEY" &&
               !key.contains("PLACEHOLDER")
    }
}
