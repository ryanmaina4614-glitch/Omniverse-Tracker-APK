package com.example.data

enum class Category {
    NOVEL,
    ANIME,
    SHOW,
    BOOK,
    GAME,
    DEV_PROJECT;

    companion object {
        fun fromString(value: String): Category {
            return try {
                valueOf(value.uppercase())
            } catch (e: Exception) {
                NOVEL
            }
        }
    }
}
