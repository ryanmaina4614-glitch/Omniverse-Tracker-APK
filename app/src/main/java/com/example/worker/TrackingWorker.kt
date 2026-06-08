package com.example.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.data.TrackedItem
import com.example.network.NotificationHelper
import com.example.network.TrackPredictor
import kotlinx.coroutines.flow.firstOrNull

class TrackingWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        Log.d("TrackingWorker", "Omniverse Background Engine cycle triggered.")
        val context = applicationContext
        val db = AppDatabase.getDatabase(context)
        val dao = db.trackedItemDao()
        val profileDao = db.userProfileDao()

        try {
            // Get all records in the tracker
            val items = dao.getAllItems().firstOrNull() ?: emptyList()
            for (item in items) {
                // Update only active NOVEL / ANIME entries
                if (item.category == "NOVEL" || item.category == "ANIME") {
                    Log.d("TrackingWorker", "Auto-refreshing tracker: ${item.title}")
                    
                    val updated = TrackPredictor.queryItemMetadataAndSchedule(
                        title = item.title,
                        type = item.category,
                        currentRead = item.currentMilestone.toString()
                    )

                    // Check if a new milestone is available
                    val latestMilestoneNum = updated.lastCheckedChapter.toIntOrNull() ?: item.currentMilestone
                    val currentMilestoneNum = item.currentMilestone
                    
                    if (latestMilestoneNum > currentMilestoneNum) {
                        // User has pending chapters to catch up
                        val amountOfNewContent = latestMilestoneNum - currentMilestoneNum
                        
                        // Fire a random character-voiced notification!
                        val archetypes = listOf("STOIC", "ARROGANT", "CHAOTIC")
                        val selectedArchetype = archetypes.random()
                        
                        val payload = "New update for '${item.title}' detected! Current progress: milestone $currentMilestoneNum out of $latestMilestoneNum."
                        
                        NotificationHelper.triggerCharacterNotification(
                            context = context,
                            standardPayload = payload,
                            archetype = selectedArchetype
                        )
                        
                        // Award EXP for getting updates
                        val currentProfile = profileDao.getUserProfile()
                        if (currentProfile != null) {
                            val expEarned = amountOfNewContent * 10
                            profileDao.updateProfile(
                                currentProfile.copy(
                                    totalExp = currentProfile.totalExp + expEarned,
                                    userTitle = com.example.data.UserProfile.getTierForExp(currentProfile.totalExp + expEarned)
                                )
                            )
                        }
                    }

                    // Save predictions
                    val merged = item.copy(
                        releaseIntervalMinutes = updated.releaseIntervalMinutes,
                        releaseTimestamp = updated.releaseTimestamp ?: item.releaseTimestamp,
                        status = updated.status,
                        synopsis = updated.synopsis,
                        lastUpdated = System.currentTimeMillis()
                    )
                    dao.updateItem(merged)
                }
            }
            return Result.success()
        } catch (e: Exception) {
            Log.e("TrackingWorker", "WorkManager cycle error: ${e.message}", e)
            return Result.retry()
        }
    }
}
