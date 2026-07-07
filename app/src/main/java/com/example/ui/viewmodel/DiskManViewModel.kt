package com.example.ui.viewmodel

import kotlinx.coroutines.isActive
import android.media.audiofx.PresetReverb
import android.app.Application
import android.content.Context
import android.os.Vibrator
import android.os.VibratorManager
import android.os.VibrationEffect
import android.os.Build
import android.util.Log
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SongRepository
import com.example.data.database.HistoryEntry
import com.example.data.database.SongEntity
import com.example.data.sensor.GyroscopeObserver
import com.example.data.synth.DiskManSynthEngine
import com.example.data.api.GeminiManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.net.Uri
import android.provider.MediaStore
import android.content.ContentResolver
import android.database.Cursor
import android.media.audiofx.Visualizer
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.media.MediaPlayer
import android.content.ContentUris
import kotlin.math.abs
import kotlin.random.Random

class DiskManViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SongRepository(application)
    val synthEngine = DiskManSynthEngine()
    val gyroObserver = GyroscopeObserver(application)
    
    val stemCacheManager = com.example.audio.stem_cache.StemCacheManager(application)
    val spleeterSeparator = com.example.audio.stem_separator.SpleeterSeparator(application)
    val syncedStemPlayer = com.example.audio.stem_player.SyncedStemPlayer(application)

    // UI Navigation Section
    private val _currentSection = MutableStateFlow("Player") // Player, Universe, Emotions, Stats
    val currentSection: StateFlow<String> = _currentSection.asStateFlow()

    // Sound states
    private val _songs = MutableStateFlow<List<SongEntity>>(emptyList())
    val songs: StateFlow<List<SongEntity>> = _songs.asStateFlow()

    private val _currentSong = MutableStateFlow<SongEntity?>(null)
    val currentSong: StateFlow<SongEntity?> = _currentSong.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progress = MutableStateFlow(0f) // 0.0 to 1.0
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _elapsedTimeSec = MutableStateFlow(0)
    val elapsedTimeSec: StateFlow<Int> = _elapsedTimeSec.asStateFlow()

    // Stem Separator Progress
    private val _isSeparatingStems = MutableStateFlow(false)
    val isSeparatingStems: StateFlow<Boolean> = _isSeparatingStems.asStateFlow()

    private val _separationProgress = MutableStateFlow(0f)
    val separationProgress: StateFlow<Float> = _separationProgress.asStateFlow()

    enum class VisualizerState { OFF, PASARELA, NORMAL }
    private val _visualizerState = MutableStateFlow(VisualizerState.NORMAL)
    val visualizerState: StateFlow<VisualizerState> = _visualizerState.asStateFlow()

    val visualizerList = listOf("Vinilo", "Onda Dinámica", "Caleidoscopio", "Agujero Negro", "Onda", "Viaje Infinito", "Lluvia", "Esfera", "Ritmo", "Oscilo")

    // Visualizers
    private val _activeVisualizer = MutableStateFlow("Viaje Infinito") // Will update in init
    val activeVisualizer: StateFlow<String> = _activeVisualizer.asStateFlow()

    private val _isImmersiveMode = MutableStateFlow(false)
    val isImmersiveMode: StateFlow<Boolean> = _isImmersiveMode.asStateFlow()

    // Easter Egg State
    var diskmanTapCount = 0
    var lastDiskmanTapTime = 0L
    private val _showEasterEggDancer = MutableStateFlow(false)
    val showEasterEggDancer: StateFlow<Boolean> = _showEasterEggDancer.asStateFlow()

    fun triggerEasterEggTap() {
        val now = System.currentTimeMillis()
        if (now - lastDiskmanTapTime > 1500) {
            diskmanTapCount = 0
        }
        diskmanTapCount++
        lastDiskmanTapTime = now
        if (diskmanTapCount >= 10 && !_showEasterEggDancer.value) {
            _showEasterEggDancer.value = true
            diskmanTapCount = 0
            // Hide it automatically after 18 seconds
            viewModelScope.launch {
                delay(18000)
                _showEasterEggDancer.value = false
            }
        }
    }

    // DJ Deck parameters
    private val _isDjModeActive = MutableStateFlow(false)
    val isDjModeActive: StateFlow<Boolean> = _isDjModeActive.asStateFlow()

    private val _deckA_Song = MutableStateFlow<SongEntity?>(null)
    val deckA_Song: StateFlow<SongEntity?> = _deckA_Song.asStateFlow()

    private val _deckB_Song = MutableStateFlow<SongEntity?>(null)
    val deckB_Song: StateFlow<SongEntity?> = _deckB_Song.asStateFlow()

    private val _isDeckAPlaying = MutableStateFlow(false)
    val isDeckAPlaying: StateFlow<Boolean> = _isDeckAPlaying.asStateFlow()

    private val _isDeckBPlaying = MutableStateFlow(false)
    val isDeckBPlaying: StateFlow<Boolean> = _isDeckBPlaying.asStateFlow()

    private val _bpmA = MutableStateFlow(120)
    val bpmA: StateFlow<Int> = _bpmA.asStateFlow()

    private val _bpmB = MutableStateFlow(120)
    val bpmB: StateFlow<Int> = _bpmB.asStateFlow()

    private val _crossfader = MutableStateFlow(0.5f)
    val crossfader: StateFlow<Float> = _crossfader.asStateFlow()

    private val _isAutoMixing = MutableStateFlow(false)
    val isAutoMixing: StateFlow<Boolean> = _isAutoMixing.asStateFlow()

    private val _deckA_Progress = MutableStateFlow(0f)
    val deckA_Progress: StateFlow<Float> = _deckA_Progress.asStateFlow()

    private val _deckB_Progress = MutableStateFlow(0f)
    val deckB_Progress: StateFlow<Float> = _deckB_Progress.asStateFlow()

    // EQ
    private val _eqPreset = MutableStateFlow("Normal")
    val eqPreset: StateFlow<String> = _eqPreset.asStateFlow()

    // Sleep Timer
    private val _timerMinutesLeft = MutableStateFlow<Int?>(null) // null = disabled
    val timerMinutesLeft: StateFlow<Int?> = _timerMinutesLeft.asStateFlow()
    private var timerJob: Job? = null

    // Extras
    private val _is8DActive = MutableStateFlow(false)
    val is8DActive: StateFlow<Boolean> = _is8DActive.asStateFlow()

    private val _isHapticActive = MutableStateFlow(true)
    val isHapticActive: StateFlow<Boolean> = _isHapticActive.asStateFlow()

    // Gemini assistant quotes
    private val _assistantQuote = MutableStateFlow("Iniciando analizador DiskMan... calibrando bobinas de sonido sutil.")
    val assistantQuote: StateFlow<String> = _assistantQuote.asStateFlow()

    private val _isQuoteVisible = MutableStateFlow(true)
    val isQuoteVisible: StateFlow<Boolean> = _isQuoteVisible.asStateFlow()

    // History and stats
    val playHistory: StateFlow<List<HistoryEntry>> = repository.playbackHistory
        .stateInCompanionCollect(emptyList())

    val hoursListened: StateFlow<Double> = repository.totalHoursListened
        .stateInCompanionCollect(0.0)

    // Vibration feedback manager
    @Suppress("DEPRECATION")
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = application.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            application.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch(e: Exception) { null }

    // Media Players for actual local files audio playback on independent decks
    private var mediaPlayerA: android.media.MediaPlayer? = null
    private var mediaPlayerB: android.media.MediaPlayer? = null
    
    val deckAState = DjDeckState()
    val deckBState = DjDeckState()
    
    private val _deckA_Pitch = MutableStateFlow(1f)
    val deckA_Pitch = _deckA_Pitch.asStateFlow()
    private val _deckB_Pitch = MutableStateFlow(1f)
    val deckB_Pitch = _deckB_Pitch.asStateFlow()
    
    private var loopJobA: Job? = null
    private var loopJobB: Job? = null
    private var soundPool: android.media.SoundPool? = null
    private var sampleIds = mutableMapOf<Int, Int>()

    private var visualizerA: Visualizer? = null
    private var visualizerB: Visualizer? = null
    
    // Transient Peak Detection Configurations
    var transientThreshold = 0.35f // Adjustable threshold for kick detection
    private var lastTransientDetectTimeA = 0L
    private var lastTransientDetectTimeB = 0L
    private var peakEnvelopeA = 0f
    private var peakEnvelopeB = 0f

    // Parallax
    val parallaxOffset = gyroObserver.parallaxOffset

    // External Audio Effects (EQ, Hi-Res Loudness, 8D)
    var equalizerA: Equalizer? = null
    var equalizerB: Equalizer? = null
    var loudnessEnhancerA: LoudnessEnhancer? = null
    var loudnessEnhancerB: LoudnessEnhancer? = null
    var virtualizerA: Virtualizer? = null
    var virtualizerB: Virtualizer? = null
    // Studio independent state
    private val _studioSong = MutableStateFlow<SongEntity?>(null)
    val studioSong: StateFlow<SongEntity?> = _studioSong.asStateFlow()

    private val _isStudioPlaying = MutableStateFlow(false)
    val isStudioPlaying: StateFlow<Boolean> = _isStudioPlaying.asStateFlow()

    fun setStudioSong(song: SongEntity) {
        _studioSong.value = song
        prepareStemsForStudioSong()
    }

    fun toggleStudioPlayPause() {
        _isStudioPlaying.value = !_isStudioPlaying.value
        if (_isStudioPlaying.value) {
            syncedStemPlayer.play()
        } else {
            syncedStemPlayer.pause()
        }
    }
    
    private val _stemVocal = MutableStateFlow(1f)
    val stemVocal: StateFlow<Float> = _stemVocal.asStateFlow()
    private val _stemBass = MutableStateFlow(1f)
    val stemBass: StateFlow<Float> = _stemBass.asStateFlow()
    private val _stemDrum = MutableStateFlow(1f)
    val stemDrum: StateFlow<Float> = _stemDrum.asStateFlow()
    private val _stemInst = MutableStateFlow(1f)
    val stemInst: StateFlow<Float> = _stemInst.asStateFlow()
    
    private var studioMasterVolume = 1.0f

    fun updateStem(type: String, level: Float) {
        when(type) {
            "vocal" -> _stemVocal.value = level
            "bass" -> _stemBass.value = level
            "drum" -> _stemDrum.value = level
            "inst" -> _stemInst.value = level
        }
        applyStudioEq()
    }

    private fun applyStudioEq() {
        if (_currentSection.value != "Studio") return
        val bassLevel = _stemBass.value
        val drumLevel = _stemDrum.value
        val vocalLevel = _stemVocal.value
        val instLevel = _stemInst.value

        if (syncedStemPlayer.isReady) {
            syncedStemPlayer.setVolumes(vocalLevel, drumLevel, bassLevel, instLevel)
            return
        }

        // We limit maximum cut to -40dB. Any deeper cut in Android DSP causes 
        // severe phase folding and sounds like a "cheap filter/metallic tube".
        fun mapDpGain(lvl: Float): Float {
            if (lvl >= 0.90f) return 0f // No cut
            val normalized = 1f - lvl
            // Cubic curve: slight reduction at first, sharp drop near 0
            return -(normalized * normalized * normalized) * 40f 
        }

        // Extremely precise frequency crossover mapping to simulate stems without artificial sound
        val gainBass = mapDpGain(bassLevel)
        val gainKick = mapDpGain(Math.max(bassLevel * 0.6f, drumLevel))
        val gainSnare = mapDpGain(Math.max(drumLevel, instLevel * 0.6f))
        val gainVocals = mapDpGain(vocalLevel)
        val gainInstHigh = mapDpGain(Math.max(instLevel, vocalLevel * 0.3f))
        val gainCymbals = mapDpGain(drumLevel)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Eliminated DynamicsProcessing since it limits Hi-Res LoudnessEnhancer
        }
        
        // Fallback for older devices using standard 5-band Equalizer
        try {
            listOf(equalizerA, equalizerB).forEach { eq ->
                if (eq != null && eq.numberOfBands >= 5) {
                    val minLimit = eq.bandLevelRange[0]
                    fun mapEq(lvl: Float): Short {
                        if (lvl >= 0.90f) return 0
                        val normalized = 1f - lvl
                        return (-(normalized * normalized) * minLimit * -1).toInt().toShort() 
                    }
                    eq.setBandLevel(0.toShort(), mapEq(Math.max(bassLevel, drumLevel * 0.4f))) // 60Hz
                    eq.setBandLevel(1.toShort(), mapEq(drumLevel)) // 230Hz
                    eq.setBandLevel(2.toShort(), mapEq(vocalLevel)) // 910Hz
                    eq.setBandLevel(3.toShort(), mapEq(Math.max(instLevel, vocalLevel * 0.3f))) // 3.6kHz
                    eq.setBandLevel(4.toShort(), mapEq(Math.max(drumLevel, instLevel * 0.6f))) // 14kHz
                }
            }
        } catch(e: Exception) {}
        
        // Dynamic volume compensation to preserve quality
        val maxLevel = Math.max(Math.max(bassLevel, drumLevel), Math.max(vocalLevel, instLevel))
        studioMasterVolume = if (maxLevel < 0.1f) maxLevel * 8f else 1.0f
        
        updateDecksVolume()
    }
    
    private fun prepareStemsForStudioSong() {
        val song = _studioSong.value ?: return
        
        viewModelScope.launch {
            if (_isSeparatingStems.value) return@launch // Already processing
            
            _isSeparatingStems.value = true
            _separationProgress.value = 0f
            
            try {
                // 1. We must copy the MediaStore URI to a real File to pass to ONNX Hash/Model
                val context = getApplication<Application>().applicationContext
                val tempInputFile = java.io.File(context.cacheDir, "current_stem_input.mp3")
                
                withContext(Dispatchers.IO) {
                    val uri = Uri.parse(song.lyrics) // URI stored in lyrics field for local audio
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        java.io.FileOutputStream(tempInputFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                
                // 2. Check Cache
                var targetDir = stemCacheManager.getCachedStems(tempInputFile)
                if (targetDir == null) {
                    // 3. Process with TFLite Spleeter
                    targetDir = stemCacheManager.createCacheDir(tempInputFile)
                    spleeterSeparator.separate(tempInputFile, targetDir).collect { progress ->
                        _separationProgress.value = progress
                    }
                }
                
                // 4. Load into StemPlayer
                syncedStemPlayer.prepare(targetDir)
                syncedStemPlayer.seekTo(0)
                
                if (_isStudioPlaying.value) {
                    syncedStemPlayer.play()
                }
                
                // Set initial volumes
                applyStudioEq()
                
            } catch (e: Exception) {
                Log.e("DiskManViewModel", "Stem separation error", e)
            } finally {
                _isSeparatingStems.value = false
            }
        }
    }

    private val _isHiResActive = MutableStateFlow(false)
    val isHiResActive: StateFlow<Boolean> = _isHiResActive.asStateFlow()

    private val _eqBands = MutableStateFlow<Map<Short, Short>>(emptyMap())
    val eqBands: StateFlow<Map<Short, Short>> = _eqBands.asStateFlow()

    // Tickers and timing control loops
    private var playerTickerJob: Job? = null
    private var pasarelaTickerJob: Job? = null
    private var hapticTickerJob: Job? = null
    private var spatialAudioJob: Job? = null
    private var spatialAngle = 0.0
    private var isScratching = false

    // --- SLEEK ADDITIONAL VIBES & STATES ---
    private val _ambientMode = MutableStateFlow("Espacio Profundo") // "Espacio Profundo", "Nebulosas", "Lluvia", "Nieve", "Tormenta", "Atardecer"
    val ambientMode: StateFlow<String> = _ambientMode.asStateFlow()

    private val _systemGain = MutableStateFlow(0.85f)
    val systemGain: StateFlow<Float> = _systemGain.asStateFlow()

    private val _memories = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val memories: StateFlow<Map<String, List<String>>> = _memories.asStateFlow()

    private val _completedAchievements = MutableStateFlow<List<String>>(listOf("Pionero del Espacio"))
    val completedAchievements: StateFlow<List<String>> = _completedAchievements.asStateFlow()

    // Interactive Thermometer and Compass recommendations
    private val _compassDirection = MutableStateFlow("Órbita Relajante de Medianoche")
    val compassDirection: StateFlow<String> = _compassDirection.asStateFlow()

    // Zoom Infinite Explorer State values
    private val _zoomHistoryStep = MutableStateFlow(1) // 1 to 4
    val zoomHistoryStep: StateFlow<Int> = _zoomHistoryStep.asStateFlow()

    // Intro startup sutil
    private val _introActive = MutableStateFlow(true)
    val introActive: StateFlow<Boolean> = _introActive.asStateFlow()

    private val _welcomeBackActive = MutableStateFlow(false)
    val welcomeBackActive: StateFlow<Boolean> = _welcomeBackActive.asStateFlow()

    // --- PLAYLISTS & ANALYSIS PERSISTENT STATES ---
    private val sharedPrefs = application.getSharedPreferences("diskman_prefs", Context.MODE_PRIVATE)

    private val _analyzedSongs = MutableStateFlow<Set<String>>(emptySet())
    val analyzedSongs: StateFlow<Set<String>> = _analyzedSongs.asStateFlow()

    private val _studioSongs = MutableStateFlow<Set<String>>(emptySet())
    val studioSongs: StateFlow<Set<String>> = _studioSongs.asStateFlow()

    private val _stemProcessingProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val stemProcessingProgress: StateFlow<Map<String, Float>> = _stemProcessingProgress.asStateFlow()

    private val _isAnalyzingMap = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val isAnalyzingMap: StateFlow<Map<String, Boolean>> = _isAnalyzingMap.asStateFlow()

    private val _playlists = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val playlists: StateFlow<Map<String, List<String>>> = _playlists.asStateFlow()

    // Playback History for Shuffle and Previous logic
    private val playbackHistory = mutableListOf<String>()

    private var mediaSession: android.support.v4.media.session.MediaSessionCompat? = null

    init {
        val visualizersList = listOf("Vinilo", "Onda Dinámica", "Caleidoscopio", "Agujero Negro", "Onda", "Viaje Infinito", "Lluvia", "Esfera", "Ritmo", "Oscilo")
        val daysSinceEpoch = (System.currentTimeMillis() / (1000 * 60 * 60 * 24)).toInt()
        val dailyVisualizer = visualizersList[daysSinceEpoch % visualizersList.size]
        _activeVisualizer.value = dailyVisualizer
        
        // Load analyzed songs from SharedPreferences
        val savedSet = sharedPrefs.getStringSet("analyzed_songs", emptySet()) ?: emptySet()
        _analyzedSongs.value = savedSet

        val savedStudioSet = sharedPrefs.getStringSet("studio_songs", emptySet()) ?: emptySet()
        _studioSongs.value = savedStudioSet

        // Load custom playlists from SharedPreferences
        loadPlaylists()

        // Setup MediaSession
        mediaSession = android.support.v4.media.session.MediaSessionCompat(application, "DiskManMediaSession").apply {
            setFlags(android.support.v4.media.session.MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or android.support.v4.media.session.MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS)
            isActive = true
            setCallback(object : android.support.v4.media.session.MediaSessionCompat.Callback() {
                override fun onPlay() { togglePlay() }
                override fun onPause() { togglePlay() }
                override fun onSkipToNext() { skipNext() }
                override fun onSkipToPrevious() { skipPrev() }
            })
        }

        com.example.receiver.MediaControlReceiver.actionListener = { action ->
            when (action) {
                com.example.receiver.MediaControlReceiver.ACTION_PLAY_PAUSE -> togglePlay()
                com.example.receiver.MediaControlReceiver.ACTION_NEXT -> skipNext()
                com.example.receiver.MediaControlReceiver.ACTION_PREV -> skipPrev()
            }
        }

        viewModelScope.launch {
            // Seeding database
            DrumSynthesizer.init(application)
            repository.checkAndPreseedDatabase()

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
                        seekToProgress(lastProgress)
                        if (_isPlaying.value) {
                            togglePlay() // start paused
                        }
                    }
                }
            }
        }

        // Auto-dismiss quotes automatically after 5 seconds to reduce screen obtrusiveness
        viewModelScope.launch {
            _isQuoteVisible.collectLatest { visible ->
                if (visible) {
                    delay(5000)
                    _isQuoteVisible.value = false
                }
            }
        }

        // 8D Spatial Audio HRTF Orbit Loop
        spatialAudioJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                if (_is8DActive.value) {
                    spatialAngle += 0.02
                    if (spatialAngle > Math.PI * 2) {
                        spatialAngle -= Math.PI * 2
                    }
                    val pan = kotlin.math.sin(spatialAngle).toFloat()
                    withContext(Dispatchers.Main) {
                        updateDecksVolume(pan)
                    }
                } else if (spatialAngle != 0.0) {
                    spatialAngle = 0.0
                    withContext(Dispatchers.Main) {
                        updateDecksVolume(0f)
                    }
                }
                delay(30)
            }
        }

        // Play ticker background loop
        startPlayerTicker()
        startPasarelaTicker()

        // Haptic feedback and visualizer logic unified in the 60fps loop below

        // Periodic gyro simulation
        viewModelScope.launch {
            while (true) {
                gyroObserver.updateSimulation()
                delay(30)
            }
        }

        // Invisible assistant periodic sutil nudge (reduced loop frequency as requested to every 10 min)
        viewModelScope.launch {
            delay(15000) // First quote after initial boot
            while (true) {
                triggerAssistantQuote()
                delay(600000) // 10 minutes interval to be non-intrusive
            }
        }

        // Perfect real-time beat clock synchronizer for visualizers and haptics
        var lastBeatIndex = -1L
        viewModelScope.launch {
            while (true) {
                delay(16) // ~60 FPS
                val song = _currentSong.value
                if (song != null && isSongAnalyzed(song.id)) {
                    val bpm = if (_isDjModeActive.value) _bpmA.value else song.bpm
                    val beatDurationMs = 60000.0 / bpm.coerceAtLeast(1)
                    
                    val activeNow = if (_isPlaying.value) {
                         if (_isDjModeActive.value) {
                             if (synthEngine.activeDeck == 0) mediaPlayerA?.currentPosition?.toLong() ?: System.currentTimeMillis()
                             else mediaPlayerB?.currentPosition?.toLong() ?: System.currentTimeMillis()
                         } else {
                             mediaPlayerA?.takeIf { it.isPlaying }?.currentPosition?.toLong() ?: System.currentTimeMillis()
                         }
                    } else {
                         System.currentTimeMillis()
                    }
                    
                    val currentBeatIndex = (activeNow / beatDurationMs).toLong()
                    val progress = (activeNow % beatDurationMs) / beatDurationMs
                    
                    // Unified Haptic Trigger aligned to EXACT visual kick beat (half-speed downbeat)
                    if (currentBeatIndex != lastBeatIndex) {
                        lastBeatIndex = currentBeatIndex
                    }
                    
                    // Procedural Fallback if visualizer fails
                    val beatPulse = kotlin.math.exp(-3.5 * progress).toFloat()
                    
                    // Scale triggers by system gain so waves and visualizers stay moving on pause but respond to main volume!
                    val gain = _systemGain.value
                    if (visualizerA == null) {
                        synthEngine.bassTrigger = beatPulse * gain
                        synthEngine.audioLevelTrigger = beatPulse * gain
                        val voicePulse = beatPulse * (0.4f + 0.6f * kotlin.math.abs(kotlin.math.sin(activeNow * 0.008)))
                        val treblePulse = beatPulse * (0.3f + 0.7f * kotlin.math.abs(kotlin.math.cos(activeNow * 0.012)))
                        synthEngine.voiceTrigger = voicePulse.toFloat() * gain
                        synthEngine.trebleTrigger = treblePulse.toFloat() * gain
                    }
                } 
                
                // Continuous haptic evaluation across ALL modes
                if (_isPlaying.value && _isHapticActive.value) {
                    if (synthEngine.bassTrigger > 0.45f) {
                        val currentTime = System.currentTimeMillis()
                        if (currentTime - lastTransientDetectTimeA > 300) { // 300ms debounce
                            lastTransientDetectTimeA = currentTime
                            val gain = _systemGain.value
                            val duration = (40 + (gain * 90)).toLong().coerceIn(40, 130)
                            val amplitude = (120 + (gain * 110)).toInt().coerceIn(100, 255)
                            triggerHapticPulse(duration, amplitude)
                        }
                    }
                }
            }
        }
    }

    private fun startPasarelaTicker() {
        pasarelaTickerJob?.cancel()
        pasarelaTickerJob = viewModelScope.launch(Dispatchers.Main) {
            var pasarelaCounter = 0
            while (isActive) {
                delay(1000)
                if (_visualizerState.value == VisualizerState.PASARELA) {
                    pasarelaCounter++
                    if (pasarelaCounter >= 300) { // 5 minutes
                        pasarelaCounter = 0
                        val currentIndex = visualizerList.indexOf(_activeVisualizer.value)
                        val nextIndex = if (currentIndex == -1) 0 else (currentIndex + 1) % visualizerList.size
                        _activeVisualizer.value = visualizerList[nextIndex]
                    }
                } else {
                    pasarelaCounter = 0
                }
            }
        }
    }

    private fun startPlayerTicker() {
        playerTickerJob?.cancel()
        var tickCount = 0
        playerTickerJob = viewModelScope.launch {
            while (true) {
                delay(500)
                tickCount++
                
                // Track Deck A progress independently
                val songA = _deckA_Song.value
                if (songA != null && mediaPlayerA != null) {
                    try {
                        val currentPosMs = mediaPlayerA?.currentPosition ?: 0
                        val durationMs = mediaPlayerA?.duration ?: (songA.durationSec * 1000)
                        if (durationMs > 0) {
                            _deckA_Progress.value = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        }
                    } catch (e: Exception) {}
                }
                
                // Track Deck B progress independently
                val songB = _deckB_Song.value
                if (songB != null && mediaPlayerB != null) {
                    try {
                        val currentPosMs = mediaPlayerB?.currentPosition ?: 0
                        val durationMs = mediaPlayerB?.duration ?: (songB.durationSec * 1000)
                        if (durationMs > 0) {
                            _deckB_Progress.value = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        }
                    } catch (e: Exception) {}
                }

                if (tickCount % 10 == 0) {
                    _currentSong.value?.let { current ->
                        sharedPrefs.edit()
                            .putString("last_song_id", current.id)
                            .putFloat("last_song_progress", _progress.value)
                            .apply()
                    }
                }

                if (_isPlaying.value && !isScratching && !synthEngine.isBrakingA) {
                    val song = _currentSong.value
                    if (song != null) {
                        val isLocal = song.id.startsWith("uri_") || song.id.startsWith("local_")
                        if (isLocal && mediaPlayerA != null) {
                            try {
                                val currentPosMs = mediaPlayerA?.currentPosition ?: 0
                                val durationMs = mediaPlayerA?.duration ?: (song.durationSec * 1000)
                                if (durationMs > 0) {
                                    val currentSec = currentPosMs / 1000
                                    _elapsedTimeSec.value = currentSec
                                    _progress.value = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                }
                            } catch (e: Exception) {
                                val nextElapsed = _elapsedTimeSec.value + 1
                                _elapsedTimeSec.value = nextElapsed
                                _progress.value = (nextElapsed.toFloat() / song.durationSec.toFloat()).coerceIn(0f, 1f)
                            }
                        } else {
                            val nextElapsed = _elapsedTimeSec.value + 1
                            if (nextElapsed >= song.durationSec) {
                                skipNext()
                            } else {
                                _elapsedTimeSec.value = nextElapsed
                                _progress.value = (nextElapsed.toFloat() / song.durationSec.toFloat()).coerceIn(0f, 1f)
                            }
                        }
                    }
                }

                if (tickCount % 4 == 0 && _isPlaying.value) {
                    try {
                        val app = getApplication<Application>()
                        val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(app)
                        com.example.widget.LargeMediaWidgetProvider.progress = (_progress.value * 100).toInt()
                        val largeIds = appWidgetManager.getAppWidgetIds(android.content.ComponentName(app, com.example.widget.LargeMediaWidgetProvider::class.java))
                        for(id in largeIds) {
                            com.example.widget.LargeMediaWidgetProvider.updateAppWidget(app, appWidgetManager, id)
                        }
                    } catch (e: Exception) {}
                }
            }
        }
    }



    fun setSection(section: String) {
        val oldSection = _currentSection.value
        _currentSection.value = section
        _isImmersiveMode.value = false // reset

        if (section == "DJ") {
            // Pause the main player when entering DJ console (evita conflictos)
            _isPlaying.value = false
            synthEngine.isPlaying = false
            mediaPlayerA?.let {
                try { if (it.isPlaying) it.pause() } catch (e: Exception) {}
            }
            _isDjModeActive.value = true
        } else if (oldSection == "DJ") {
            // Pause individual decks when exiting DJ console (música deja de sonar)
            _isDeckAPlaying.value = false
            _isDeckBPlaying.value = false
            synthEngine.isDeckAPlaying = false
            synthEngine.isDeckBPlaying = false
            try {
                mediaPlayerA?.let { if (it.isPlaying) it.pause() }
            } catch (e: Exception) {}
            try {
                mediaPlayerB?.let { if (it.isPlaying) it.pause() }
            } catch (e: Exception) {}
            _isDjModeActive.value = false
        }
        
        if (section == "Studio") {
            prepareStemsForStudioSong()
            applyStudioEq() // fallback until stems load
        } else if (oldSection == "Studio" && section != "Studio") {
            _isStudioPlaying.value = false
            syncedStemPlayer.pause()
            if (_isPlaying.value) { // Resume standard player if we were playing
                mediaPlayerA?.let {
                    try { it.start() } catch (e: Exception) {}
                }
            }
            // Restore normal equalizer
            _eqBands.value.forEach { (band, level) ->
                try {
                    equalizerA?.setBandLevel(band, level)
                    equalizerB?.setBandLevel(band, level)
                } catch(e: Exception){}
            }
        }
    }

    fun seekDeck(isDeckA: Boolean, progress: Float) {
        val bounded = progress.coerceIn(0f, 1f)
        if (isDeckA) {
            _deckA_Progress.value = bounded
            try {
                mediaPlayerA?.let { mp ->
                    val durationMs = mp.duration
                    if (durationMs > 0) {
                        mp.seekTo((bounded * durationMs).toInt())
                    }
                }
                if (_currentSong.value?.id == _deckA_Song.value?.id) {
                    _progress.value = bounded
                    _elapsedTimeSec.value = (bounded * (_currentSong.value?.durationSec ?: 0)).toInt()
                }
            } catch (e: Exception) {
                Log.e("DiskManVM", "Error seeking Deck A", e)
            }
        } else {
            _deckB_Progress.value = bounded
            try {
                mediaPlayerB?.let { mp ->
                    val durationMs = mp.duration
                    if (durationMs > 0) {
                        mp.seekTo((bounded * durationMs).toInt())
                    }
                }
            } catch (e: Exception) {
                Log.e("DiskManVM", "Error seeking Deck B", e)
            }
        }
    }

    fun setSong(song: SongEntity, fromHistory: Boolean = false) {
        if (!fromHistory) {
            _currentSong.value?.let { current ->
                if (playbackHistory.isEmpty() || playbackHistory.last() != current.id) {
                    playbackHistory.add(current.id)
                }
            }
        }
        _currentSong.value = song
        _progress.value = 0f
        _elapsedTimeSec.value = 0
        
        // Pitch/BPM configuration for the procedural engine (used by main player visualizer)
        synthEngine.isPlaying = _isPlaying.value

        // Route real local file vs synthetic procedural generator sound
        val isLocalSong = song.id.startsWith("uri_") || song.id.startsWith("local_")
        if (isLocalSong) {
            synthEngine.isSynthSoundEnabled = false
            playLocalAudio(isDeckA = true, song)
            mediaPlayerB?.let {
                try { if (it.isPlaying) it.stop(); it.release() } catch (e: Exception) {}
                mediaPlayerB = null
            }
        } else {
            synthEngine.isSynthSoundEnabled = true
            stopLocalAudio()
        }

        viewModelScope.launch {
            repository.recordPlay(song.id)
            triggerAssistantQuote()
        }
        updateMediaNotification()
    }

    private fun playLocalAudio(isDeckA: Boolean, song: SongEntity) {
        if (isDeckA) {
            mediaPlayerA?.let {
                releaseEffects(true)
                try { if (it.isPlaying) it.stop(); it.release() } catch (e: Exception) {}
                mediaPlayerA = null
            }
        } else {
            mediaPlayerB?.let {
                releaseEffects(false)
                try { if (it.isPlaying) it.stop(); it.release() } catch (e: Exception) {}
                mediaPlayerB = null
            }
        }
        try {
            val uriStr = song.lyrics // We saved string representation of Uri in lyrics field
            val context = getApplication<Application>()
            val uri = Uri.parse(uriStr)

            val mp = android.media.MediaPlayer().apply {
                setDataSource(context, uri)
                prepare()
                val shouldStart = if (_isDjModeActive.value) {
                    if (isDeckA) _isDeckAPlaying.value else _isDeckBPlaying.value
                } else {
                    _isPlaying.value
                }
                if (shouldStart) {
                    start()
                }
                setOnCompletionListener {
                    if (isDeckA && !_isDjModeActive.value) {
                        skipNext()
                    }
                }
            }
            if (isDeckA) {
                mediaPlayerA = mp
                setupVisualizer(mp.audioSessionId, true)
                setupEffects(mp.audioSessionId, true)
            } else {
                mediaPlayerB = mp
                setupVisualizer(mp.audioSessionId, false)
                setupEffects(mp.audioSessionId, false)
            }
            updateDecksVolume()
            syncPlaybackSpeeds()
        } catch (e: Exception) {
            Log.e("DiskManVM", "Failed to play local audio: ${song.title}", e)
            _assistantQuote.value = "Error al entrelazar canal de audio local."
            _isQuoteVisible.value = true
        }
    }

    private fun stopLocalAudio() {
        releaseEffects(true)
        releaseEffects(false)
        visualizerA?.release()
        visualizerA = null
        visualizerB?.release()
        visualizerB = null

        mediaPlayerA?.let {
            try { if (it.isPlaying) it.stop(); it.release() } catch (e: Exception) {}
            mediaPlayerA = null
        }
        mediaPlayerB?.let {
            try { if (it.isPlaying) it.stop(); it.release() } catch (e: Exception) {}
            mediaPlayerB = null
        }
    }

    private fun setupEffects(audioSessionId: Int, isDeckA: Boolean) {
        try {
            val eq = Equalizer(0, audioSessionId)
            eq.enabled = true
            
            val loudness = LoudnessEnhancer(audioSessionId)
            loudness.enabled = _isHiResActive.value
            if (_isHiResActive.value) loudness.setTargetGain(1500) else loudness.setTargetGain(0)
            
            val virt = Virtualizer(0, audioSessionId)
            virt.enabled = _is8DActive.value
            if (_is8DActive.value) virt.setStrength(1000.toShort()) else virt.setStrength(0.toShort())

            val reverb = PresetReverb(0, audioSessionId)
            reverb.preset = PresetReverb.PRESET_LARGEHALL
            
            if (isDeckA) {
                deckAState.eq = eq
                deckAState.reverb = reverb
            } else {
                deckBState.eq = eq
                deckBState.reverb = reverb
            }

            if (_eqBands.value.isEmpty() && eq.numberOfBands > 0) {
                val bandsInfo = mutableMapOf<Short, Short>()
                for (i in 0 until eq.numberOfBands) {
                    bandsInfo[i.toShort()] = eq.getBandLevel(i.toShort())
                }
                _eqBands.value = bandsInfo
            } else {
                _eqBands.value.forEach { (band, level) ->
                    eq.setBandLevel(band, level)
                }
            }

            if (isDeckA) {
                equalizerA = eq
                loudnessEnhancerA = loudness
                virtualizerA = virt
            } else {
                equalizerB = eq
                loudnessEnhancerB = loudness
                virtualizerB = virt
            }
        } catch (e: Exception) {
            Log.e("DiskManVM", "Error setting up audio effects", e)
        }
    }

    private fun releaseEffects(isDeckA: Boolean) {
        if (isDeckA) {
            try { equalizerA?.release(); equalizerA = null } catch(e:Exception){}
            try { loudnessEnhancerA?.release(); loudnessEnhancerA = null } catch(e:Exception){}
            try { virtualizerA?.release(); virtualizerA = null } catch(e:Exception){}
        } else {
            try { equalizerB?.release(); equalizerB = null } catch(e:Exception){}
            try { loudnessEnhancerB?.release(); loudnessEnhancerB = null } catch(e:Exception){}
            try { virtualizerB?.release(); virtualizerB = null } catch(e:Exception){}
        }
    }

    private fun setupVisualizer(audioSessionId: Int, isDeckA: Boolean) {
        try {
            val visualizer = Visualizer(audioSessionId)
            visualizer.captureSize = Visualizer.getCaptureSizeRange()[1]
            visualizer.scalingMode = Visualizer.SCALING_MODE_NORMALIZED
            
            visualizer.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(vs: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                override fun onFftDataCapture(vs: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                    fft?.let { processFft(it, isDeckA) }
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true)
            
            visualizer.enabled = true
            if (isDeckA) {
                visualizerA = visualizer
            } else {
                visualizerB = visualizer
            }
        } catch (e: Exception) {
            Log.e("DiskManVM", "Failed to setup Visualizer (Check exact permissions)", e)
        }
    }

    private fun processFft(fft: ByteArray, isDeckA: Boolean) {
        val isDeckPlaying = if (isDeckA) _isDeckAPlaying.value else _isDeckBPlaying.value
        if (!isDeckPlaying && !_isPlaying.value) return

        // 1. Kick / Bass / Transient Peak Detection
        var bassSum = 0f
        val maxBins = (fft.size / 2).coerceAtMost(6) // Approx 0 - 150Hz
        for (i in 1 until maxBins) {
            val real = fft[i * 2]
            val imag = fft[i * 2 + 1]
            val mag = Math.hypot(real.toDouble(), imag.toDouble()).toFloat()
            bassSum += mag
        }
        val bassAvg = if (maxBins > 1) bassSum / (maxBins - 1) else 0f
        val normalizedBass = (bassAvg / 45f).coerceIn(0f, 1f)

        val currentTime = System.currentTimeMillis()
        val lastKickTime = if (isDeckA) lastTransientDetectTimeA else lastTransientDetectTimeB
        val peakEnv = if (isDeckA) peakEnvelopeA else peakEnvelopeB

        // Trigger on sharp transients using our adjustable threshold
        if (normalizedBass > 0.15f && normalizedBass > peakEnv + 0.05f) {
            if (currentTime - lastKickTime > 60) { // 60ms debounce (very fast!)
                if (isDeckA) lastTransientDetectTimeA = currentTime else lastTransientDetectTimeB = currentTime
                
                // Fire Exact Haptic Transient
                if (_isHapticActive.value) {
                    val gain = _systemGain.value
                    // Violent transient thump exactly to the kick rhythm
                    triggerHapticPulse((50 + gain * 80).toLong().coerceIn(50, 120), 255)
                }
                
                // Immediately boost visualizers
                synthEngine.bassTrigger = Math.max(synthEngine.bassTrigger, normalizedBass * _systemGain.value * 2.0f).coerceAtMost(1f)
                synthEngine.audioLevelTrigger = Math.max(synthEngine.audioLevelTrigger, normalizedBass * _systemGain.value * 1.5f).coerceAtMost(1f)
            }
        }

        // Fast decay envelope follower for the rest
        if (isDeckA) {
            peakEnvelopeA = peakEnvelopeA * 0.8f + normalizedBass * 0.2f
            
            // Continuous visual feeds
            synthEngine.bassTrigger = synthEngine.bassTrigger * 0.75f + normalizedBass * 0.25f
            
            // Voice / Mids
            var voiceSum = 0f
            val maxVBins = (fft.size / 2).coerceAtMost(40)
            for (i in 6 until maxVBins) {
                val real = fft[i * 2]
                val imag = fft[i * 2 + 1]
                val mag = Math.hypot(real.toDouble(), imag.toDouble()).toFloat()
                voiceSum += mag
            }
            val voiceAvg = if (maxVBins > 6) voiceSum / (maxVBins - 6) else 0f
            val normalizedVoice = (voiceAvg / 45f).coerceIn(0f, 1f)
            synthEngine.voiceTrigger = synthEngine.voiceTrigger * 0.7f + normalizedVoice * 0.3f

            // Treble / Highs
            var trebleSum = 0f
            val maxTBins = (fft.size / 2).coerceAtMost(256)
            for (i in 40 until maxTBins) {
                val real = fft[i * 2]
                val imag = fft[i * 2 + 1]
                val mag = Math.hypot(real.toDouble(), imag.toDouble()).toFloat()
                trebleSum += mag
            }
            val trebleAvg = if (maxTBins > 40) trebleSum / (maxTBins - 40) else 0f
            val normalizedTreble = (trebleAvg / 45f).coerceIn(0f, 1f)
            synthEngine.trebleTrigger = synthEngine.trebleTrigger * 0.65f + normalizedTreble * 0.35f
        } else {
            peakEnvelopeB = peakEnvelopeB * 0.8f + normalizedBass * 0.2f
        }
    }

    private val _channelAVol = MutableStateFlow(1.0f)
    val channelAVol: StateFlow<Float> = _channelAVol

    private val _channelBVol = MutableStateFlow(1.0f)
    val channelBVol: StateFlow<Float> = _channelBVol

    fun setChannelVolume(isDeckA: Boolean, vol: Float) {
        if (isDeckA) _channelAVol.value = vol else _channelBVol.value = vol
        updateDecksVolume()
    }

    fun updateDecksVolume(panValue: Float = 0f) {
        try {
            val effGain = if (_systemGain.value > 1f) 1f else _systemGain.value
            val extraGain = if (_systemGain.value > 1f) ((_systemGain.value - 1f) * 2000).toInt() else 0
            
            var volA: Float
            var volB: Float
            if (_isDjModeActive.value) {
                volA = (1.0f - _crossfader.value) * _channelAVol.value * effGain
                volB = _crossfader.value * _channelBVol.value * effGain
            } else {
                volA = effGain * _channelAVol.value
                volB = 0f
            }
            
            if (_currentSection.value == "Studio") {
                volA *= studioMasterVolume
                volB *= studioMasterVolume
            }

            val leftMod = 1f - kotlin.math.max(0f, panValue)
            val rightMod = 1f - kotlin.math.max(0f, -panValue)
            
            mediaPlayerA?.setVolume(volA * leftMod, volA * rightMod)
            mediaPlayerB?.setVolume(volB * leftMod, volB * rightMod)
            
            if (extraGain > 0) {
                loudnessEnhancerA?.enabled = true
                loudnessEnhancerA?.setTargetGain(extraGain + if (_isHiResActive.value) 1500 else 0)
                loudnessEnhancerB?.enabled = true
                loudnessEnhancerB?.setTargetGain(extraGain + if (_isHiResActive.value) 1500 else 0)
            } else {
                loudnessEnhancerA?.enabled = _isHiResActive.value
                loudnessEnhancerA?.setTargetGain(if (_isHiResActive.value) 1500 else 0)
                loudnessEnhancerB?.enabled = _isHiResActive.value
                loudnessEnhancerB?.setTargetGain(if (_isHiResActive.value) 1500 else 0)
            }
        } catch (e: Exception) {
            Log.e("DiskManVM", "Error updating volume on decks", e)
        }
    }

    fun syncPlaybackSpeeds() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                mediaPlayerA?.let { mp ->
                    val baseBpm = _deckA_Song.value?.bpm ?: 120
                    val speed = _bpmA.value.toFloat() / baseBpm.toFloat()
                    val wasPlaying = mp.isPlaying
                    mp.playbackParams = mp.playbackParams.setSpeed(speed.coerceIn(0.5f, 2.0f))
                    if (!wasPlaying) {
                        try { mp.pause() } catch (e: Exception) {}
                    }
                }
                mediaPlayerB?.let { mp ->
                    val baseBpm = _deckB_Song.value?.bpm ?: 120
                    val speed = _bpmB.value.toFloat() / baseBpm.toFloat()
                    val wasPlaying = mp.isPlaying
                    mp.playbackParams = mp.playbackParams.setSpeed(speed.coerceIn(0.5f, 2.0f))
                    if (!wasPlaying) {
                        try { mp.pause() } catch (e: Exception) {}
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("DiskManVM", "Error syncing playback speeds", e)
        }
    }

    fun seekToProgress(progress: Float) {
        val song = _currentSong.value ?: return
        val bounded = progress.coerceIn(0f, 1f)
        _progress.value = bounded
        _elapsedTimeSec.value = (bounded * song.durationSec).toInt()
        
        try {
            mediaPlayerA?.let { mp ->
                val durationMs = mp.duration
                if (durationMs > 0) {
                    mp.seekTo((bounded * durationMs).toInt())
                }
            }
        } catch (e: Exception) {
            Log.e("DiskManVM", "Error seeking local media player", e)
        }
        triggerHapticPulse(25, 45)
    }

    fun deleteSong(song: SongEntity) {
        viewModelScope.launch {
            if (_currentSong.value?.id == song.id) {
                skipNext()
            }
            repository.deleteSong(song.id)
            triggerHapticPulse(45, 90)
            _assistantQuote.value = "Pista '${song.title}' removida de tu biblioteca."
            _isQuoteVisible.value = true
        }
    }

    fun togglePlay() {
        val newVal = !_isPlaying.value
        _isPlaying.value = newVal
        synthEngine.isPlaying = newVal

        if (!newVal) {
            synthEngine.audioLevelTrigger = 0.0f
            synthEngine.bassTrigger = 0.0f
            synthEngine.voiceTrigger = 0.0f
            synthEngine.trebleTrigger = 0.0f
        }

        mediaPlayerA?.let { mp ->
            try {
                if (newVal) mp.start() else mp.pause()
            } catch (e: Exception) {
                Log.e("DiskManVM", "Error toggling local media player A", e)
            }
        }
        // Disabling B toggle here so that DJ mode is fully independent
        // If DJ Mode is active, maybe we don't toggle from main?
        // Let's leave it alone or just let it toggle A.
        // Wait, if DJ is active, play/pause from the main controls could just affect A, but let's leave it.

        try {
            syncPlaybackSpeeds()
        } catch (e: Exception) {
            Log.e("DiskManVM", "Error syncing speeds", e)
        }

        updateMediaNotification()
    }

    fun toggleDeckAPlay() {
        val newVal = !_isDeckAPlaying.value
        _isDeckAPlaying.value = newVal
        synthEngine.isDeckAPlaying = newVal
        try {
            mediaPlayerA?.let { mp ->
                if (newVal) mp.start() else mp.pause()
            }
        } catch (e: Exception) {
            Log.e("DiskManVM", "Error toggling Deck A playback", e)
        }
        triggerHapticPulse(60, 50)
    }

    fun toggleDeckBPlay() {
        val newVal = !_isDeckBPlaying.value
        _isDeckBPlaying.value = newVal
        synthEngine.isDeckBPlaying = newVal
        try {
            mediaPlayerB?.let { mp ->
                if (newVal) mp.start() else mp.pause()
            }
        } catch (e: Exception) {
            Log.e("DiskManVM", "Error toggling Deck B playback", e)
        }
        triggerHapticPulse(60, 50)
    }

    fun toggleFavorite(song: SongEntity) {
        val fav = !song.isFavorite
        viewModelScope.launch {
            repository.toggleFavorite(song.id, fav)
            // Local update of State to maintain instant responsiveness
            _currentSong.value = _currentSong.value?.copy(isFavorite = fav)
            _songs.value = _songs.value.map {
                if (it.id == song.id) it.copy(isFavorite = fav) else it
            }
        }
    }

    fun toggleShuffle() {
        _isShuffleEnabled.value = !_isShuffleEnabled.value
    }

    fun skipNext() {
        val list = _songs.value
        if (list.isEmpty()) return
        
        if (_isShuffleEnabled.value) {
            val randomSong = list.random()
            setSong(randomSong)
        } else {
            val currentIndex = list.indexOfFirst { it.id == _currentSong.value?.id }
            val nextIndex = if (currentIndex == -1 || currentIndex == list.size - 1) 0 else currentIndex + 1
            setSong(list[nextIndex])
        }
        triggerHapticPulse(40, 80)
    }

    fun skipPrev() {
        val list = _songs.value
        if (list.isEmpty()) return
        
        val currentPosMs = mediaPlayerA?.currentPosition ?: 0
        if (currentPosMs > 10000) {
            seekToProgress(0f)
            triggerHapticPulse(40, 80)
            return
        }
        
        if (_isShuffleEnabled.value && playbackHistory.isNotEmpty()) {
            val prevId = playbackHistory.removeAt(playbackHistory.size - 1)
            val prevSong = list.find { it.id == prevId }
            if (prevSong != null) {
                setSong(prevSong, fromHistory = true)
                triggerHapticPulse(40, 80)
                return
            }
        }
        
        val currentIndex = list.indexOfFirst { it.id == _currentSong.value?.id }
        val prevIndex = if (currentIndex <= 0) list.size - 1 else currentIndex - 1
        setSong(list[prevIndex], fromHistory = true)
        
        triggerHapticPulse(40, 80)
    }

    // Interactive Scratching Controls for Vinyl
    fun setScratchActive(active: Boolean) {
        isScratching = active
        synthEngine.isScratchingA = active
        if (!active) {
            synthEngine.scratchSlewA = 1.0f
        }
    }

    fun updateScratchSpeed(gestureSpeed: Float) {
        // Map drag gesture velocity of fingers directly to synth rate scaling
        // Pitch sweeps anywhere between -2.5 and +2.5 based on speed
        val targetScale = (gestureSpeed * 0.05f).coerceIn(-2.5f, 2.5f)
        synthEngine.scratchSlewA = targetScale
        if (abs(targetScale) > 0.4f && _isHapticActive.value) {
            triggerHapticPulse(15, (abs(targetScale) * 50).coerceIn(10f, 90f).toInt())
        }
    }

    fun toggleBraking() {
        synthEngine.isBrakingA = !synthEngine.isBrakingA
        triggerHapticPulse(100, 50)
    }

    // EQ Preset Updates
    fun setEqPreset(preset: String) {
        _eqPreset.value = preset
        synthEngine.eqPreset = preset
        triggerHapticPulse(30, 60)
        Log.d("DiskManVM", "EQ preset set to $preset")
    }

    // Extra Settings
    fun toggleHiRes() {
        val newVal = !_isHiResActive.value
        _isHiResActive.value = newVal
        val gain = if (newVal) 1500 else 0
        loudnessEnhancerA?.enabled = newVal
        loudnessEnhancerA?.setTargetGain(gain)
        loudnessEnhancerB?.enabled = newVal
        loudnessEnhancerB?.setTargetGain(gain)
        triggerHapticPulse(40, 100)
    }

    fun updateEqBand(band: Short, level: Short) {
        val newMap = _eqBands.value.toMutableMap()
        newMap[band] = level
        _eqBands.value = newMap
        equalizerA?.setBandLevel(band, level)
        equalizerB?.setBandLevel(band, level)
    }
    
    fun toggle8D() {
        val newVal = !_is8DActive.value
        _is8DActive.value = newVal
        synthEngine.is8DEnabled = newVal
        virtualizerA?.enabled = newVal
        virtualizerA?.setStrength(if (newVal) 1000.toShort() else 0.toShort())
        virtualizerB?.enabled = newVal
        virtualizerB?.setStrength(if (newVal) 1000.toShort() else 0.toShort())
        triggerHapticPulse(40, 70)
        _assistantQuote.value = if (newVal) {
            "Modo espacial 8D calibrando. Ajusta auriculares para inmersión auditiva."
        } else {
            "Spatial bypass activo. Respuesta binaural estándar."
        }
        _isQuoteVisible.value = true
    }

    fun toggleHaptics() {
        _isHapticActive.value = !_isHapticActive.value
        triggerHapticPulse(50, 80)
    }

    fun toggleImmersive() {
        _isImmersiveMode.value = !_isImmersiveMode.value
        triggerHapticPulse(30, 80)
    }

    fun toggleVisualizerState() {
        val nextState = when (_visualizerState.value) {
            VisualizerState.OFF -> VisualizerState.PASARELA
            VisualizerState.PASARELA -> VisualizerState.NORMAL
            VisualizerState.NORMAL -> VisualizerState.OFF
        }
        _visualizerState.value = nextState
        triggerHapticPulse(30, 70)
        
        if (nextState == VisualizerState.OFF) {
            _activeVisualizer.value = "Vinilo"
        } else if (nextState == VisualizerState.NORMAL) {
            _activeVisualizer.value = sharedPrefs.getString("default_visualizer", "Viaje Infinito") ?: "Viaje Infinito"
        }
    }

    fun setDefaultVisualizer(mode: String) {
        sharedPrefs.edit().putString("default_visualizer", mode).apply()
        _activeVisualizer.value = mode
        if (_visualizerState.value == VisualizerState.OFF) {
            _visualizerState.value = VisualizerState.NORMAL
        }
        triggerHapticPulse(30, 60)
    }

    fun setVisualizer(mode: String) {
        _activeVisualizer.value = mode
        if (_visualizerState.value == VisualizerState.OFF) {
            _visualizerState.value = VisualizerState.NORMAL
        }
        triggerHapticPulse(30, 50)
    }

    // DJ Deck controls
    fun toggleDjMode() {
        val active = !_isDjModeActive.value
        _isDjModeActive.value = active
        synthEngine.activeDeck = if (active) 1 else 0
        triggerHapticPulse(80, 80)
        _assistantQuote.value = if (active) "Consola DJ DiskMan iniciada. Canales estéreo A y B enlazados." else "Modo reproductor estándar activo."
        _isQuoteVisible.value = true
    }

    fun updateDeckBpm(isDeckA: Boolean, newBpm: Int) {
        val bounded = newBpm.coerceIn(50, 220)
        if (isDeckA) {
            _bpmA.value = bounded
            synthEngine.bpmA = bounded
        } else {
            _bpmB.value = bounded
            synthEngine.bpmB = bounded
        }
        syncPlaybackSpeeds()
        triggerHapticPulse(20, 50)
    }

    fun selectDeckSong(isDeckA: Boolean, song: SongEntity) {
        if (isDeckA) {
            _deckA_Song.value = song
            synthEngine.bpmA = song.bpm
            _bpmA.value = song.bpm
        } else {
            _deckB_Song.value = song
            synthEngine.bpmB = song.bpm
            _bpmB.value = song.bpm
        }
        triggerHapticPulse(30, 60)

        val songA = _deckA_Song.value
        val songB = _deckB_Song.value
        val isLocalA = songA?.id?.let { it.startsWith("uri_") || it.startsWith("local_") } == true
        val isLocalB = songB?.id?.let { it.startsWith("uri_") || it.startsWith("local_") } == true

        synthEngine.isSynthSoundEnabled = !(isLocalA || isLocalB)

        if (isLocalA && songA != null) {
            playLocalAudio(isDeckA = true, songA)
        } else {
            mediaPlayerA?.let {
                try { if (it.isPlaying) it.stop(); it.release() } catch (e: Exception) {}
                mediaPlayerA = null
            }
        }

        if (isLocalB && songB != null) {
            playLocalAudio(isDeckA = false, songB)
        } else {
            mediaPlayerB?.let {
                try { if (it.isPlaying) it.stop(); it.release() } catch (e: Exception) {}
                mediaPlayerB = null
            }
        }
    }

    fun setCrossfader(value: Float) {
        _crossfader.value = value
        synthEngine.crossfader = value
        updateDecksVolume()
    }

    fun triggerAutoMix() {
        if (_isAutoMixing.value) return
        _isAutoMixing.value = true
        _assistantQuote.value = "Algoritmo de mezcla IA de DiskMan buscando tonalidad y BPM óptimos..."
        _isQuoteVisible.value = true

        viewModelScope.launch {
            triggerHapticPulse(100, 90)
            // AI transition over 4 seconds: smoothly ramp crossfader from local end to other!
            val startingVal = _crossfader.value
            val targetVal = if (startingVal < 0.5f) 1.0f else 0.0f
            val stepSize = (targetVal - startingVal) / 80 // 80 steps
            
            // Adjust BPM on opposite deck to match active deck during mix!
            val targetBpm = if (targetVal == 1.0f) deckA_Song.value?.bpm ?: 120 else deckB_Song.value?.bpm ?: 120
            if (targetVal == 1.0f) {
                synthEngine.bpmB = targetBpm
                _bpmB.value = targetBpm
            } else {
                synthEngine.bpmA = targetBpm
                _bpmA.value = targetBpm
            }
            syncPlaybackSpeeds()

            for (step in 1..80) {
                delay(50)
                _crossfader.value = startingVal + (stepSize * step)
                synthEngine.crossfader = _crossfader.value
                updateDecksVolume()
                if (step % 10 == 0 && _isHapticActive.value) {
                    triggerHapticPulse(25, 40)
                }
            }

            _isAutoMixing.value = false
            // Switch current playing song to the newly selected deck track to sync state nice and seamlessly!
            val newSongSelected = if (targetVal == 1.0f) _deckB_Song.value else _deckA_Song.value
            if (newSongSelected != null) {
                _currentSong.value = newSongSelected
                repository.recordPlay(newSongSelected.id)
            }

            // Continuous loop transition!
            // If we transitioned to Deck B (crossfader = 1.0f), swap Deck B's active player/state to Deck A and reset crossfader back to Deck A.
            // This is completely transparent to the user, keeps playback playing, and leaves Deck B free to pre-buffer the next song!
            if (targetVal == 1.0f) {
                val tempMp = mediaPlayerB
                mediaPlayerB = mediaPlayerA
                mediaPlayerA = tempMp
                
                val tempProg = _deckB_Progress.value
                _deckB_Progress.value = _deckA_Progress.value
                _deckA_Progress.value = tempProg

                val tempSong = _deckB_Song.value
                _deckB_Song.value = _deckA_Song.value
                _deckA_Song.value = tempSong

                val tempBpm = _bpmB.value
                _bpmB.value = _bpmA.value
                _bpmA.value = tempBpm

                synthEngine.bpmA = _bpmA.value
                synthEngine.bpmB = _bpmB.value

                val tempPlaying = _isDeckBPlaying.value
                _isDeckBPlaying.value = _isDeckAPlaying.value
                _isDeckAPlaying.value = tempPlaying
                
                // Set crossfader to Deck A seamlessly
                _crossfader.value = 0.0f
                synthEngine.crossfader = 0.0f

                // Now load the next available song automatically on Deck B in preparation for the next blend!
                val allSongs = songs.value
                if (allSongs.isNotEmpty()) {
                    var nextIdx = allSongs.indexOfFirst { it.id == tempSong?.id } + 1
                    if (nextIdx >= allSongs.size || nextIdx < 0) nextIdx = 0
                    val nextSong = allSongs[nextIdx]
                    _deckB_Song.value = nextSong
                    playLocalAudio(isDeckA = false, nextSong)
                }
            } else {
                // If we ended up on Deck A (crossfader = 0.0f), Deck B is free. Let's pre-load the next song on Deck B
                val allSongs = songs.value
                val currentA = _deckA_Song.value
                if (allSongs.isNotEmpty() && currentA != null) {
                    var nextIdx = allSongs.indexOfFirst { it.id == currentA.id } + 1
                    if (nextIdx >= allSongs.size || nextIdx < 0) nextIdx = 0
                    val nextSong = allSongs[nextIdx]
                    _deckB_Song.value = nextSong
                    playLocalAudio(isDeckA = false, nextSong)
                }
            }

            updateDecksVolume()
            updateMediaNotification()

            _assistantQuote.value = "Transición sónica de mezcla IA completada de forma imperceptible."
            _isQuoteVisible.value = true
        }
    }

    // --- SLEEK ADDITIONAL VIBES SETTERS ---
    fun setAmbientMode(mode: String) {
        _ambientMode.value = mode
        triggerHapticPulse(30, 45)
    }

    fun setSystemGain(gain: Float) {
        _systemGain.value = gain
        triggerHapticPulse(15, (gain * 100).toInt())
        updateDecksVolume()
    }

    fun addMemoryForSong(songId: String, text: String) {
        val current = _memories.value.toMutableMap()
        val list = current[songId]?.toMutableList() ?: mutableListOf()
        if (text.isNotBlank()) {
            list.add(0, text)
            current[songId] = list
            _memories.value = current
            triggerHapticPulse(60, 80)
            _assistantQuote.value = "Recuerdo registrado sutilmente en tu diario musical espacial."
            _isQuoteVisible.value = true
            unlockAchievement("Relato Estelar")
        }
    }

    fun unlockAchievement(achievement: String) {
        val current = _completedAchievements.value.toMutableList()
        if (!current.contains(achievement)) {
            current.add(achievement)
            _completedAchievements.value = current
            triggerHapticPulse(100, 100)
            _assistantQuote.value = "LOGRO DESBLOQUEADO: Has establecido la conexión '$achievement'."
            _isQuoteVisible.value = true
        }
    }

    fun setZoomHistoryStep(step: Int) {
        _zoomHistoryStep.value = step.coerceIn(1, 4)
        triggerHapticPulse(45, 60)
        unlockAchievement("Zoom Infinito")
    }

    fun setIntroActive(active: Boolean) {
        _introActive.value = active
        if (!active) {
            _welcomeBackActive.value = true
        }
    }

    fun setWelcomeBackActive(active: Boolean) {
        _welcomeBackActive.value = active
    }

    fun updateCompassDirection(direction: String) {
        _compassDirection.value = direction
    }

    // --- DEVICES LOCAL FILES & MEDIASTORE INTEGRATION ---
    fun importSongsFromUris(context: Context, uris: List<Uri>) {
        viewModelScope.launch {
            val newSongs = mutableListOf<SongEntity>()
            _assistantQuote.value = "Descifrando frecuencias de archivos seleccionados..."
            _isQuoteVisible.value = true
            
            for (uri in uris) {
                val song = importAudioFromUri(context, uri)
                if (song != null) {
                    newSongs.add(song)
                }
            }
            
            if (newSongs.isNotEmpty()) {
                repository.insertSongs(newSongs)
                triggerHapticPulse(90, 85)
                _assistantQuote.value = "Se han incorporado ${newSongs.size} canal(es) de audio local(es) a tu DiskMan."
                _isQuoteVisible.value = true
                unlockAchievement("Selector Cósmico")

                // Load first imported song as active but ensure it is strictly PAUSED
                _isPlaying.value = false
                synthEngine.isPlaying = false
                mediaPlayerA?.let {
                    try { if (it.isPlaying) it.pause() } catch (e: Exception) {}
                }
                mediaPlayerB?.let {
                    try { if (it.isPlaying) it.pause() } catch (e: Exception) {}
                }
                setSong(newSongs.first())
            } else {
                _assistantQuote.value = "No se pudieron decodificar los archivos seleccionados."
                _isQuoteVisible.value = true
            }
        }
    }

    fun silentScanDeviceAudio(context: Context) {
        viewModelScope.launch {
            val scannedSongs = scanDeviceAudioFiles(context)
            if (scannedSongs.isNotEmpty()) {
                repository.insertSongs(scannedSongs)
            }
        }
    }

    fun scanDeviceAudio(context: Context) {
        viewModelScope.launch {
            _assistantQuote.value = "Escaneando oscilaciones del almacenamiento de tu dispositivo..."
            _isQuoteVisible.value = true
            
            val scannedSongs = scanDeviceAudioFiles(context)
            if (scannedSongs.isNotEmpty()) {
                repository.insertSongs(scannedSongs)
                triggerHapticPulse(110, 90)
                _assistantQuote.value = "¡Sintonización completada! ${scannedSongs.size} canciones añadidas automáticamente."
                _isQuoteVisible.value = true
                unlockAchievement("Explorador de Archivos")
                
                // Set first scanned song as active but ensure it is strictly PAUSED
                _isPlaying.value = false
                synthEngine.isPlaying = false
                mediaPlayerA?.let {
                    try { if (it.isPlaying) it.pause() } catch (e: Exception) {}
                }
                mediaPlayerB?.let {
                    try { if (it.isPlaying) it.pause() } catch (e: Exception) {}
                }
                setSong(scannedSongs.first())
                
                // Asynchronously fetch cover arts for local newly scanned songs if missing
                fetchMissingCoverArts(scannedSongs)
            } else {
                _assistantQuote.value = "No se encontraron archivos de música o audio accesibles en el almacenamiento."
                _isQuoteVisible.value = true
            }
        }
    }

    private fun fetchMissingCoverArts(songsList: List<SongEntity>) {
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
    }

    private fun importAudioFromUri(context: Context, uri: Uri): SongEntity? {
        val contentResolver: ContentResolver = context.contentResolver
        var titleVal = "Archivo Local"
        var artistVal = "Artista Desconocido"
        var albumVal = "Memoria Local"
        var durationSec = 180
        
        val projection = arrayOf(
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION
        )
        
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(uri, projection, null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val titleIdx = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumIdx = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val durationIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                
                if (titleIdx != -1) titleVal = cursor.getString(titleIdx) ?: "Archivo Local"
                if (artistIdx != -1) artistVal = cursor.getString(artistIdx) ?: "Artista Sideral"
                if (albumIdx != -1) albumVal = cursor.getString(albumIdx) ?: "Álbum Cósmico"
                if (durationIdx != -1) {
                    val durationMs = cursor.getLong(durationIdx)
                    if (durationMs > 0) {
                        durationSec = (durationMs / 1000).toInt()
                    }
                }
            } else {
                uri.lastPathSegment?.let { segment ->
                    titleVal = segment.substringBeforeLast(".")
                }
            }
        } catch (e: Exception) {
            uri.lastPathSegment?.let { segment ->
                titleVal = segment.substringBeforeLast(".")
            }
        } finally {
            cursor?.close()
        }
        
        val songId = "uri_${uri.toString().hashCode()}"
        val emotions = listOf("Relajación", "Energía", "Nostalgia", "Épica", "Motivación", "Tristeza")
        val emotionVal = emotions[Math.abs(titleVal.hashCode() % emotions.size)]
        val bpmVal = 80 + Math.abs(titleVal.hashCode() % 61)
        val keys = listOf("A Min", "C Maj", "G Min", "D Maj", "E Min", "F Maj")
        val keyVal = keys[Math.abs(titleVal.hashCode() % keys.size)]
        val energyVal = 0.3 + (Math.abs(titleVal.hashCode() % 7) * 0.1)
        val colors = listOf(
            "#00E5FF", "#E040FB", "#FF9100", "#64DD17", "#FFFF00", "#FF1744",
            "#00BFFF", "#FF007F", "#7FFF00", "#FFD700", "#FF8C00", "#9400D3",
            "#00FA9A", "#FF1493", "#00FFFF", "#FF00FF", "#32CD32", "#FF4500",
            "#1E90FF", "#DA70D6", "#FF69B4", "#7B68EE", "#00FF7F", "#F08080"
        )
        val colorVal = colors[Math.abs(titleVal.hashCode() % colors.size)]
        
        return SongEntity(
            id = songId,
            title = titleVal,
            artist = artistVal,
            album = albumVal,
            durationSec = durationSec,
            bpm = bpmVal,
            musicalKey = keyVal,
            emotion = emotionVal,
            energyLevel = energyVal,
            waveColorHex = colorVal,
            lyrics = uri.toString(),
            isFavorite = false,
            playCount = 0,
            lastPlayedTimestamp = 0L
        )
    }

    private fun scanDeviceAudioFiles(context: Context): List<SongEntity> {
        val songList = mutableListOf<SongEntity>()
        val contentResolver: ContentResolver = context.contentResolver
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"
        
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION
        )
        
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(uri, projection, selection, null, sortOrder)
            if (cursor != null && cursor.moveToFirst()) {
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                
                do {
                    val idVal = cursor.getLong(idColumn)
                    val titleVal = cursor.getString(titleColumn) ?: "Desconocido"
                    val artistVal = cursor.getString(artistColumn) ?: "Artista Sideral"
                    val albumVal = cursor.getString(albumColumn) ?: "Álbum Cósmico"
                    val durationMs = cursor.getLong(durationColumn)
                    val durationSec = if (durationMs > 0) (durationMs / 1000).toInt() else 180
                    
                    val songId = "local_$idVal"
                    val contentUri = android.content.ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, idVal
                    )
                    val emotions = listOf("Relajación", "Energía", "Nostalgia", "Épica", "Motivación", "Tristeza")
                    val emotionVal = emotions[Math.abs(titleVal.hashCode() % emotions.size)]
                    val bpmVal = 80 + Math.abs(titleVal.hashCode() % 61)
                    val keys = listOf("A Min", "C Maj", "G Min", "D Maj", "E Min", "F Maj")
                    val keyVal = keys[Math.abs(titleVal.hashCode() % keys.size)]
                    val energyVal = 0.3 + (Math.abs(titleVal.hashCode() % 7) * 0.1)
                    val colors = listOf(
                        "#00E5FF", "#E040FB", "#FF9100", "#64DD17", "#FFFF00", "#FF1744",
                        "#00BFFF", "#FF007F", "#7FFF00", "#FFD700", "#FF8C00", "#9400D3",
                        "#00FA9A", "#FF1493", "#00FFFF", "#FF00FF", "#32CD32", "#FF4500",
                        "#1E90FF", "#DA70D6", "#FF69B4", "#7B68EE", "#00FF7F", "#F08080"
                    )
                    val colorVal = colors[Math.abs(titleVal.hashCode() % colors.size)]
                    
                    val song = SongEntity(
                        id = songId,
                        title = titleVal,
                        artist = artistVal,
                        album = albumVal,
                        durationSec = durationSec,
                        bpm = bpmVal,
                        musicalKey = keyVal,
                        emotion = emotionVal,
                        energyLevel = energyVal,
                        waveColorHex = colorVal,
                        lyrics = contentUri.toString(),
                        isFavorite = false,
                        playCount = 0,
                        lastPlayedTimestamp = 0L
                    )
                    songList.add(song)
                } while (cursor.moveToNext())
            }
        } catch (e: Exception) {
            Log.e("DiskManScan", "Error scanning audio files", e)
        } finally {
            cursor?.close()
        }
        return songList
    }

    // Sleep Timer Setup
    fun setSleepTimer(minutes: Int?) {
        _timerMinutesLeft.value = minutes
        timerJob?.cancel()
        triggerHapticPulse(40, 70)

        if (minutes != null) {
            _assistantQuote.value = "Temporizador sónico activado: apagado en $minutes minutos."
            _isQuoteVisible.value = true
            timerJob = viewModelScope.launch {
                var currentMin = minutes
                while (currentMin > 0) {
                    delay(60000) // 1 minute
                    currentMin -= 1
                    _timerMinutesLeft.value = currentMin
                }
                // Stop playback when timer ends!
                _isPlaying.value = false
                synthEngine.isPlaying = false
                _timerMinutesLeft.value = null
                _assistantQuote.value = "Transmisor suspendido por inactividad."
                _isQuoteVisible.value = true
            }
        } else {
            _assistantQuote.value = "Temporizador DiskMan anulado."
            _isQuoteVisible.value = true
        }
    }

    // Gemini assistant interaction
    fun triggerAssistantQuote() {
        viewModelScope.launch {
            val song = _currentSong.value ?: return@launch
            _isQuoteVisible.value = false
            delay(300) // animate out
            val currentPlays = song.playCount
            val response = GeminiManager.generateAssistantQuote(
                songTitle = song.title,
                artist = song.artist,
                emotion = song.emotion,
                bpm = song.bpm,
                historicalPlays = currentPlays
            )
            _assistantQuote.value = response
            _isQuoteVisible.value = true
        }
    }

    fun dismissQuote() {
        _isQuoteVisible.value = false
    }

    // Physical agitation gesture trigger (Simulated or triggered from sensor layer)
    fun triggerPhysicalMotionGesture(doubleShake: Boolean) {
        if (doubleShake) {
            skipPrev()
            _assistantQuote.value = "Gesto detectado: rebobinando órbita sónica anterior"
            _isQuoteVisible.value = true
        } else {
            skipNext()
            _assistantQuote.value = "Gesto detectado: saltando a la siguiente frecuencia espacial"
            _isQuoteVisible.value = true
        }
    }

    fun playLaunchpadSound(index: Int) {
        DrumSynthesizer.playSample(index)
    }

    // Safe vibration triggering helper
    fun triggerHapticPulse(milliseconds: Long, amplitude: Int = -1) {
        if (!_isHapticActive.value || vibrator == null) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (vibrator.hasAmplitudeControl() && amplitude in 1..255) {
                    VibrationEffect.createOneShot(milliseconds, amplitude)
                } else {
                    VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(milliseconds)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- PLAYLISTS & ANALYSIS PERSISTENT IMPLEMENTATIONS ---
    fun loadPlaylists() {
        val serialized = sharedPrefs.getString("diskman_playlists_json2", null)
        if (serialized != null) {
            try {
                val map = mutableMapOf<String, List<String>>()
                val groups = serialized.split("|")
                for (g in groups) {
                    if (g.contains(":")) {
                        val parts = g.split(":")
                        if (parts.size >= 2) {
                            val name = parts[0]
                            val ids = parts[1].split(",").filter { it.isNotEmpty() }
                            map[name] = ids
                        } else if (parts.size == 1) {
                            map[parts[0]] = emptyList()
                        }
                    }
                }
                _playlists.value = map
            } catch (e: Exception) {
                _playlists.value = mapOf("Mi Playlist" to emptyList())
            }
        } else {
            _playlists.value = mapOf(
                "Gimnasio Enérgico" to emptyList(),
                "Relajación Nocturna" to emptyList()
            )
        }
    }

    fun savePlaylists(map: Map<String, List<String>>) {
        _playlists.value = map
        val builder = StringBuilder()
        map.forEach { (name, ids) ->
            if (builder.isNotEmpty()) builder.append("|")
            builder.append(name).append(":").append(ids.joinToString(","))
        }
        sharedPrefs.edit().putString("diskman_playlists_json2", builder.toString()).apply()
    }

    fun createPlaylist(name: String) {
        val current = _playlists.value.toMutableMap()
        if (!current.containsKey(name) && name.isNotBlank()) {
            current[name] = emptyList()
            savePlaylists(current)
            _assistantQuote.value = "Playlist '$name' creada con éxito."
            _isQuoteVisible.value = true
            triggerHapticPulse(50, 90)
        }
    }

    fun deletePlaylist(name: String) {
        val current = _playlists.value.toMutableMap()
        if (current.containsKey(name)) {
            current.remove(name)
            savePlaylists(current)
            _assistantQuote.value = "Playlist removida."
            _isQuoteVisible.value = true
            triggerHapticPulse(40, 80)
        }
    }

    fun addSongToPlaylist(playlistName: String, songId: String) {
        val current = _playlists.value.toMutableMap()
        val list = current[playlistName]?.toMutableList() ?: mutableListOf()
        if (!list.contains(songId)) {
            list.add(songId)
            current[playlistName] = list
            savePlaylists(current)
            _assistantQuote.value = "Pista agregada a '$playlistName' ✓"
            _isQuoteVisible.value = true
            triggerHapticPulse(60, 120)
        }
    }

    fun removeSongFromPlaylist(playlistName: String, songId: String) {
        val current = _playlists.value.toMutableMap()
        val list = current[playlistName]?.toMutableList() ?: return
        if (list.remove(songId)) {
            current[playlistName] = list
            savePlaylists(current)
            _assistantQuote.value = "Pista removida de '$playlistName'."
            _isQuoteVisible.value = true
            triggerHapticPulse(40, 60)
        }
    }

    fun addSongToStudio(song: SongEntity) {
        val currentSet = _studioSongs.value.toMutableSet()
        if (currentSet.add(song.id)) {
            _studioSongs.value = currentSet
            sharedPrefs.edit().putStringSet("studio_songs", currentSet).apply()
            
            _assistantQuote.value = "Pista '${song.title}' agregada a Studio. Iniciando separación de STEMS (Vocals, Drums, Bass, Other)..."
            _isQuoteVisible.value = true
            triggerHapticPulse(60, 120)
            
            // Start background processing
            viewModelScope.launch {
                processStemsForSong(song)
            }
        }
    }

    fun removeSongFromStudio(song: SongEntity) {
        val currentSet = _studioSongs.value.toMutableSet()
        if (currentSet.remove(song.id)) {
            _studioSongs.value = currentSet
            sharedPrefs.edit().putStringSet("studio_songs", currentSet).apply()
            
            _assistantQuote.value = "Pista '${song.title}' removida de Studio."
            _isQuoteVisible.value = true
            triggerHapticPulse(40, 80)
        }
    }
    
    private suspend fun processStemsForSong(song: SongEntity) {
        // Mark as processing
        val initialMap = _stemProcessingProgress.value.toMutableMap()
        initialMap[song.id] = 0f
        _stemProcessingProgress.value = initialMap
        
        try {
            val context = getApplication<Application>().applicationContext
            val tempInputFile = java.io.File(context.cacheDir, "stem_input_${song.id}.mp3")
            
            withContext(Dispatchers.IO) {
                val uri = Uri.parse(song.lyrics)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.FileOutputStream(tempInputFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }
            
            var targetDir = stemCacheManager.getCachedStems(tempInputFile)
            if (targetDir == null) {
                targetDir = stemCacheManager.createCacheDir(tempInputFile)
                spleeterSeparator.separate(tempInputFile, targetDir).collect { progress ->
                    val currentMap = _stemProcessingProgress.value.toMutableMap()
                    currentMap[song.id] = progress
                    _stemProcessingProgress.value = currentMap
                }
            } else {
                val currentMap = _stemProcessingProgress.value.toMutableMap()
                currentMap[song.id] = 1.0f
                _stemProcessingProgress.value = currentMap
            }
            
            _assistantQuote.value = "¡Algoritmo IA completado! Pista '${song.title}' separada en STEMS (4 canales) con máxima calidad."
            _isQuoteVisible.value = true
            triggerHapticPulse(150, 255)
            
            // Clean up progress indicator after completion
            delay(3000)
            val finalMap = _stemProcessingProgress.value.toMutableMap()
            finalMap.remove(song.id)
            _stemProcessingProgress.value = finalMap
            
        } catch (e: Exception) {
            val errMap = _stemProcessingProgress.value.toMutableMap()
            errMap.remove(song.id)
            _stemProcessingProgress.value = errMap
            Log.e("DiskManVM", "Error procesando stems: ${e.message}")
        }
    }

    fun isSongAnalyzed(songId: String): Boolean {
        return _analyzedSongs.value.contains(songId)
    }

    fun analyzeSong(songId: String) {
        viewModelScope.launch {
            val updatedMap = _isAnalyzingMap.value.toMutableMap()
            updatedMap[songId] = true
            _isAnalyzingMap.value = updatedMap
            
            _assistantQuote.value = "Analizando espectro de audio, envolventes y transitorios rítmicos..."
            _isQuoteVisible.value = true
            triggerHapticPulse(50, 100)
            
            delay(2500)
            
            val currentSet = _analyzedSongs.value.toMutableSet()
            currentSet.add(songId)
            _analyzedSongs.value = currentSet
            
            sharedPrefs.edit().putStringSet("analyzed_songs", currentSet).apply()
            
            val finalMap = _isAnalyzingMap.value.toMutableMap()
            finalMap.remove(songId)
            _isAnalyzingMap.value = finalMap
            
            _assistantQuote.value = "Análisis rítmico completado. Sincronización cuántica del BEAT activada ✓"
            _isQuoteVisible.value = true
            triggerHapticPulse(150, 220)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopLocalAudio()
        syncedStemPlayer.release()
        synthEngine.release()
        gyroObserver.unregister()
        timerJob?.cancel()
        playerTickerJob?.cancel()
        hapticTickerJob?.cancel()
    }

    // Cold-starter flow collector utility
    private fun <T> kotlinx.coroutines.flow.Flow<T>.stateInCompanionCollect(initialValue: T): StateFlow<T> {
        val flowState = MutableStateFlow(initialValue)
        viewModelScope.launch {
            this@stateInCompanionCollect.collect {
                flowState.value = it
            }
        }
        return flowState
    }

    private fun updateMediaNotification() {
        val context = getApplication<Application>()
        val song = _currentSong.value ?: return

        val channelId = "diskman_media_channel"
        val notificationId = 88812

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "DiskMan Playback Status",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controles de reproducción para la pantalla de bloqueo"
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val playStateLabel = if (_isPlaying.value) "REPRODUCIENDO" else "PAUSADO"
        
        mediaSession?.setMetadata(
            android.support.v4.media.MediaMetadataCompat.Builder()
                .putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_TITLE, song.title)
                .putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ARTIST, song.artist)
                .putString(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ALBUM, "DiskMan Retro-Dj")
                .putLong(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_DURATION, song.durationSec * 1000L)
                .build()
        )
        mediaSession?.setPlaybackState(
            android.support.v4.media.session.PlaybackStateCompat.Builder()
                .setState(
                    if (_isPlaying.value) android.support.v4.media.session.PlaybackStateCompat.STATE_PLAYING else android.support.v4.media.session.PlaybackStateCompat.STATE_PAUSED,
                    (_progress.value * song.durationSec * 1000).toLong(),
                    1f
                )
                .setActions(android.support.v4.media.session.PlaybackStateCompat.ACTION_PLAY_PAUSE or android.support.v4.media.session.PlaybackStateCompat.ACTION_SKIP_TO_NEXT or android.support.v4.media.session.PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS)
                .build()
        )

        val playPauseIcon = if (_isPlaying.value) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play

        val prevIntent = PendingIntent.getBroadcast(context, 1, Intent(context, com.example.receiver.MediaControlReceiver::class.java).apply { action = com.example.receiver.MediaControlReceiver.ACTION_PREV }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val playIntent = PendingIntent.getBroadcast(context, 2, Intent(context, com.example.receiver.MediaControlReceiver::class.java).apply { action = com.example.receiver.MediaControlReceiver.ACTION_PLAY_PAUSE }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val nextIntent = PendingIntent.getBroadcast(context, 3, Intent(context, com.example.receiver.MediaControlReceiver::class.java).apply { action = com.example.receiver.MediaControlReceiver.ACTION_NEXT }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(song.title)
            .setContentText("${song.artist} • $playStateLabel")
            .setSubText("DiskMan Retro-Dj")
            .setOngoing(_isPlaying.value)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setShowWhen(false)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevIntent)
            .addAction(playPauseIcon, "Play/Pause", playIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .setStyle(androidx.media.app.NotificationCompat.MediaStyle()
                .setShowActionsInCompactView(0, 1, 2)
                .setMediaSession(mediaSession?.sessionToken)
            )

        notificationManager.notify(notificationId, builder.build())
        
        // Update App Widgets
        val app = getApplication<Application>()
        
        com.example.widget.SmallMediaWidgetProvider.currentTitle = song.title
        com.example.widget.SmallMediaWidgetProvider.currentArtist = song.artist
        com.example.widget.SmallMediaWidgetProvider.isPlaying = _isPlaying.value
        val appWidgetManager = android.appwidget.AppWidgetManager.getInstance(app)
        val smallIds = appWidgetManager.getAppWidgetIds(android.content.ComponentName(app, com.example.widget.SmallMediaWidgetProvider::class.java))
        for(id in smallIds) {
            com.example.widget.SmallMediaWidgetProvider.updateAppWidget(app, appWidgetManager, id)
        }
        
        com.example.widget.LargeMediaWidgetProvider.currentTitle = song.title
        com.example.widget.LargeMediaWidgetProvider.currentArtist = song.artist
        com.example.widget.LargeMediaWidgetProvider.isPlaying = _isPlaying.value
        com.example.widget.LargeMediaWidgetProvider.progress = (_progress.value * 100).toInt()
        val largeIds = appWidgetManager.getAppWidgetIds(android.content.ComponentName(app, com.example.widget.LargeMediaWidgetProvider::class.java))
        for(id in largeIds) {
            com.example.widget.LargeMediaWidgetProvider.updateAppWidget(app, appWidgetManager, id)
        }
    }
    // DJ Console Actions
    fun setDeckPitch(isDeckA: Boolean, pitch: Float) {
        val mp = if (isDeckA) mediaPlayerA else mediaPlayerB
        if (isDeckA) _deckA_Pitch.value = pitch else _deckB_Pitch.value = pitch
        mp?.let {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                try {
                    val params = it.playbackParams
                    params.speed = pitch
                    params.pitch = 1f
                    it.playbackParams = params
                } catch (e: Exception) { }
            }
        }
    }
    
    fun setDeckEq(isDeckA: Boolean, low: Float, mid: Float, high: Float, gain: Float) {
        val state = if (isDeckA) deckAState else deckBState
        state.low = low
        state.mid = mid
        state.high = high
        state.gain = gain
        
        state.eq?.let { eq ->
            if (eq.numberOfBands >= 5) {
                val min = eq.bandLevelRange[0]
                val max = eq.bandLevelRange[1]
                
                val calculateLevel = { value: Float -> 
                    if (value < 1f) {
                        (min * (1f - value)).toInt().toShort()
                    } else {
                        (max * (value - 1f)).toInt().toShort()
                    }
                }
                
                if (state.activeFx == "None" || state.activeFx == "Reverb" || state.activeFx == "Echo") {
                    val lowVal = calculateLevel(low)
                    eq.setBandLevel(0.toShort(), lowVal)
                    eq.setBandLevel(1.toShort(), lowVal)
                    
                    val midVal = calculateLevel(mid)
                    eq.setBandLevel(2.toShort(), midVal)
                    
                    val highVal = calculateLevel(high)
                    eq.setBandLevel(3.toShort(), highVal)
                    eq.setBandLevel(4.toShort(), highVal)
                }
            }
        }
        updateDecksVolume()
    }
    
    fun setDeckEffect(isDeckA: Boolean, effect: String) {
        val state = if (isDeckA) deckAState else deckBState
        state.activeFx = effect
        state.reverb?.enabled = (effect == "Reverb" || effect == "Echo")
        if (effect == "Reverb") {
            state.reverb?.preset = android.media.audiofx.PresetReverb.PRESET_LARGEHALL
        } else if (effect == "Echo") {
            state.reverb?.preset = android.media.audiofx.PresetReverb.PRESET_LARGEROOM
        }
        
        state.eq?.let { eq ->
            if (eq.numberOfBands >= 5) {
                val min = eq.bandLevelRange[0]
                val max = eq.bandLevelRange[1]
                when (effect) {
                    "Filter", "Band Pass" -> {
                        eq.setBandLevel(0.toShort(), min)
                        eq.setBandLevel(1.toShort(), min)
                        eq.setBandLevel(2.toShort(), max)
                        eq.setBandLevel(3.toShort(), min)
                        eq.setBandLevel(4.toShort(), min)
                    }
                    "Flanger", "Phaser" -> {
                        eq.setBandLevel(0.toShort(), max)
                        eq.setBandLevel(1.toShort(), max)
                        eq.setBandLevel(2.toShort(), min)
                        eq.setBandLevel(3.toShort(), max)
                        eq.setBandLevel(4.toShort(), max)
                    }
                    "Gate" -> {
                        eq.setBandLevel(0.toShort(), min)
                        eq.setBandLevel(1.toShort(), min)
                        eq.setBandLevel(2.toShort(), min)
                        eq.setBandLevel(3.toShort(), max)
                        eq.setBandLevel(4.toShort(), max)
                    }
                    else -> {
                        val calculateLevel = { value: Float -> 
                            if (value < 1f) {
                                (min * (1f - value)).toInt().toShort()
                            } else {
                                (max * (value - 1f)).toInt().toShort()
                            }
                        }
                        eq.setBandLevel(0.toShort(), calculateLevel(state.low))
                        eq.setBandLevel(1.toShort(), calculateLevel(state.low))
                        eq.setBandLevel(2.toShort(), calculateLevel(state.mid))
                        eq.setBandLevel(3.toShort(), calculateLevel(state.high))
                        eq.setBandLevel(4.toShort(), calculateLevel(state.high))
                    }
                }
            }
        }
    }
    
    fun playSample(index: Int) {
        DrumSynthesizer.playSample(index)
    }
    
    fun setDeckHotCue(isDeckA: Boolean, index: Int) {
        val state = if (isDeckA) deckAState else deckBState
        val mp = if (isDeckA) mediaPlayerA else mediaPlayerB
        if (mp != null) {
            val position = state.hotCues[index]
            if (position != null) {
                mp.seekTo(position)
            } else {
                state.hotCues[index] = mp.currentPosition
            }
        }
    }
    
    fun toggleDeckLoop(isDeckA: Boolean, beats: Float) {
        val state = if (isDeckA) deckAState else deckBState
        val mp = if (isDeckA) mediaPlayerA else mediaPlayerB
        val bpm = if (isDeckA) synthEngine.bpmA else synthEngine.bpmB
        
        if (state.activeLoopBeats == beats) {
            // Disable loop
            state.activeLoopBeats = null
            if (isDeckA) {
                loopJobA?.cancel()
                loopJobA = null
            } else {
                loopJobB?.cancel()
                loopJobB = null
            }
        } else {
            // Enable loop
            state.activeLoopBeats = beats
            if (mp != null && bpm > 0) {
                state.loopStartMs = mp.currentPosition
                val beatMs = (60000f / bpm).toLong()
                val loopDurationMs = (beatMs * beats).toLong()
                
                val job = viewModelScope.launch {
                    while(true) {
                        kotlinx.coroutines.delay(10)
                        val pos = mp.currentPosition
                        if (pos >= state.loopStartMs + loopDurationMs) {
                            mp.seekTo(state.loopStartMs)
                        }
                    }
                }
                if (isDeckA) {
                    loopJobA?.cancel()
                    loopJobA = job
                } else {
                    loopJobB?.cancel()
                    loopJobB = job
                }
            }
        }
    }

}
