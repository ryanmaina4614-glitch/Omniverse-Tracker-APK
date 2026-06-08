package com.example.data

import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import java.util.TimeZone

class TrackedItemRepository(
    private val dao: TrackedItemDao,
    private val profileDao: UserProfileDao
) {
    val allTrackedItems: Flow<List<TrackedItem>> = dao.getAllItems()
    val userProfileFlow: Flow<UserProfile?> = profileDao.getUserProfileFlow()

    suspend fun getItemById(id: String): TrackedItem? = dao.getItemById(id)

    suspend fun getTopPinnedItems(): List<TrackedItem> = dao.getTopPinnedItems()

    suspend fun insertItem(item: TrackedItem): Long = dao.insertItem(item)

    suspend fun updateItem(item: TrackedItem) = dao.updateItem(item)

    suspend fun deleteItem(item: TrackedItem) = dao.deleteItem(item)

    suspend fun deleteItemById(id: String) = dao.deleteItemById(id)
    
    suspend fun getCount(): Int = dao.getCount()

    // --- Profile actions ---
    suspend fun getUserProfile(): UserProfile? = profileDao.getUserProfile()

    suspend fun increaseExp(amount: Int) {
        val currentProfile = profileDao.getUserProfile() ?: UserProfile()
        val newExp = currentProfile.totalExp + amount
        val newTitle = UserProfile.getTierForExp(newExp)
        profileDao.insertProfile(
            currentProfile.copy(
                totalExp = newExp,
                userTitle = newTitle
            )
        )
    }

    /**
     * Seeds the database with standard popular multi-category trackers and initializes progress profiles.
     */
    suspend fun seedPopularItemsIfEmpty() {
        // Initialize user profile singleton if empty
        if (profileDao.getUserProfile() == null) {
            profileDao.insertProfile(UserProfile(totalExp = 25, userTitle = "Acolyte"))
        }

        if (dao.getCount() == 0) {
            val nowMs = System.currentTimeMillis()
            
            // Base timestamps helper
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = nowMs
                set(Calendar.HOUR_OF_DAY, 18)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val baseTimeToday = cal.timeInMillis

            // NOVEL
            dao.insertItem(
                TrackedItem(
                    title = "Shadow Slave",
                    category = "NOVEL",
                    currentMilestone = 1852,
                    targetMilestone = 2500,
                    releaseTimestamp = baseTimeToday + 12 * 3600 * 1000, // 12 hours from now
                    releaseIntervalMinutes = 720,
                    metadataJson = "{\"author\": \"Guiltythree\", \"translator\": \"Webnovel\"}",
                    isPinned = true,
                    status = "ONGOING",
                    synopsis = "Lost in a magical nightmare realm, Sunny must survive against ancient abominations and cruel deities.",
                    lastUpdated = nowMs
                )
            )

            // ANIME
            dao.insertItem(
                TrackedItem(
                    title = "Solo Leveling Season 2",
                    category = "ANIME",
                    currentMilestone = 4,
                    targetMilestone = 12,
                    releaseTimestamp = baseTimeToday + 24 * 3600 * 1000, 
                    releaseIntervalMinutes = 10080,
                    metadataJson = "{\"studio\": \"A-1 Pictures\", \"broadcast\": \"Saturdays\"}",
                    isPinned = true,
                    status = "AIRING",
                    synopsis = "Sung Jinwoo commands his rising Shadow Army to repel the Monarch raid. Airs weekly on Saturdays.",
                    lastUpdated = nowMs
                )
            )

            // BOOK
            dao.insertItem(
                TrackedItem(
                    title = "The Way of Kings",
                    category = "BOOK",
                    currentMilestone = 450,
                    targetMilestone = 1007,
                    releaseTimestamp = null,
                    releaseIntervalMinutes = 0,
                    metadataJson = "{\"author\": \"Brandon Sanderson\", \"genre\": \"High Fantasy\"}",
                    isPinned = false,
                    status = "ONGOING",
                    synopsis = "Roshar is a world of stone and storms. Kaladin learns the ancient bonds of the Knights Radiant.",
                    lastUpdated = nowMs
                )
            )

            // GAME
            dao.insertItem(
                TrackedItem(
                    title = "Elden Ring DLC",
                    category = "GAME",
                    currentMilestone = 2, // e.g. major bosses cleared
                    targetMilestone = 10,
                    releaseTimestamp = null,
                    releaseIntervalMinutes = 0,
                    metadataJson = "{\"developer\": \"FromSoftware\", \"platform\": \"PS5 / PC\"}",
                    isPinned = false,
                    status = "ONGOING",
                    synopsis = "Miquella the Kind awaits in the Land of Shadow. Defeat Messmer and uncover the tree crucible secrets.",
                    lastUpdated = nowMs
                )
            )

            // DEV_PROJECT
            dao.insertItem(
                TrackedItem(
                    title = "Omniverse Tracker Core",
                    category = "DEV_PROJECT",
                    currentMilestone = 15, // commit streaks or milestones completed
                    targetMilestone = 50,
                    releaseTimestamp = baseTimeToday + 4 * 3600 * 1000, // release target
                    releaseIntervalMinutes = 1440,
                    metadataJson = "{\"repoUrl\": \"github.com/aistudio/omni-track\", \"techStack\": \"Kotlin, Compose, Room\"}",
                    isPinned = true,
                    status = "ONGOING",
                    synopsis = "Designing an elite low-latency, multi-faceted tracking dashboard with integrated AI services.",
                    lastUpdated = nowMs
                )
            )
        }
    }
}
