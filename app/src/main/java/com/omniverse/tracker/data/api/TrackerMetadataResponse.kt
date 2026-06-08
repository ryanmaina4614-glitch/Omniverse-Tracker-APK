package com.omniverse.tracker.data.api

import com.squareup.moshi.JsonClass

/**
 * The clean, structured data contract returned deterministically by Gemini 3.5 Flash.
 */
@JsonClass(generateAdapter = true)
data class TrackerMetadataResponse(
    val estimatedLatestChapterOrEpisode: String,
    val releaseIntervalMinutes: Int,
    val predictedNextReleaseTimeIso: String,
    val status: String,
    val synopsis: String
)

// --- Gemini REST API Request Payloads ---

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<Content>,
    val systemInstruction: SystemInstruction? = null,
    val tools: List<Tool>? = null,
    val generationConfig: GenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class Content(val role: String = "user", val parts: List<Part>)

@JsonClass(generateAdapter = true)
data class Part(val text: String)

@JsonClass(generateAdapter = true)
data class SystemInstruction(val parts: List<Part>)

@JsonClass(generateAdapter = true)
data class Tool(val googleSearch: Map<String, String> = emptyMap()) // Activates Google Search Grounding

@JsonClass(generateAdapter = true)
data class GenerationConfig(
    val responseMimeType: String = "application/json",
    val responseSchema: GeminiSchema? = null
)

@JsonClass(generateAdapter = true)
data class GeminiSchema(
    val type: String,
    val properties: Map<String, GeminiSchemaProperty>,
    val required: List<String>
)

@JsonClass(generateAdapter = true)
data class GeminiSchemaProperty(
    val type: String,
    val description: String? = null
)

// --- Gemini REST API Response Payloads ---

@JsonClass(generateAdapter = true)
data class GeminiApiResponse(val candidates: List<Candidate>)

@JsonClass(generateAdapter = true)
data class Candidate(val content: ResponseContent)

@JsonClass(generateAdapter = true)
data class ResponseContent(val parts: List<ResponsePart>)

@JsonClass(generateAdapter = true)
data class ResponsePart(val text: String)
