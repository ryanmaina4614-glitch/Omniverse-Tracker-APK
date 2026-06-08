package com.example.worker

import android.app.Activity
import android.util.Log
import androidx.work.WorkManager

object TrackingWorkerManager {
    private const val TAG = "TrackingWorkerManager"

    fun cleanup(activity: Activity) {
        Log.d(TAG, "Initiating cleanup of background tasks and active observers for ${activity.localClassName}.")
        try {
            val context = activity.applicationContext
            val workManager = WorkManager.getInstance(context)
            workManager.cancelAllWork()
            workManager.pruneWork()
            Log.d(TAG, "WorkManager tasks cancelled and pruned successfully.")
        } catch (e: Exception) {
            Log.e(TAG, "Error cleaning up WorkManager references: ${e.message}", e)
        }
    }
}
