package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.SongEntity
import com.example.ui.viewmodel.DiskManViewModel
import coil.compose.AsyncImage

@Composable
fun ListSection(
    songs: List<SongEntity>,
    viewModel: DiskManViewModel
) {
    val currentSong by viewModel.currentSong.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    
    var activeSubTab by remember { mutableStateOf("canciones") } // "canciones", "artistas", "albumes", "playlists"
    var searchQuery by remember { mutableStateOf("") }
    var songToAddToPlaylist by remember { mutableStateOf<SongEntity?>(null) }
    var newPlaylistName by remember { mutableStateOf("") }
    var expandedPlaylistName by remember { mutableStateOf<String?>(null) }
    
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }

    // Dialog to add song to playlist
    if (songToAddToPlaylist != null) {
        val targetSong = songToAddToPlaylist!!
        AlertDialog(
            onDismissRequest = { songToAddToPlaylist = null },
            title = {
                Text(
                    text = "AGREGAR A...",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "\"${targetSong.title}\" de ${targetSong.artist}",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )

                    // Botón para Studio
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF141414)),
                        border = BorderStroke(1.dp, Color(0xFF00AAFF)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.addSongToStudio(targetSong)
                                songToAddToPlaylist = null
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Studio",
                                tint = Color(0xFF00AAFF),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("STUDIO (PROCESAR STEMS)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    
                    HorizontalDivider(color = Color(0xFF333333))
                    Text("PLAYLISTS", color = Color.Gray, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    
                    if (playlists.isEmpty()) {
                        Text(
                            text = "No has creado ninguna playlist todavía.",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 11.sp
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.heightIn(max = 200.dp)
                        ) {
                            items(playlists.keys.toList()) { playlistName ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF141414)),
                                    border = BorderStroke(1.dp, Color(0xFF222222)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.addSongToPlaylist(playlistName, targetSong.id)
                                            songToAddToPlaylist = null
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LibraryMusic,
                                            contentDescription = "Playlist",
                                            tint = Color(0xFFFF5500),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = playlistName,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "CREAR NUEVA PLAYLIST:",
                        color = Color.White.copy(alpha = 0.40f),
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    var directNewPlaylistByRemember by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = directNewPlaylistByRemember,
                        onValueChange = { directNewPlaylistByRemember = it },
                        placeholder = { Text("Nombre de la Playlist", fontSize = 11.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF5500),
                            unfocusedBorderColor = Color(0xFF333333),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.LightGray
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (directNewPlaylistByRemember.isNotBlank()) {
                                viewModel.createPlaylist(directNewPlaylistByRemember)
                                viewModel.addSongToPlaylist(directNewPlaylistByRemember, targetSong.id)
                                songToAddToPlaylist = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5500)),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Crear y Agregar", fontSize = 10.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { songToAddToPlaylist = null }) {
                    Text("CERRAR", color = Color(0xFFFF5500), fontSize = 11.sp)
                }
            },
            containerColor = Color(0xFF0A0A0A),
            tonalElevation = 10.dp
        )
    }

    val studioSongsIds by viewModel.studioSongs.collectAsState()
    val stemProcessing by viewModel.stemProcessingProgress.collectAsState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            Text(
                text = "BIBLIOTECA MUSICAL",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "Tu colección de música, artistas y álbumes.",
                color = Color(0xFF999999),
                fontSize = 9.sp
            )
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Buscar...", color = Color.Gray, fontSize = 10.sp) },
            singleLine = true,
            leadingIcon = {
                Icon(imageVector = Icons.Default.Search, contentDescription = "Buscar", tint = Color.Gray, modifier = Modifier.size(16.dp))
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .height(48.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF333333),
                unfocusedBorderColor = Color(0xFF222222),
                focusedContainerColor = Color(0xFF0A0A0A),
                unfocusedContainerColor = Color(0xFF0A0A0A),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            textStyle = LocalTextStyle.current.copy(fontSize = 11.sp)
        )

        // Subtabs selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .background(Color(0xFF0A0A0A), RoundedCornerShape(10.dp))
                .padding(4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Pair("canciones", "CANCIONES"),
                Pair("artistas", "ARTISTAS"),
                Pair("albumes", "ÁLBUMES"),
                Pair("playlists", "PLAYLISTS"),
                Pair("studio", "STUDIO"),
                Pair("favoritas", "FAVORITOS")
            ).forEach { (tabId, label) ->
                val active = activeSubTab == tabId
                Box(
                    modifier = Modifier
                        .background(if (active) Color(0xFF161616) else Color.Transparent, RoundedCornerShape(7.dp))
                        .border(BorderStroke(1.dp, if (active) Color(0x3F222222) else Color.Transparent), RoundedCornerShape(7.dp))
                        .clickable { 
                            activeSubTab = tabId; 
                            searchQuery = "" 
                            selectedArtist = null
                            selectedAlbum = null
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else Color.Gray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        if (activeSubTab == "canciones") {
            val filteredSongs = if (searchQuery.isBlank()) songs else songs.filter { 
                it.title.contains(searchQuery, ignoreCase = true) || it.artist.contains(searchQuery, ignoreCase = true) 
            }

            if (filteredSongs.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No hay canciones disponibles.", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(filteredSongs) { song ->
                        val isPlayingThis = currentSong?.id == song.id
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isPlayingThis) Color(0xFF141414) else Color(0xFF0A0A0A)),
                            border = BorderStroke(1.dp, if (isPlayingThis) Color(0xFFE040FB) else Color(0xFF1E1E1E)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.setSong(song) }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    if (song.coverArtUrl != null) {
                                        AsyncImage(
                                            model = song.coverArtUrl,
                                            contentDescription = "Cover",
                                            modifier = Modifier.size(36.dp).background(Color.DarkGray, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isPlayingThis) Icons.Default.VolumeUp else Icons.Default.MusicNote,
                                            contentDescription = "Pista",
                                            tint = if (isPlayingThis) Color(0xFFE040FB) else Color.Gray,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(song.title, color = if (isPlayingThis) Color.White else Color(0xFFCCCCCC), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(song.artist, color = Color.Gray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { songToAddToPlaylist = song }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.PlaylistAdd, contentDescription = "Agregar a Playlist", tint = Color(0xFFFF5500), modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(onClick = { viewModel.deleteSong(song) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Quitar", tint = Color(0xFFFF5555), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (activeSubTab == "artistas") {
            if (selectedArtist != null) {
                // Show songs for selected artist
                val artistSongs = songs.filter { it.artist == selectedArtist }
                val filtered = if (searchQuery.isBlank()) artistSongs else artistSongs.filter { it.title.contains(searchQuery, ignoreCase = true) }
                
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedArtist = null }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Canciones de $selectedArtist", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    
                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("No hay canciones disponibles.", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                            items(filtered) { song ->
                                val isPlayingThis = currentSong?.id == song.id
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (isPlayingThis) Color(0xFF1E1E1E) else Color(0xFF0A0A0A)),
                                    border = BorderStroke(1.dp, if (isPlayingThis) Color(0xFF00AAFF) else Color(0xFF1E1E1E)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().clickable { viewModel.setSong(song) }
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (song.coverArtUrl != null) {
                                            AsyncImage(
                                                model = song.coverArtUrl,
                                                contentDescription = "Cover",
                                                modifier = Modifier.size(36.dp).background(Color.DarkGray, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                                            )
                                        } else {
                                            Box(modifier = Modifier.size(36.dp).background(Color(0xFF1A1A1A), RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.MusicNote, contentDescription = "Music", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(song.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(song.artist, color = Color.Gray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { songToAddToPlaylist = song }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.PlaylistAdd, contentDescription = "Add to Playlist", tint = Color.Gray, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val artists = songs.map { it.artist }.distinct().sorted()
                val filtered = if (searchQuery.isBlank()) artists else artists.filter { it.contains(searchQuery, ignoreCase = true) }
                
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("No hay artistas disponibles.", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                        items(filtered) { artist ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0A0A)),
                                border = BorderStroke(1.dp, Color(0xFF1E1E1E)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().clickable { selectedArtist = artist; searchQuery = "" }
                            ) {
                                val artistSongs = songs.filter { it.artist == artist }
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, contentDescription = "Artist", tint = Color(0xFFFFD700), modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(artist, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("${artistSongs.size} canciones", color = Color.Gray, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (activeSubTab == "albumes") {
            if (selectedAlbum != null) {
                val albumSongs = songs.filter { it.album == selectedAlbum }
                val filtered = if (searchQuery.isBlank()) albumSongs else albumSongs.filter { it.title.contains(searchQuery, ignoreCase = true) }
                
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedAlbum = null }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Canciones de $selectedAlbum", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    
                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("No hay canciones disponibles.", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                            items(filtered) { song ->
                                val isPlayingThis = currentSong?.id == song.id
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = if (isPlayingThis) Color(0xFF1E1E1E) else Color(0xFF0A0A0A)),
                                    border = BorderStroke(1.dp, if (isPlayingThis) Color(0xFF00AAFF) else Color(0xFF1E1E1E)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().clickable { viewModel.setSong(song) }
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (song.coverArtUrl != null) {
                                            AsyncImage(
                                                model = song.coverArtUrl,
                                                contentDescription = "Cover",
                                                modifier = Modifier.size(36.dp).background(Color.DarkGray, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                                            )
                                        } else {
                                            Box(modifier = Modifier.size(36.dp).background(Color(0xFF1A1A1A), RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.MusicNote, contentDescription = "Music", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(song.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(song.artist, color = Color.Gray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { songToAddToPlaylist = song }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.PlaylistAdd, contentDescription = "Add to Playlist", tint = Color.Gray, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val albums = songs.map { it.album }.distinct().sorted()
                val filtered = if (searchQuery.isBlank()) albums else albums.filter { it.contains(searchQuery, ignoreCase = true) }
                
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("No hay álbumes disponibles.", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                        items(filtered) { album ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0A0A)),
                                border = BorderStroke(1.dp, Color(0xFF1E1E1E)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().clickable { selectedAlbum = album; searchQuery = "" }
                            ) {
                                val albumSongs = songs.filter { it.album == album }
                                val cover = albumSongs.firstOrNull { it.coverArtUrl != null }?.coverArtUrl
    
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (cover != null) {
                                        AsyncImage(
                                            model = cover,
                                            contentDescription = "Album Cover",
                                            modifier = Modifier.size(32.dp).background(Color.DarkGray, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                                        )
                                    } else {
                                        Icon(Icons.Default.Album, contentDescription = "Album", tint = Color(0xFF00AAFF), modifier = Modifier.size(32.dp))
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(album, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("${albumSongs.size} canciones", color = Color.Gray, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (activeSubTab == "studio") {
            // STUDIO TAB VIEW
            val studioSongsEntities = songs.filter { studioSongsIds.contains(it.id) }
            val filtered = if (searchQuery.isBlank()) studioSongsEntities else studioSongsEntities.filter { 
                it.title.contains(searchQuery, ignoreCase = true) || it.artist.contains(searchQuery, ignoreCase = true) 
            }
            
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No has agregado pistas al entorno de Studio.", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(filtered) { song ->
                        val isPlayingThis = currentSong?.id == song.id
                        val isProcessing = stemProcessing.containsKey(song.id)
                        val processingProgress = stemProcessing[song.id] ?: 0f
                        
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isPlayingThis) Color(0xFF1E1E1E) else Color(0xFF0A0A0A)),
                            border = BorderStroke(1.dp, if (isPlayingThis) Color(0xFF00AAFF) else Color(0xFF1E1E1E)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setStudioSong(song) }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (song.coverArtUrl != null) {
                                    AsyncImage(
                                        model = song.coverArtUrl,
                                        contentDescription = "Cover",
                                        modifier = Modifier.size(36.dp).background(Color.DarkGray, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.size(36.dp).background(Color(0xFF1A1A1A), RoundedCornerShape(4.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.GraphicEq, contentDescription = "Studio Track", tint = Color(0xFF00AAFF))
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(song.title, color = if (isPlayingThis) Color.White else Color(0xFFCCCCCC), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(song.artist, color = Color.Gray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                
                                // STEM indicators
                                if (isProcessing) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(48.dp)) {
                                        CircularProgressIndicator(
                                            progress = { processingProgress },
                                            modifier = Modifier.size(16.dp),
                                            color = Color(0xFF00AAFF),
                                            trackColor = Color(0xFF222222),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("${(processingProgress * 100).toInt()}%", color = Color(0xFF00AAFF), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                                    }
                                } else {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "STEM Ready", tint = Color(0xFF00AAFF), modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(onClick = { viewModel.removeSongFromStudio(song) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Quitar", tint = Color(0xFFFF5555), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (activeSubTab == "favoritas") {
            // FAVORITES TAB VIEW
            val favoriteSongs = songs.filter { it.isFavorite }
            val filtered = if (searchQuery.isBlank()) favoriteSongs else favoriteSongs.filter { 
                it.title.contains(searchQuery, ignoreCase = true) || it.artist.contains(searchQuery, ignoreCase = true) 
            }
            
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No hay canciones favoritas.", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(filtered) { song ->
                        val isPlayingThis = currentSong?.id == song.id
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isPlayingThis) Color(0xFF141414) else Color(0xFF0A0A0A)),
                            border = BorderStroke(1.dp, if (isPlayingThis) Color(0xFFE040FB) else Color(0xFF1E1E1E)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.setSong(song) }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    if (song.coverArtUrl != null) {
                                        AsyncImage(
                                            model = song.coverArtUrl,
                                            contentDescription = "Cover",
                                            modifier = Modifier.size(36.dp).background(Color.DarkGray, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.size(36.dp).background(Color(0xFF1A1A1A), RoundedCornerShape(4.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.MusicNote, contentDescription = "Track", tint = Color.Gray)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(song.title, color = if (isPlayingThis) Color.White else Color(0xFFCCCCCC), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(song.artist, color = Color.Gray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Favorite, contentDescription = "Favorito", tint = Color(0xFFFF5500), modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(
                                        onClick = { songToAddToPlaylist = song },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlaylistAdd,
                                            contentDescription = "Agregar a Playlist",
                                            tint = Color(0xFFFF5500),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // PLAYLISTS TAB VIEW
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // New playlist creation input row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = { Text("CREAR NUEVA PLAYLIST...", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color.Gray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF5500),
                            unfocusedBorderColor = Color(0xFF222222),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.LightGray
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (newPlaylistName.isNotBlank()) {
                                viewModel.createPlaylist(newPlaylistName)
                                newPlaylistName = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(0xFFFF5500), RoundedCornerShape(8.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Crear",
                            tint = Color.White
                        )
                    }
                }

                if (playlists.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No has creado ninguna Playlist.",
                            color = Color.Gray,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(playlists.keys.toList()) { playlistName ->
                            val playlistSongIds = playlists[playlistName] ?: emptyList()
                            val isOpen = expandedPlaylistName == playlistName
                            
                            val filteredPlaylistSongs = if (searchQuery.isBlank()) playlistSongIds else {
                                playlistSongIds.filter { id -> 
                                    val sg = songs.find { s -> s.id == id }
                                    sg != null && (sg.title.contains(searchQuery, ignoreCase = true) || sg.artist.contains(searchQuery, ignoreCase = true))
                                }
                            }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0A0A)),
                                border = BorderStroke(1.dp, if (isOpen) Color(0xFFFF5500).copy(alpha = 0.5f) else Color(0xFF1A1A1A)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedPlaylistName = if (isOpen) null else playlistName
                                    }
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    // Playlist Header Row
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.LibraryMusic,
                                                contentDescription = "Playlist",
                                                tint = if (isOpen) Color(0xFFFF5500) else Color.Gray,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = playlistName,
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${playlistSongIds.size} pistas",
                                                    color = Color.Gray,
                                                    fontSize = 8.sp,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        }
                                        
                                        IconButton(
                                            onClick = { viewModel.deletePlaylist(playlistName) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = Color.Gray, modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    // Expandable Content
                                    if (isOpen) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF050505))
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            if (filteredPlaylistSongs.isEmpty()) {
                                                Text("La playlist está vacía o ningún resultado coincide.", color = Color.Gray, fontSize = 9.sp, modifier = Modifier.padding(vertical = 10.dp))
                                            } else {
                                                filteredPlaylistSongs.forEachIndexed { idx, songId ->
                                                    val psong = songs.find { it.id == songId }
                                                    if (psong != null) {
                                                        val isPlay = currentSong?.id == psong.id
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .clickable { viewModel.setSong(psong) }
                                                                .padding(vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                                Text("${idx + 1}.", color = Color.Gray, fontSize = 10.sp, modifier = Modifier.width(20.dp))
                                                                Column {
                                                                    Text(psong.title, color = if (isPlay) Color.White else Color.LightGray, fontSize = 11.sp)
                                                                    Text(psong.artist, color = Color.Gray, fontSize = 9.sp)
                                                                }
                                                            }
                                                            IconButton(
                                                                onClick = { viewModel.removeSongFromPlaylist(playlistName, songId) },
                                                                modifier = Modifier.size(24.dp)
                                                            ) {
                                                                Icon(Icons.Default.Close, contentDescription = "Remover", tint = Color.Gray, modifier = Modifier.size(14.dp))
                                                            }
                                                        }
                                                        if (idx < filteredPlaylistSongs.size - 1) {
                                                            HorizontalDivider(color = Color(0xFF161616), thickness = 1.dp)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
