with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'r') as f:
    content = f.read()

import re

# Insert into init
init_pattern = r'repository\.checkAndPreseedDatabase\(\)\n\n            // Collecting songs\n            repository\.allSongs\.collectLatest \{ songList ->\n                _songs\.value = songList\n                if \(_currentSong\.value == null && songList\.isNotEmpty\(\)\) \{\n                    setSong\(songList\.first\(\)\)\n                \}\n            \}'

new_init = '''repository.checkAndPreseedDatabase()

            // Play welcome sound (Braun Minimal style)
            synthEngine.isPlaying = true
            synthEngine.isDeckAPlaying = true
            synthEngine.isSynthSoundEnabled = true
            delay(3000)
            synthEngine.isDeckAPlaying = false
            synthEngine.isPlaying = false

            val lastSongId = sharedPrefs.getString("last_song_id", null)
            val lastProgress = sharedPrefs.getFloat("last_song_progress", 0f)

            // Collecting songs
            repository.allSongs.collectLatest { songList ->
                _songs.value = songList
                if (_currentSong.value == null && songList.isNotEmpty()) {
                    val targetSong = songList.find { it.id == lastSongId } ?: songList.first()
                    setSong(targetSong)
                    if (targetSong.id == lastSongId && lastProgress > 0f) {
                        delay(500) // Wait for MediaPlayer to prepare
                        seek(lastProgress)
                        if (_isPlaying.value) {
                            togglePlay() // start paused
                        }
                    }
                }
            }'''

if init_pattern in content:
    content = content.replace(init_pattern, new_init)
else:
    print("Init pattern not found")

# Insert into ticker loop
ticker_pattern = r'if \(_isPlaying\.value && !isScratching && !synthEngine\.isBrakingA\) \{'

new_ticker = '''if (tickCount % 10 == 0) {
                    _currentSong.value?.let { current ->
                        sharedPrefs.edit()
                            .putString("last_song_id", current.id)
                            .putFloat("last_song_progress", _progress.value)
                            .apply()
                    }
                }

                if (_isPlaying.value && !isScratching && !synthEngine.isBrakingA) {'''

if ticker_pattern in content:
    content = content.replace(ticker_pattern, new_ticker)
else:
    print("Ticker pattern not found")

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'w') as f:
    f.write(content)
