package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "tracked_items")
data class TrackedItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: String, // NOVEL, ANIME, SHOW, BOOK, GAME, DEV_PROJECT
    val currentMilestone: Int = 1, // e.g., chapter/page/commit streak
    val targetMilestone: Int? = null, // optional target milestone
    val releaseTimestamp: Long? = null, // milliseconds epoch of next predicted release
    val releaseIntervalMinutes: Long = 1440, // standard interval (720, 1440, 10080)
    val metadataJson: String = "{}", // Category-specific payload (e.g. author, platforms, stack)
    val isPinned: Boolean = false,
    val status: String = "ONGOING", // ONGOING, AIRING, COMPLETED, HIATUS
    val synopsis: String = "Tracked Omniverse progress.",
    val lastUpdated: Long = System.currentTimeMillis()
) {
    /**
     * Standard compatibility property mapping
     */
    val currentReadChapter: String
        get() = currentMilestone.toString()

    val lastCheckedChapter: String
        get() = if (status == "COMPLETED") currentMilestone.toString() else (currentMilestone + 1).toString()

    /**
     * Calculates milliseconds remaining until predicted release.
     */
    fun getMillisecondsRemaining(now: Long = System.currentTimeMillis()): Long {
        val target = releaseTimestamp ?: return 0L
        return if (target > now) target - now else 0L
    }

    /**
     * In Secure Mode, does this category need deep privacy?
     */
    fun isSecureCategory(): Boolean {
        // DEV_PROJECT and BOOK or anything custom can be privacy secured
        return category == "DEV_PROJECT" || category == "BOOK"
    }

    /**
     * Cosmic metric conversion utilities
     */
    fun getCosmicLightTravelMeters(now: Long = System.currentTimeMillis()): Double {
        val remainingMs = getMillisecondsRemaining(now)
        val remainingSeconds = remainingMs / 1000.0
        val speedOfLight = 299792458.0 // m/s
        return remainingSeconds * speedOfLight
    }

    fun getCosmicExpansionFactor(now: Long = System.currentTimeMillis()): Double {
        val remainingMs = getMillisecondsRemaining(now)
        val remainingSeconds = remainingMs / 1000.0
        // Hubble constant H0 approx 2.2e-18 per second fraction
        val h0 = 2.2e-18
        return remainingSeconds * h0
    }
}
