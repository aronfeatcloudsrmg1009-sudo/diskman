package com.example.audio.stem_player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import kotlinx.coroutines.*

/**
 * Handles perfectly synchronized playback of the 4 stems using ExoPlayer.
 * Exposes individual volume controls to support Mute, Solo, and Fades.
 */
class SyncedStemPlayer(private val context: Context) {

    private var vocalPlayer: ExoPlayer? = null
    private var drumPlayer: ExoPlayer? = null
    private var bassPlayer: ExoPlayer? = null
    private var otherPlayer: ExoPlayer? = null

    private val allPlayers: List<ExoPlayer>
        get() = listOfNotNull(vocalPlayer, drumPlayer, bassPlayer, otherPlayer)

    var isReady = false
        private set

    fun prepare(stemsDir: File) {
        release()
        
        vocalPlayer = ExoPlayer.Builder(context).build().apply { 
            setMediaItem(MediaItem.fromUri(File(stemsDir, "vocals.wav").toURI().toString()))
        }
        drumPlayer = ExoPlayer.Builder(context).build().apply { 
            setMediaItem(MediaItem.fromUri(File(stemsDir, "drums.wav").toURI().toString()))
        }
        bassPlayer = ExoPlayer.Builder(context).build().apply { 
            setMediaItem(MediaItem.fromUri(File(stemsDir, "bass.wav").toURI().toString()))
        }
        otherPlayer = ExoPlayer.Builder(context).build().apply { 
            setMediaItem(MediaItem.fromUri(File(stemsDir, "other.wav").toURI().toString()))
        }

        allPlayers.forEach { 
            it.prepare()
            it.volume = 1f
        }
        isReady = true
    }

    fun play() {
        if (!isReady) return
        allPlayers.forEach { it.play() }
    }

    fun pause() {
        if (!isReady) return
        allPlayers.forEach { it.pause() }
    }
    
    fun seekTo(positionMs: Long) {
        // Sync seek to avoid slight drifts
        allPlayers.forEach { it.seekTo(positionMs) }
    }

    val isPlaying: Boolean
        get() = vocalPlayer?.isPlaying == true

    fun setVolumes(vocal: Float, drum: Float, bass: Float, other: Float) {
        vocalPlayer?.volume = vocal
        drumPlayer?.volume = drum
        bassPlayer?.volume = bass
        otherPlayer?.volume = other
    }

    fun release() {
        allPlayers.forEach { it.release() }
        vocalPlayer = null
        drumPlayer = null
        bassPlayer = null
        otherPlayer = null
        isReady = false
    }
}
