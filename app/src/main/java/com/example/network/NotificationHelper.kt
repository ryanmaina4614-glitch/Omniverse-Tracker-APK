package com.example.network

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object NotificationHelper {
    private const val TAG = "NotificationHelper"
    private const val CHANNEL_ID = "omniverse_updates"

    /**
     * Rewrite standard alert using selected character archetype and send a local notification.
     */
    suspend fun triggerCharacterNotification(
        context: Context,
        standardPayload: String,
        archetype: String // "STOIC", "ARROGANT", "CHAOTIC"
    ) = withContext(Dispatchers.IO) {
        
        val rewrittenText = if (GeminiRetrofitClient.isApiKeyAvailable()) {
            try {
                val promptText = """
                    You are a legendary, dramatic character from fantasy/sci-fi acting as an assistant.
                    Archetype: $archetype
                    
                    Your task is to rewrite this alert message: "$standardPayload"
                    
                    Rules:
                    1. Embody the archetype perfectly.
                       - STOIC: Calm, brief, philosophical, highly disciplined.
                       - ARROGANT: Condescending, superior, thinks they are doing a favor, laughs at the reader.
                       - CHAOTIC: Eccentric, energetic, uses sound effects, loves random destruction or unpredictability.
                    2. Keep the core facts intact (e.g. what is out, chapters, etc.).
                    3. Limit your output to 1-2 short, highly engaging sentences. Do not use markdown, emojis, or preambles. Just return the raw text.
                """.trimIndent()

                val request = GeminiRequest(
                    contents = listOf(Content(parts = listOf(Part(text = promptText)))),
                    generationConfig = GenerationConfig(temperature = 0.8f)
                )

                val response = GeminiRetrofitClient.service.generateTrackMetadata(
                    apiKey = BuildConfig.GEMINI_API_KEY,
                    request = request
                )

                val content = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
                if (!content.isNullOrBlank()) {
                    content
                } else {
                    getFallbackRewrite(standardPayload, archetype)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to rewrite notification with Gemini: ${e.message}")
                getFallbackRewrite(standardPayload, archetype)
            }
        } else {
            getFallbackRewrite(standardPayload, archetype)
        }

        // Fire notification
        sendSystemNotification(context, "Omniverse Alert: $archetype", rewrittenText)
    }

    private fun getFallbackRewrite(payload: String, archetype: String): String {
        return when (archetype.uppercase()) {
            "STOIC" -> "Progress registered. $payload. Remain focused."
            "ARROGANT" -> "Hmph, finally! $payload. Try to keep up with my speed, mortal."
            "CHAOTIC" -> "KABOOM! 🔥 Guess what?! $payload! Go read it before the universe implodes! Wheee!"
            else -> payload
        }
    }

    private fun sendSystemNotification(context: Context, title: String, text: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Omniverse Tracker Release Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Updates on releases from your subscribed Omniverse entries"
            }
            manager.createNotificationChannel(channel)
        }

        // Generate unique notification ID
        val notificationId = System.currentTimeMillis().toInt()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        manager.notify(notificationId, notification)
        Log.d(TAG, "Dispatched system notification ID $notificationId: $text")
    }
}
