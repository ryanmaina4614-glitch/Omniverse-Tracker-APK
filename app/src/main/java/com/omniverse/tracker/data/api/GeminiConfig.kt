package com.omniverse.tracker.data.api

object GeminiConfig {
    const val BASE_URL = "https://generativelanguage.googleapis.com/"
    const val MODEL_ENDPOINT = "v1beta/models/gemini-3.5-flash:generateContent"

    val SYSTEM_INSTRUCTION = """
        You are a highly precise, low-latency data extraction engine built for a web novel and media tracking architecture. Your sole objective is to analyze unstructured raw text, HTML DOM snippets, or web search grounding data to extract exact media indexing metadata.

        CRITICAL DIRECTIVES:
        1. Isolate the absolute numerical index or code of the most recently published chapter/episode.
        2. Strip away all alphabetical prefixes (e.g., if the text says "Chapter 1582", extract only "1582").
        3. Do not include conversational preambles, explanations, or markdown code wraps. Output MUST be clean, naked JSON matching the schema.
        4. If a piece of requested optional metadata is completely missing from the input, return an empty string or 0. Never hallucinate or guess values.
    """.trimIndent()

    val RESPONSE_SCHEMA = GeminiSchema(
        type = "OBJECT",
        required = listOf("estimatedLatestChapterOrEpisode", "releaseIntervalMinutes", "predictedNextReleaseTimeIso", "status", "synopsis"),
        properties = mapOf(
            "estimatedLatestChapterOrEpisode" to GeminiSchemaProperty("STRING", "The integer or string index of the most recently dropped chapter/episode."),
            "releaseIntervalMinutes" to GeminiSchemaProperty("INTEGER", "Estimated uniform interval frequency in minutes between updates."),
            "predictedNextReleaseTimeIso" to GeminiSchemaProperty("STRING", "Predicted next release datetime formatted strictly in ISO 8601 UTC."),
            "status" to GeminiSchemaProperty("STRING", "Current lifecycle phase: ONGOING, AIRING, COMPLETED, HIATUS."),
            "synopsis" to GeminiSchemaProperty("STRING", "A brief overview or informational summary of the asset.")
        )
    )
}
