package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackedItemDao {
    @Query("SELECT * FROM tracked_items ORDER BY isPinned DESC, lastUpdated DESC")
    fun getAllItems(): Flow<List<TrackedItem>>

    @Query("SELECT * FROM tracked_items WHERE id = :id")
    suspend fun getItemById(id: String): TrackedItem?

    @Query("SELECT * FROM tracked_items WHERE isPinned = 1 ORDER BY lastUpdated DESC LIMIT 3")
    suspend fun getTopPinnedItems(): List<TrackedItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: TrackedItem): Long

    @Update
    suspend fun updateItem(item: TrackedItem)

    @Delete
    suspend fun deleteItem(item: TrackedItem)

    @Query("DELETE FROM tracked_items WHERE id = :id")
    suspend fun deleteItemById(id: String)
    
    @Query("DELETE FROM tracked_items")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM tracked_items")
    suspend fun getCount(): Int
}
