with open('app/src/main/java/com/example/data/SongRepository.kt', 'r') as f:
    content = f.read()

import re

old_insert = """    suspend fun insertSongs(songs: List<SongEntity>) = withContext(Dispatchers.IO) {
        songDao.insertSongs(songs)
    }"""

new_insert = """    suspend fun insertSongs(songs: List<SongEntity>) = withContext(Dispatchers.IO) {
        val existingSongs = songDao.getAllSongs().first().map { it.id }.toSet()
        val newSongs = songs.filter { it.id !in existingSongs }
        if (newSongs.isNotEmpty()) {
            songDao.insertSongs(newSongs)
        }
    }"""

content = content.replace(old_insert, new_insert)

with open('app/src/main/java/com/example/data/SongRepository.kt', 'w') as f:
    f.write(content)

