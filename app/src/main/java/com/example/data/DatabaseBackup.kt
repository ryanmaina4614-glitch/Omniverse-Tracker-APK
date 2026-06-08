package com.example.data

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DatabaseBackup(
    val trackedItems: List<TrackedItemBackup>? = null,
    val userProfile: UserProfileBackup? = null
)

@JsonClass(generateAdapter = true)
data class TrackedItemBackup(
    val id: String,
    val title: String,
    val category: String,
    val currentMilestone: Int,
    val targetMilestone: Int? = null,
    val releaseTimestamp: Long? = null,
    val releaseIntervalMinutes: Long,
    val metadataJson: String,
    val isPinned: Boolean,
    val status: String,
    val synopsis: String,
    val lastUpdated: Long
)

@JsonClass(generateAdapter = true)
data class UserProfileBackup(
    val totalExp: Int,
    val userTitle: String,
    val scratchpadText: String,
    val isLightMode: Boolean
)

fun TrackedItem.toBackup() = TrackedItemBackup(
    id = id,
    title = title,
    category = category,
    currentMilestone = currentMilestone,
    targetMilestone = targetMilestone,
    releaseTimestamp = releaseTimestamp,
    releaseIntervalMinutes = releaseIntervalMinutes,
    metadataJson = metadataJson,
    isPinned = isPinned,
    status = status,
    synopsis = synopsis,
    lastUpdated = lastUpdated
)

fun TrackedItemBackup.toEntity() = TrackedItem(
    id = id,
    title = title,
    category = category,
    currentMilestone = currentMilestone,
    targetMilestone = targetMilestone,
    releaseTimestamp = releaseTimestamp,
    releaseIntervalMinutes = releaseIntervalMinutes,
    metadataJson = metadataJson,
    isPinned = isPinned,
    status = status,
    synopsis = synopsis,
    lastUpdated = lastUpdated
)

fun UserProfile.toBackup() = UserProfileBackup(
    totalExp = totalExp,
    userTitle = userTitle,
    scratchpadText = scratchpadText,
    isLightMode = isLightMode
)

fun UserProfileBackup.toEntity() = UserProfile(
    id = 1,
    totalExp = totalExp,
    userTitle = userTitle,
    scratchpadText = scratchpadText,
    isLightMode = isLightMode
)
