package com.example.network

import android.util.Log
import com.example.BuildConfig
import com.example.data.TrackedItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

object TrackPredictor {
    private const val TAG = "TrackPredictor"

    /**
     * Predicts tracked item metadata (latest chapters, release schedules, release time).
     * If the API key is valid, queries Gemini with structured JSON output configurations.
     * Otherwise, falls back to a smart scraping simulator based on known title profiles.
     */
    suspend fun queryItemMetadataAndSchedule(
        title: String,
        type: String, // "NOVEL", "ANIME", "SHOW", "BOOK", "GAME", "DEV_PROJECT"
        currentRead: String
    ): TrackedItem = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val nowIso = sdf.format(Date(now))

        val currentMilestoneInt = currentRead.filter { it.isDigit() }.toIntOrNull() ?: 1

        if (GeminiRetrofitClient.isApiKeyAvailable() && (type == "NOVEL" || type == "ANIME" || type == "SHOW")) {
            try {
                val promptText = """
                    Analyze release patterns, platforms and current details for the title: "$title" of type "$type" as of $nowIso.
                    
                    Required tasks:
                    1. Find or accurately estimate the absolute numerical index of the most recently published chapter/episode as of $nowIso.
                    2. Determine the standard interval between releases in minutes (e.g., 720 minutes for twice-daily novels like Shadow Slave, 1440 for daily, 10080 for weekly anime like Re:Zero / Solo Leveling).
                    3. Calculate a valid upcoming release timestamp in ISO-8601 UTC format (e.g. "2026-06-10T15:00:00Z") which MUST be in the future relative to $nowIso.
                    4. Identify the current production state ("ONGOING", "AIRING", "COMPLETED", "HIATUS"). If complete information is missing, return "ONGOING" or empty string, do not hallucinate.
                    5. Write a highly engaging 2-3 sentence synopsis summarizing the plot setup and latest release excitement. If missing, return empty string or null.
                    
                    Format the output strictly as a JSON object matching this schema:
                    {
                      "estimatedLatestChapterOrEpisode": "1850" (representing the absolute numerical index with all alphabetical prefixes stripped),
                      "releaseIntervalMinutes": 720,
                      "predictedNextReleaseTimeIso": "2026-06-08T20:00:00Z",
                      "status": "ONGOING",
                      "synopsis": "A compelling summary of the series or empty string..."
                    }
                """.trimIndent()

                val request = GeminiRequest(
                    contents = listOf(
                        Content(parts = listOf(Part(text = promptText)))
                    ),
                    generationConfig = GenerationConfig(
                        responseMimeType = "application/json",
                        responseSchema = ResponseSchema(
                            type = "OBJECT",
                            properties = mapOf(
                                "estimatedLatestChapterOrEpisode" to SchemaProperty("STRING", "Latest chapter / episode absolute numerical index (stripped of all alphabetical prefixes)"),
                                "releaseIntervalMinutes" to SchemaProperty("INTEGER", "Frequency of releases in minutes"),
                                "predictedNextReleaseTimeIso" to SchemaProperty("STRING", "ISO-8601 UTC timestamp of next predicted drop"),
                                "status" to SchemaProperty("STRING", "Status: ONGOING, AIRING, COMPLETED, HIATUS"),
                                "synopsis" to SchemaProperty("STRING", "Engaging plot summary or null")
                            ),
                            required = listOf(
                                "estimatedLatestChapterOrEpisode",
                                "releaseIntervalMinutes",
                                "predictedNextReleaseTimeIso",
                                "status",
                                "synopsis"
                            )
                        ),
                        temperature = 0.2f
                    ),
                    systemInstruction = Content(
                        parts = listOf(
                            Part(
                                text = """
                                    You are a highly precise, low-latency data extraction engine built for a web novel and media tracking architecture. Your sole objective is to analyze unstructured raw text, HTML DOM snippets, or web search grounding data to extract exact novel indexing metadata.

                                    CRITICAL DIRECTIVES:
                                    1. Isolate the absolute numerical index of the most recently published chapter or episode. 
                                    2. Strip away all alphabetical prefixes (e.g., if the text says "Chapter 1582", extract only 1582).
                                    3. Do not include conversational preambles, explanations, or markdown code wraps. Output MUST be clean, naked JSON matching the schema.
                                    4. If a piece of requested optional metadata is completely missing from the input, return an empty string or null. Never hallucinate or guess values.
                                """.trimIndent()
                            )
                        )
                    )
                )

                val response = GeminiRetrofitClient.service.generateTrackMetadata(
                    apiKey = BuildConfig.GEMINI_API_KEY,
                    request = request
                )

                val responseText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                if (!responseText.isNullOrBlank()) {
                    val adapter = GeminiRetrofitClient.moshiParser.adapter(TrackPredictionResult::class.java)
                    val result = adapter.fromJson(responseText)
                    if (result != null) {
                        var parsedEpoch = now + (result.releaseIntervalMinutes * 60 * 1000)
                        try {
                            val date = sdf.parse(result.predictedNextReleaseTimeIso)
                            if (date != null) {
                                parsedEpoch = date.time
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error parsing predicted ISO time: ${result.predictedNextReleaseTimeIso}", e)
                        }

                        val latestMilestoneInt = result.estimatedLatestChapterOrEpisode.filter { it.isDigit() }.toIntOrNull() ?: (currentMilestoneInt + 1)

                        return@withContext TrackedItem(
                            id = UUID.randomUUID().toString(),
                            title = title,
                            category = type,
                            currentMilestone = currentMilestoneInt,
                            targetMilestone = latestMilestoneInt,
                            releaseTimestamp = parsedEpoch,
                            releaseIntervalMinutes = if (result.releaseIntervalMinutes > 0) result.releaseIntervalMinutes else 1440,
                            metadataJson = "{}",
                            isPinned = false,
                            status = result.status,
                            synopsis = result.synopsis,
                            lastUpdated = now
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gemini query failed, falling back to mock simulator", e)
            }
        }

        // --- Mock scraping / scheduling simulator if Gemini is unavailable ---
        val cleanTitle = title.trim().lowercase()
        val isAnime = type == "ANIME"

        val defaultInterval = if (isAnime) 10080L else 1440L // Weekly vs Daily defaults
        val defaultChapterStr = "1"

        var matchedInterval = defaultInterval
        var matchedLatest = defaultChapterStr
        var matchedStatus = if (isAnime) "AIRING" else "ONGOING"
        var matchedSynopsis = "Tracking $title updates dynamically in the Omniverse tracker."

        // Realistic fallbacks for popular user items
        if (cleanTitle.contains("shadow slave")) {
            matchedInterval = 720 // 12 hours (twice daily)
            matchedLatest = "1864"
            matchedSynopsis = "Sunny and his companions journey through perilous dream ruins. New chapters release twice daily at 10:00 AM & 10:00 PM."
        } else if (cleanTitle.contains("lord of the") || cleanTitle.contains("lotm") || cleanTitle.contains("circle of")) {
            matchedInterval = 720
            matchedLatest = "935"
            matchedSynopsis = "The occult adventure in Cuttlefish's steampunk world continues. Regular daily releases keep the mystical community in high suspense."
        } else if (cleanTitle.contains("supreme magus")) {
            matchedInterval = 1440 // Daily
            matchedLatest = "3120"
            matchedSynopsis = "Derek McCormack's grueling rebirth in the magical world of Mogar. Daily fantasy releases filled with complex spell theory."
        } else if (cleanTitle.contains("solo leveling")) {
            matchedInterval = 10080 // Weekly
            matchedLatest = "5"
            matchedSynopsis = "Sung Jinwoo unlocks the system's true limits as the Shadow Monarch in Season 2. Airs weekly on Saturdays."
        } else if (cleanTitle.contains("re:zero") || cleanTitle.contains("re zero")) {
            matchedInterval = 10080 // Weekly
            matchedLatest = "9"
            matchedSynopsis = "Subaru struggles with insurmountable return-by-death trials in the city of watergates. Weekly drops on Wednesdays."
        } else if (cleanTitle.contains("chainsaw")) {
            matchedInterval = 10080
            matchedLatest = "12"
            matchedSynopsis = "Denji's chaotic safety commissions as Chainsaw Man. Scheduled announcements for the next upcoming seasons and arcs."
        } else if (cleanTitle.contains("demon slayer") || cleanTitle.contains("kimetsu")) {
            matchedInterval = 10080
            matchedLatest = "1"
            matchedSynopsis = "Tanjiro fights to save humanity in the Infinity Castle movie series. Episode trackers show countdown to previews and updates."
        }

        // Put next release at some future alignment (e.g. alignment around UTC 12:00 or current hours)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = now
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val baseTimeMs = cal.timeInMillis

        val latestMilestoneInt = matchedLatest.filter { it.isDigit() }.toIntOrNull() ?: (currentMilestoneInt + 1)

        var platformMetadata = "{}"
        if (cleanTitle.contains("shadow slave")) {
            platformMetadata = "{\"author\": \"Guiltythree\", \"translator\": \"Webnovel\"}"
        } else if (cleanTitle.contains("lord of the") || cleanTitle.contains("lotm") || cleanTitle.contains("circle of")) {
            platformMetadata = "{\"author\": \"Cuttlefish That Loves Diving\", \"translator\": \"CKnovel\"}"
        } else if (cleanTitle.contains("solo leveling")) {
            platformMetadata = "{\"studio\": \"A-1 Pictures\", \"genre\": \"Fantasy Action\"}"
        } else if (type == "SHOW") {
            platformMetadata = "{\"streamingPlatform\": \"Netflix\", \"season\": \"5\"}"
        } else if (type == "BOOK") {
            platformMetadata = "{\"author\": \"Unknown\", \"genre\": \"Fiction\"}"
        } else if (type == "GAME") {
            platformMetadata = "{\"developer\": \"Unknown\", \"platform\": \"Multiplatform\"}"
        } else if (type == "DEV_PROJECT") {
            platformMetadata = "{\"repoUrl\": \"github.com/user/project\", \"techStack\": \"Kotlin, Android\"}"
        }

        TrackedItem(
            id = UUID.randomUUID().toString(),
            title = title,
            category = type,
            currentMilestone = currentMilestoneInt,
            targetMilestone = latestMilestoneInt,
            releaseTimestamp = baseTimeMs + (matchedInterval * 60 * 1000) / 2, // future predicted release
            releaseIntervalMinutes = matchedInterval,
            metadataJson = platformMetadata,
            isPinned = false,
            status = matchedStatus,
            synopsis = matchedSynopsis,
            lastUpdated = now
        )
    }
}
