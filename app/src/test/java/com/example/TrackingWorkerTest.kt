package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.data.AppDatabase
import com.example.data.TrackedItem
import com.example.data.UserProfile
import com.example.network.*
import com.example.worker.TrackingWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrackingWorkerTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        
        // Setup a fast in-memory database for clean, isolated tests
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        
        AppDatabase.setTestDatabase(db)

        // Mock Gemini API responses for testing parsing logic
        val mockApiService = object : GeminiApiService {
            override suspend fun generateTrackMetadata(apiKey: String, request: GeminiRequest): GeminiResponse {
                val mockJson = """
                    {
                      "estimatedLatestChapterOrEpisode": "1850",
                      "releaseIntervalMinutes": 720,
                      "predictedNextReleaseTimeIso": "2026-06-10T15:00:00Z",
                      "status": "ONGOING",
                      "synopsis": "Sunny discovers the truth behind the Soul Sea after long-forgotten battles."
                    }
                """.trimIndent()
                return GeminiResponse(
                    candidates = listOf(
                        Candidate(
                            content = Content(
                                parts = listOf(
                                    Part(text = mockJson)
                                )
                            )
                        )
                    )
                )
            }
        }

        // Set test overrides
        GeminiRetrofitClient.mockService = mockApiService
        GeminiRetrofitClient.apiAvailableOverride = true
    }

    @After
    fun tearDown() {
        db.close()
        AppDatabase.setTestDatabase(null)
        GeminiRetrofitClient.mockService = null
        GeminiRetrofitClient.apiAvailableOverride = null
    }

    @Test
    fun testGeminiResponseParsing() = runBlocking {
        // Query metadata and schedule using our mocked Gemini parser
        val resultItem = TrackPredictor.queryItemMetadataAndSchedule(
            title = "Shadow Slave",
            type = "NOVEL",
            currentRead = "1800"
        )

        // Verify accurate parsing of structured Gemini responses
        assertNotNull(resultItem)
        assertEquals("Shadow Slave", resultItem.title)
        assertEquals("NOVEL", resultItem.category)
        assertEquals(1800, resultItem.currentMilestone)
        assertEquals(1850, resultItem.targetMilestone) // Parsed estimatedLatestChapterOrEpisode
        assertEquals(720L, resultItem.releaseIntervalMinutes) // Parsed releaseIntervalMinutes
        assertEquals("ONGOING", resultItem.status) // Parsed status
        assertEquals(
            "Sunny discovers the truth behind the Soul Sea after long-forgotten battles.",
            resultItem.synopsis
        ) // Parsed synopsis
    }

    @Test
    fun testTrackingWorkerDatabaseTriggersAndExpAwarding() = runBlocking {
        val dao = db.trackedItemDao()
        val profileDao = db.userProfileDao()

        // Seed initial tracked item in the database
        val testItem = TrackedItem(
            id = "test-uuid-123",
            title = "Shadow Slave",
            category = "NOVEL",
            currentMilestone = 1800,
            targetMilestone = 1800,
            isPinned = false,
            status = "ONGOING",
            synopsis = "Old synopsis",
            lastUpdated = System.currentTimeMillis()
        )
        dao.insertItem(testItem)

        // Seed initial user profile
        val testProfile = UserProfile(
            id = 1,
            totalExp = 50,
            userTitle = "Acolyte"
        )
        profileDao.insertProfile(testProfile)

        // Instantiate TrackingWorker via the test work builder
        val worker = TestListenableWorkerBuilder<TrackingWorker>(context).build()

        // Execute the background job
        val result = worker.doWork()

        // Assert that worker successfully completed its logic cycle
        assertEquals(ListenableWorker.Result.success(), result)

        // Verify that database triggers successfully modified the TrackedItem properties
        val updatedItems = dao.getAllItems().first()
        val updatedItem = updatedItems.find { it.id == "test-uuid-123" }
        assertNotNull(updatedItem)
        assertEquals(1850, updatedItem?.targetMilestone)
        assertEquals("ONGOING", updatedItem?.status)
        assertEquals(720L, updatedItem?.releaseIntervalMinutes)
        assertEquals(
            "Sunny discovers the truth behind the Soul Sea after long-forgotten battles.",
            updatedItem?.synopsis
        )

        // Verify that database triggers successfully upgraded user profile EXP and Title Rank in response to new chapters!
        // Exp earned = (1850 - 1800) * 10 = 500 EXP
        // Total Exp = 50 + 500 = 550 EXP
        val finalProfile = profileDao.getUserProfile()
        assertNotNull(finalProfile)
        assertEquals(550, finalProfile?.totalExp)
        assertEquals("Astral Wanderer", finalProfile?.userTitle) // Correctly scaled up from Acolyte
    }
}
