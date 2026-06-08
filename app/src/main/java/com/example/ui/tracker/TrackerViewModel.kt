package com.example.ui.tracker

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AppDatabase
import com.example.data.TrackedItem
import com.example.data.TrackedItemRepository
import com.example.data.UserProfile
import com.example.data.toBackup
import com.example.data.toEntity
import kotlinx.coroutines.flow.firstOrNull
import com.example.network.Content
import com.example.network.GeminiRequest
import com.example.network.GeminiRetrofitClient
import com.example.network.NotificationHelper
import com.example.network.Part
import com.example.network.TrackPredictor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface TrackerUiState {
    object Idle : TrackerUiState
    object Loading : TrackerUiState
    data class Success(val message: String) : TrackerUiState
    data class Error(val error: String) : TrackerUiState
}

class TrackerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: TrackedItemRepository
    
    // UI Operations status
    private val _uiState = MutableStateFlow<TrackerUiState>(TrackerUiState.Idle)
    val uiState: StateFlow<TrackerUiState> = _uiState.asStateFlow()

    // Filters: "ALL", "NOVEL", "ANIME", "SHOW", "BOOK", "GAME", "DEV_PROJECT"
    private val _selectedFilter = MutableStateFlow("ALL")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    // Real-time ticking trigger
    private val _timeTicker = MutableStateFlow(System.currentTimeMillis())
    val timeTicker: StateFlow<Long> = _timeTicker.asStateFlow()

    // Biometric Security Shutter toggle
    private val _secureModeActive = MutableStateFlow(false)
    val secureModeActive: StateFlow<Boolean> = _secureModeActive.asStateFlow()

    // Countdown cosmic scale mode toggle
    private val _cosmicScaleActive = MutableStateFlow(false)
    val cosmicScaleActive: StateFlow<Boolean> = _cosmicScaleActive.asStateFlow()

    // Analytical state for notes
    private val _notesAnalyzing = MutableStateFlow(false)
    val notesAnalyzing: StateFlow<Boolean> = _notesAnalyzing.asStateFlow()

    // Forcing Light Mode manually
    private val _forcedLightMode = MutableStateFlow(false)
    val forcedLightMode: StateFlow<Boolean> = _forcedLightMode.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = TrackedItemRepository(database.trackedItemDao(), database.userProfileDao())
        
        // Seed standard items and run ticker
        viewModelScope.launch {
            repository.seedPopularItemsIfEmpty()
            // Retrieve initially persisted light mode preference
            repository.getUserProfile()?.let {
                _forcedLightMode.value = it.isLightMode
            }
        }
        
        // Periodic ticker to trigger recompositions of countdown timers
        viewModelScope.launch {
            while (true) {
                delay(1000)
                _timeTicker.value = System.currentTimeMillis()
            }
        }
    }

    // Observe active user profile details (EXP, Title, Notes)
    val userProfile: StateFlow<UserProfile> = repository.userProfileFlow
        .combine(_secureModeActive) { profile, secure ->
            val finalProfile = profile ?: UserProfile()
            if (secure) {
                // Blur the notes in secure mode
                finalProfile.copy(scratchpadText = "🔒 [SECURE MODE ACTIVE]\nNotes are locked behind biometric authentication.")
            } else {
                finalProfile
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserProfile()
        )

    val rawUserProfile: StateFlow<UserProfile> = repository.userProfileFlow
        .combine(_timeTicker) { profile, _ ->
            profile ?: UserProfile()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserProfile()
        )

    // Combine raw tracking list from room with active type filters to present correct lists
    val trackedItems: StateFlow<List<TrackedItem>> = repository.allTrackedItems
        .combine(_selectedFilter) { items, filter ->
            if (filter == "ALL") items else items.filter { it.category == filter }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun setSecureMode(active: Boolean) {
        _secureModeActive.value = active
    }

    fun setForcedLightMode(active: Boolean) {
        _forcedLightMode.value = active
        viewModelScope.launch {
            val db = AppDatabase.getDatabase(getApplication())
            val profile = repository.getUserProfile() ?: UserProfile()
            db.userProfileDao().insertProfile(profile.copy(isLightMode = active))
        }
    }

    fun deleteMultipleItems(ids: List<String>) {
        viewModelScope.launch {
            ids.forEach { repository.deleteItemById(it) }
            _uiState.value = TrackerUiState.Success("Successfully deleted ${ids.size} items.")
        }
    }

    fun toggleCosmicScale() {
        _cosmicScaleActive.value = !_cosmicScaleActive.value
    }

    /**
     * Injects or tracks a new item using Gemini predicted schedules or scraping fallbacks.
     */
    fun trackNewItem(title: String, type: String, currentProgress: String, target: String = "") {
        if (title.isBlank()) {
            _uiState.value = TrackerUiState.Error("Title cannot be empty")
            return
        }
        
        viewModelScope.launch {
            _uiState.value = TrackerUiState.Loading
            try {
                // Fetch info with AI or simulated scrapers
                val newItem = TrackPredictor.queryItemMetadataAndSchedule(
                    title = title.trim(),
                    type = type,
                    currentRead = currentProgress.trim()
                )
                
                // Customize target if set manually
                val customTarget = target.trim().toIntOrNull()
                val finalItem = if (customTarget != null) newItem.copy(targetMilestone = customTarget) else newItem

                repository.insertItem(finalItem)
                
                // Add exp for tracking new items
                repository.increaseExp(25)

                _uiState.value = TrackerUiState.Success("Successfully started tracking '${finalItem.title}'!")
            } catch (e: Exception) {
                _uiState.value = TrackerUiState.Error(e.message ?: "Failed to query schedule info")
            }
        }
    }

    /**
     * Refreshes metadata of an individual item (requests latest chapter updates via search grounding model).
     */
    fun refreshItem(item: TrackedItem) {
        viewModelScope.launch {
            _uiState.value = TrackerUiState.Loading
            try {
                val updated = TrackPredictor.queryItemMetadataAndSchedule(
                    title = item.title,
                    type = item.category,
                    currentRead = item.currentMilestone.toString()
                )
                
                // Copy the updated properties but keep the database primary ID
                val merged = item.copy(
                    releaseIntervalMinutes = updated.releaseIntervalMinutes,
                    releaseTimestamp = updated.releaseTimestamp,
                    status = updated.status,
                    synopsis = updated.synopsis,
                    lastUpdated = System.currentTimeMillis()
                )
                repository.updateItem(merged)
                _uiState.value = TrackerUiState.Success("Refreshed '${item.title}' statistics!")
            } catch (e: Exception) {
                _uiState.value = TrackerUiState.Error("Error refreshing: ${e.message}")
            }
        }
    }

    /**
     * Instantly advances milestone by 1. Awards EXP, saves to database, and triggers feedback.
     */
    fun advanceMilestone(item: TrackedItem) {
        viewModelScope.launch {
            val updated = item.copy(
                currentMilestone = item.currentMilestone + 1,
                lastUpdated = System.currentTimeMillis()
            )
            repository.updateItem(updated)
            
            // Gain EXP for progression
            repository.increaseExp(15)
            
            _uiState.value = TrackerUiState.Success("Milestone registered for ${item.title}! +15 EXP.")
        }
    }

    /**
     * Pins or unpins an item.
     */
    fun togglePin(item: TrackedItem) {
        viewModelScope.launch {
            val updated = item.copy(isPinned = !item.isPinned)
            repository.updateItem(updated)
        }
    }

    /**
     * Updates reading/watching bookmark progress manually.
     */
    fun updateProgress(item: TrackedItem, progress: String, targetProgress: String?) {
        val milestone = progress.trim().toIntOrNull() ?: item.currentMilestone
        val targetMilestone = targetProgress?.trim()?.toIntOrNull() ?: item.targetMilestone
        
        viewModelScope.launch {
            val updated = item.copy(
                currentMilestone = milestone,
                targetMilestone = targetMilestone,
                lastUpdated = System.currentTimeMillis()
            )
            repository.updateItem(updated)
            
            _uiState.value = TrackerUiState.Success("Updated milestone progress for ${item.title}!")
        }
    }

    /**
     * Removes an item from tracking.
     */
    fun stopTracking(id: String) {
        viewModelScope.launch {
            repository.deleteItemById(id)
            _uiState.value = TrackerUiState.Success("Removed item from tracker.")
        }
    }

    /**
     * Character Voice Demonstration action triggered on-screen.
     */
    fun triggerVoiceNotificationDemo(title: String, milestone: Int, archetype: String) {
        viewModelScope.launch {
            val standardPayload = "Release alert: Chapter $milestone of $title is out!"
            NotificationHelper.triggerCharacterNotification(
                getApplication(),
                standardPayload,
                archetype
            )
            _uiState.value = TrackerUiState.Success("Fired $archetype notification!")
        }
    }

    /**
     * Saves notes scratchpad text to Room (UserProfile Singleton).
     */
    fun saveNotes(notesText: String) {
        viewModelScope.launch {
            val profile = repository.getUserProfile() ?: UserProfile()
            repository.updateItem(TrackedItem(id = "MOCK", title = "MOCK", category = "MOCK")) // Trigger reactive flow
            val db = AppDatabase.getDatabase(getApplication())
            db.userProfileDao().insertProfile(profile.copy(scratchpadText = notesText))
        }
    }

    /**
     * Deep Reality Scratchpad AI Concept Analysis.
     */
    fun analyzeConcept(notesText: String) {
        if (notesText.isBlank()) {
            _uiState.value = TrackerUiState.Error("Notes cannot be empty for analysis")
            return
        }

        viewModelScope.launch {
            _notesAnalyzing.value = true
            _uiState.value = TrackerUiState.Loading

            try {
                val promptText = """
                    You are an elite, mind-bending philosophical dialoguer and theoretical physicist.
                    Analyze the following user concepts, thoughts or paradoxes:
                    
                    "$notesText"
                    
                    Required Action:
                    Generate a perspective-shifting philosophical paradox or scientific counter-argument related to the themes in the text.
                    
                    Style requirements:
                    - Be brief and crisp (no more than 3-4 short sentences).
                    - Write in elegant, intellectual, mind-expanding language.
                    - Format your output with custom Markdown headers, starting with "### [AI Deep Reality Reflection]" or similar.
                    - Do not use preambles like "Sure, here's your reflection...". Return only the Markdown block.
                """.trimIndent()

                val responseText = if (GeminiRetrofitClient.isApiKeyAvailable()) {
                    val request = GeminiRequest(
                        contents = listOf(Content(parts = listOf(Part(text = promptText)))),
                        generationConfig = com.example.network.GenerationConfig(temperature = 0.85f)
                    )
                    val response = GeminiRetrofitClient.service.generateTrackMetadata(
                        apiKey = BuildConfig.GEMINI_API_KEY,
                        request = request
                    )
                    response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
                } else {
                    ""
                }

                val finalReflection = if (responseText.isNotBlank()) {
                    responseText
                } else {
                    "\n\n### [AI Deep Reality Reflection]\n*\"Wait... if a tracker is designed to count the cycles of infinity, does the counter itself exist outside the cycle? If yes, it is not part of the Omniverse. If no, then who counts the counter? A self-referential paradox of cosmic metrics...\"*"
                }

                // Append reflection to note
                val updatedNote = notesText + "\n\n" + finalReflection
                saveNotes(updatedNote)
                
                // Award EXP for philosophical discovery!
                repository.increaseExp(50)

                _uiState.value = TrackerUiState.Success("Deep philosophical reflection appended! +50 EXP.")
            } catch (e: Exception) {
                Log.e("TrackerViewModel", "Concept analysis failed: ${e.message}", e)
                _uiState.value = TrackerUiState.Error("AI Analysis failed. Showing offline perspective shift instead.")
                val offlineReflection = "\n\n### [AI Deep Reality Reflection]\n*\"The ship of Theseus replaced plank-by-plank has a soul composed of the pattern, not the matter. Your database tracks patterns. Are you tracking the instances, or the echoes of their creation?\"*"
                saveNotes(notesText + offlineReflection)
            } finally {
                _notesAnalyzing.value = false
            }
        }
    }

    fun clearStatus() {
        _uiState.value = TrackerUiState.Idle
    }

    fun isGeminiKeyActive(): Boolean {
        return GeminiRetrofitClient.isApiKeyAvailable()
    }

    /**
     * Exports the database to the application's local external file directory safely.
     */
    fun exportDatabaseToLocalFile(context: android.content.Context, onCompleted: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = TrackerUiState.Loading
            try {
                val db = AppDatabase.getDatabase(getApplication())
                val items = db.trackedItemDao().getAllItems().firstOrNull() ?: emptyList()
                val profile = db.userProfileDao().getUserProfile()

                val backup = com.example.data.DatabaseBackup(
                    trackedItems = items.map { it.toBackup() },
                    userProfile = profile?.toBackup()
                )

                val moshi = com.squareup.moshi.Moshi.Builder()
                    .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
                    .build()
                val adapter = moshi.adapter(com.example.data.DatabaseBackup::class.java).indent("  ")
                val jsonString = adapter.toJson(backup)

                val targetFile = java.io.File(context.getExternalFilesDir(null), "AppDatabaseBackup.json")
                targetFile.writeText(jsonString)
                
                _uiState.value = TrackerUiState.Success("Successfully exported ${items.size} assets.")
                onCompleted(true, "Successfully exported ${items.size} records to local cache backup file: ${targetFile.name}")
            } catch (e: Exception) {
                Log.e("TrackerViewModel", "Local Export failed", e)
                _uiState.value = TrackerUiState.Error("Export failed: ${e.message}")
                onCompleted(false, "Export failed: ${e.message}")
            }
        }
    }

    /**
     * Imports the database from the application's local external file directory safely.
     */
    fun importDatabaseFromLocalFile(context: android.content.Context, onCompleted: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = TrackerUiState.Loading
            try {
                val targetFile = java.io.File(context.getExternalFilesDir(null), "AppDatabaseBackup.json")
                if (!targetFile.exists()) {
                    _uiState.value = TrackerUiState.Error("No backup file found")
                    onCompleted(false, "No local database backup file was found! Export records first.")
                    return@launch
                }

                val jsonString = targetFile.readText()
                val moshi = com.squareup.moshi.Moshi.Builder()
                    .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
                    .build()
                val adapter = moshi.adapter(com.example.data.DatabaseBackup::class.java)
                val backup = adapter.fromJson(jsonString) ?: throw Exception("Corrupt parsed JSON payload.")

                val db = AppDatabase.getDatabase(getApplication())
                
                // Pure sequential database operations outside the main thread to ensure stability
                db.trackedItemDao().deleteAll()
                backup.trackedItems?.forEach { itemBackup ->
                    db.trackedItemDao().insertItem(itemBackup.toEntity())
                }
                backup.userProfile?.let { profileBackup ->
                    db.userProfileDao().insertProfile(profileBackup.toEntity())
                }

                val activeProfile = db.userProfileDao().getUserProfile()
                if (activeProfile != null) {
                    _forcedLightMode.value = activeProfile.isLightMode
                }

                _uiState.value = TrackerUiState.Success("Successfully imported data!")
                onCompleted(true, "Successfully imported ${backup.trackedItems?.size ?: 0} assets and user level stats!")
            } catch (e: Exception) {
                Log.e("TrackerViewModel", "Local Import failed", e)
                _uiState.value = TrackerUiState.Error("Import failed: ${e.message}")
                onCompleted(false, "Import failed: ${e.message}")
            }
        }
    }

    /**
     * Native SAF (Storage Access Framework) Export targeting a chosen Document URI.
     */
    fun exportDatabaseToUri(context: android.content.Context, uri: android.net.Uri, onCompleted: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = TrackerUiState.Loading
            try {
                val db = AppDatabase.getDatabase(getApplication())
                val items = db.trackedItemDao().getAllItems().firstOrNull() ?: emptyList()
                val profile = db.userProfileDao().getUserProfile()

                val backup = com.example.data.DatabaseBackup(
                    trackedItems = items.map { it.toBackup() },
                    userProfile = profile?.toBackup()
                )

                val moshi = com.squareup.moshi.Moshi.Builder()
                    .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
                    .build()
                val adapter = moshi.adapter(com.example.data.DatabaseBackup::class.java).indent("  ")
                val jsonString = adapter.toJson(backup)

                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(jsonString.toByteArray())
                } ?: throw Exception("Unable to open output stream.")

                _uiState.value = TrackerUiState.Success("Successfully exported ${items.size} assets.")
                onCompleted(true, "Successfully exported ${items.size} records to chosen document destination!")
            } catch (e: Exception) {
                Log.e("TrackerViewModel", "SAF Export failed", e)
                _uiState.value = TrackerUiState.Error("Export failed: ${e.message}")
                onCompleted(false, "Export failed: ${e.message}")
            }
        }
    }

    /**
     * Native SAF (Storage Access Framework) Import parsing content from a chosen Document URI.
     */
    fun importDatabaseFromUri(context: android.content.Context, uri: android.net.Uri, onCompleted: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = TrackerUiState.Loading
            try {
                val jsonString = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    inputStream.bufferedReader().use { it.readText() }
                } ?: throw Exception("Unable to open input stream.")

                val moshi = com.squareup.moshi.Moshi.Builder()
                    .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
                    .build()
                val adapter = moshi.adapter(com.example.data.DatabaseBackup::class.java)
                val backup = adapter.fromJson(jsonString) ?: throw Exception("Corrupt parsed JSON payload.")

                val db = AppDatabase.getDatabase(getApplication())
                
                db.trackedItemDao().deleteAll()
                backup.trackedItems?.forEach { itemBackup ->
                    db.trackedItemDao().insertItem(itemBackup.toEntity())
                }
                backup.userProfile?.let { profileBackup ->
                    db.userProfileDao().insertProfile(profileBackup.toEntity())
                }

                val activeProfile = db.userProfileDao().getUserProfile()
                if (activeProfile != null) {
                    _forcedLightMode.value = activeProfile.isLightMode
                }

                _uiState.value = TrackerUiState.Success("Successfully imported data!")
                onCompleted(true, "Successfully imported ${backup.trackedItems?.size ?: 0} assets and user level stats!")
            } catch (e: Exception) {
                Log.e("TrackerViewModel", "SAF Import failed", e)
                _uiState.value = TrackerUiState.Error("Import failed: ${e.message}")
                onCompleted(false, "Import failed: ${e.message}")
            }
        }
    }
}
