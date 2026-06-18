package com.example.audio.stem_cache

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Manages caching of separated stems.
 * Calculates a SHA-256 hash of the original audio file and saves the 4 stems
 * to [cacheDir]/stems/[hash]/. If the hash already exists, bypasses the ONNX
 * inference entirely.
 */
class StemCacheManager(private val context: Context) {

    private val stemCacheDir: File by lazy {
        File(context.getExternalFilesDir(null), "stems").apply {
            if (!exists()) mkdirs()
        }
    }

    /**
     * Computes the SHA-256 hash of a file efficiently using a buffer.
     */
    private suspend fun getFileHash(audioFile: File): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        var read: Int
        FileInputStream(audioFile).use { fis ->
            while (fis.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        val bytes = digest.digest()
        bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Checks if all 4 stems exist in the cache for the given original audio file.
     * Returns the parent directory containing the stems if they exist, or null.
     */
    suspend fun getCachedStems(audioFile: File): File? = withContext(Dispatchers.IO) {
        val hash = getFileHash(audioFile)
        val targetDir = File(stemCacheDir, hash)
        
        if (!targetDir.exists() || !targetDir.isDirectory) return@withContext null

        val requiredFiles = listOf("vocals.wav", "drums.wav", "bass.wav", "other.wav")
        val allExist = requiredFiles.all { File(targetDir, it).exists() }
        
        if (allExist) targetDir else null
    }

    /**
     * Creates and returns a new directory for storing stems based on the audio file's hash.
     */
    suspend fun createCacheDir(audioFile: File): File = withContext(Dispatchers.IO) {
        val hash = getFileHash(audioFile)
        File(stemCacheDir, hash).apply {
            if (!exists()) mkdirs()
        }
    }
}
