package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1, // Singleton row
    val totalExp: Int = 0,
    val userTitle: String = "Acolyte",
    val scratchpadText: String = "# Deep Reality Notes\n*Type complex concepts here and tap Analyze Concept to trigger the Gemini philosophical engine...*\n\nEx: \"The ship of Theseus is replaced piece-by-piece until no original plank remains. Is it the same ship?\"",
    @ColumnInfo(defaultValue = "0") val isLightMode: Boolean = false
) {
    companion object {
        fun getTierForExp(exp: Int): String {
            return when {
                exp < 100 -> "Acolyte"
                exp < 500 -> "Logician"
                exp < 1500 -> "Astral Wanderer"
                else -> "Overlord"
            }
        }
    }
}
