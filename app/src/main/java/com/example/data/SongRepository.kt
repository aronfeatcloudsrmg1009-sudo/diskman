package com.example.data

import android.content.Context
import com.example.data.database.AppDatabase
import com.example.data.database.DatabaseInitializer
import com.example.data.database.HistoryEntry
import com.example.data.database.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SongRepository(context: Context) {
    private val appDatabase = AppDatabase.getInstance(context)
    private val songDao = appDatabase.songDao

    val allSongs: Flow<List<SongEntity>> = songDao.getAllSongs()
        .flowOn(Dispatchers.IO)

    val playbackHistory: Flow<List<HistoryEntry>> = songDao.getHistory()
        .flowOn(Dispatchers.IO)

    val totalHoursListened: Flow<Double> = songDao.getTotalPlayTimeEstimate()
        .map { estimatedSec ->
            // Let's multiply historical play count to give nice realistic listening hour stats,
            // or compute playCount * durationSec / 3600.0 dynamically!
            estimatedSec?.let { it.toDouble() / 3600.0 } ?: 0.0
        }
        .flowOn(Dispatchers.IO)

    suspend fun checkAndPreseedDatabase() = withContext(Dispatchers.IO) {
        val currentSongs = songDao.getAllSongs().first()
        if (currentSongs.isEmpty()) {
            songDao.insertSongs(DatabaseInitializer.defaultSongs)
        }
    }

    suspend fun toggleFavorite(songId: String, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        songDao.setFavorite(songId, isFavorite)
    }

    suspend fun recordPlay(songId: String) = withContext(Dispatchers.IO) {
        val song = songDao.getSongById(songId)
        if (song != null) {
            val now = System.currentTimeMillis()
            songDao.incrementPlayCount(songId, now)
            val historyEntry = HistoryEntry(
                songId = song.id,
                songTitle = song.title,
                artist = song.artist,
                timestamp = now
            )
            songDao.insertHistory(historyEntry)
        }
    }

    suspend fun getSongById(id: String): SongEntity? = withContext(Dispatchers.IO) {
        songDao.getSongById(id)
    }

    suspend fun updateSong(song: SongEntity) = withContext(Dispatchers.IO) {
        songDao.updateSong(song)
    }

    suspend fun insertSongs(songs: List<SongEntity>) = withContext(Dispatchers.IO) {
        val existingSongs = songDao.getAllSongs().first().map { it.id }.toSet()
        val newSongs = songs.filter { it.id !in existingSongs }
        if (newSongs.isNotEmpty()) {
            songDao.insertSongs(newSongs)
        }
    }

    suspend fun deleteSong(songId: String) = withContext(Dispatchers.IO) {
        songDao.deleteSongById(songId)
    }
}
