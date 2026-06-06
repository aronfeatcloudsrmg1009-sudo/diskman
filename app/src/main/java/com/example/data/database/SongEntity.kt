package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val bpm: Int,
    val musicalKey: String,
    val emotion: String, // "Nostalgia", "Energía", "Relajación", "Épica", "Motivación", "Tristeza"
    val energyLevel: Double, // 0.0 to 1.0
    val waveColorHex: String,
    val lyrics: String,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedTimestamp: Long = 0L,
    val coverArtUrl: String? = null
)

@Entity(tableName = "playback_history")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: String,
    val songTitle: String,
    val artist: String,
    val timestamp: Long = System.currentTimeMillis()
)
