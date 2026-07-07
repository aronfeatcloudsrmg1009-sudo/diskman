import re

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'r') as f:
    content = f.read()

old_fetch = """    private fun fetchMissingCoverArts(songsList: List<SongEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            for (song in songsList) {
                if (song.coverArtUrl == null) {
                    try {
                        val query = java.net.URLEncoder.encode("${song.artist} ${song.album}", "UTF-8")
                        // Using MusicBrainz with coverartarchive involves multiple steps which can fail/ratelimit.
                        // iTunes Search API is robust, fast, and does exactly what's needed for metadata cover linking natively.
                        val url = java.net.URL("https://itunes.apple.com/search?term=$query&entity=album&limit=1")
                        val connection = url.openConnection() as java.net.HttpURLConnection
                        connection.requestMethod = "GET"
                        connection.connectTimeout = 3000
                        connection.readTimeout = 3000
                        
                        val stream = connection.inputStream.bufferedReader().use { it.readText() }
                        val json = org.json.JSONObject(stream)
                        val results = json.getJSONArray("results")
                        if (results.length() > 0) {
                            val albumData = results.getJSONObject(0)
                            val artworkUrl = albumData.optString("artworkUrl100").replace("100x100bb", "600x600bb")
                            if (artworkUrl.isNotEmpty()) {
                                repository.updateSong(song.copy(coverArtUrl = artworkUrl))
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    kotlinx.coroutines.delay(200) // gentle delay to avoid HTTP limits
                }
            }
        }
    }"""

new_fetch = """    private fun fetchMissingCoverArts(songsList: List<SongEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            for (song in songsList) {
                if (song.coverArtUrl == null) {
                    var artworkUrl = ""
                    try {
                        // 1. iTunes Album Search
                        val albumQuery = java.net.URLEncoder.encode("${song.artist} ${song.album}", "UTF-8")
                        var url = java.net.URL("https://itunes.apple.com/search?term=$albumQuery&entity=album&limit=1")
                        var connection = url.openConnection() as java.net.HttpURLConnection
                        connection.requestMethod = "GET"
                        connection.connectTimeout = 3000
                        connection.readTimeout = 3000
                        
                        if (connection.responseCode == 200) {
                            val stream = connection.inputStream.bufferedReader().use { it.readText() }
                            val json = org.json.JSONObject(stream)
                            val results = json.getJSONArray("results")
                            if (results.length() > 0) {
                                val albumData = results.getJSONObject(0)
                                artworkUrl = albumData.optString("artworkUrl100").replace("100x100bb", "600x600bb")
                            }
                        }
                        
                        // 2. iTunes Song Search
                        if (artworkUrl.isEmpty()) {
                            val songQuery = java.net.URLEncoder.encode("${song.artist} ${song.title}", "UTF-8")
                            url = java.net.URL("https://itunes.apple.com/search?term=$songQuery&entity=song&limit=1")
                            connection = url.openConnection() as java.net.HttpURLConnection
                            connection.requestMethod = "GET"
                            connection.connectTimeout = 3000
                            connection.readTimeout = 3000
                            
                            if (connection.responseCode == 200) {
                                val stream = connection.inputStream.bufferedReader().use { it.readText() }
                                val json = org.json.JSONObject(stream)
                                val results = json.getJSONArray("results")
                                if (results.length() > 0) {
                                    val songData = results.getJSONObject(0)
                                    artworkUrl = songData.optString("artworkUrl100").replace("100x100bb", "600x600bb")
                                }
                            }
                        }
                        
                        // 3. Deezer API Search
                        if (artworkUrl.isEmpty()) {
                            val deezerQuery = java.net.URLEncoder.encode("${song.artist} ${song.album}", "UTF-8")
                            url = java.net.URL("https://api.deezer.com/search/album?q=$deezerQuery&limit=1")
                            connection = url.openConnection() as java.net.HttpURLConnection
                            connection.requestMethod = "GET"
                            connection.connectTimeout = 3000
                            connection.readTimeout = 3000
                            
                            if (connection.responseCode == 200) {
                                val stream = connection.inputStream.bufferedReader().use { it.readText() }
                                val json = org.json.JSONObject(stream)
                                val data = json.optJSONArray("data")
                                if (data != null && data.length() > 0) {
                                    val albumData = data.getJSONObject(0)
                                    artworkUrl = albumData.optString("cover_xl")
                                }
                            }
                        }

                        // 4. Fallback generative AI cover
                        if (artworkUrl.isEmpty()) {
                            val prompt = "music album cover art, ${song.emotion} mood, ${song.artist} ${song.album}, aesthetic, no text"
                            val encodedPrompt = java.net.URLEncoder.encode(prompt, "UTF-8")
                            val seed = Math.abs((song.album.hashCode() + song.artist.hashCode()) % 1000000)
                            artworkUrl = "https://image.pollinations.ai/prompt/$encodedPrompt?width=600&height=600&nologo=true&seed=$seed"
                        }
                        
                        if (artworkUrl.isNotEmpty()) {
                            repository.updateSong(song.copy(coverArtUrl = artworkUrl))
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        // Final fallback in case of connection exceptions
                        if (artworkUrl.isEmpty()) {
                            val prompt = "music album cover art, ${song.emotion} mood, ${song.artist} ${song.album}, aesthetic"
                            val encodedPrompt = java.net.URLEncoder.encode(prompt, "UTF-8")
                            val seed = Math.abs((song.album.hashCode() + song.artist.hashCode()) % 1000000)
                            val fallbackUrl = "https://image.pollinations.ai/prompt/$encodedPrompt?width=600&height=600&nologo=true&seed=$seed"
                            repository.updateSong(song.copy(coverArtUrl = fallbackUrl))
                        }
                    }
                    kotlinx.coroutines.delay(200) // gentle delay to avoid HTTP limits
                }
            }
        }
    }"""

if old_fetch in content:
    content = content.replace(old_fetch, new_fetch)
    print("Replaced successfully")
else:
    print("Could not find block")

with open('app/src/main/java/com/example/ui/viewmodel/DiskManViewModel.kt', 'w') as f:
    f.write(content)

