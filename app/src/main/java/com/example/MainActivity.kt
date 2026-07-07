package com.example

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import androidx.activity.enableEdgeToEdge
import android.content.pm.ActivityInfo
import android.app.Activity
import androidx.annotation.DrawableRes
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ForwardToInbox
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.BuildConfig
import com.example.data.api.GeminiManager
import com.example.data.database.SongEntity
import com.example.data.sensor.ParallaxOffset
import com.example.ui.components.MainVisualizerSelector
import com.example.ui.components.ListSection
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.DiskManViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.*

typealias BoxStroke = BorderStroke

class MainActivity : ComponentActivity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var diskManViewModel: DiskManViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()

        // Register accelerometer sensor for physical agitation shake-to-skip features
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }

        setContent {
            MyApplicationTheme(dynamicColor = false) {
                val vm: DiskManViewModel = viewModel()
                diskManViewModel = vm

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Black
                ) {
                    DiskManApp(viewModel = vm)
                }
            }
        }
    }

    // --- Gesture Shake Skip Logic ---
    private var lastShakeTime: Long = 0
    private var shakeCount = 0
    private var lastX = 0f
    private var lastY = 0f
    private var lastZ = 0f

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]

            val now = System.currentTimeMillis()
            if ((now - lastShakeTime) > 400) {
                val diffX = x - lastX
                val diffY = y - lastY
                val diffZ = z - lastZ
                val speed = sqrt(diffX * diffX + diffY * diffY + diffZ * diffZ) / (now - lastShakeTime) * 10000

                // Shake detection threshold
                if (speed > 800) {
                    shakeCount++
                    lastShakeTime = now
                    if (shakeCount >= 2) {
                        // Double shake skip previous track
                        diskManViewModel?.triggerPhysicalMotionGesture(doubleShake = true)
                        shakeCount = 0
                    } else {
                        // Single shake skip next track
                        diskManViewModel?.triggerPhysicalMotionGesture(doubleShake = false)
                    }
                }
            }
            lastX = x
            lastY = y
            lastZ = z
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onDestroy() {
        super.onDestroy()
        sensorManager.unregisterListener(this)
    }
}

// Custom prompt querying directly to Gemini API
suspend fun queryCustomAssistant(query: String): String = withContext(Dispatchers.IO) {
    val apiKey = try {
        BuildConfig.GEMINI_API_KEY
    } catch (e: Exception) {
        ""
    }

    if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
        return@withContext listOf(
            "Comprendo tu pregunta. Calibrando transistores en la órbita de este ritmo.",
            "La consulta resuena en mi módulo sintético... respuesta minimalista guardada.",
            "La pureza de Braun sintoniza de forma óptima con tu búsqueda.",
            "Frecuencia reajustada. Menos ruido, más precisión musical.",
            "Esa pregunta distorsiona sutilmente la geometría de mis circuitos lógicos."
        ).random()
    }

    val finalPrompt = "El usuario del reproductor de sonido DiskMan pregunta: '$query'. Responde como DiskMan, el asistente inteligente y minimalista integrado de Braun/Apple. Sé ultra cortés, breve (máximo 12 palabras), sutil y sofisticado en español. No uses emojis."
    try {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        val jsonBody = JSONObject().apply {
            val contentsArr = JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", finalPrompt)
                        })
                    })
                })
            }
            put("contents", contentsArr)
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.7)
                put("maxOutputTokens", 60)
            })
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = jsonBody.toString().toRequestBody(mediaType)
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey")
            .post(requestBody)
            .build()

        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val bodyStr = response.body?.string() ?: ""
                val jsonResponse = JSONObject(bodyStr)
                val candidates = jsonResponse.optJSONArray("candidates")
                val quote = candidates?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")?.trim() ?: "Frecuencia sintonizada exitosamente."
                quote.replace("\"", "").replace("«", "").replace("»", "")
            } else {
                "Conexión espacial suspendida."
            }
        }
    } catch (e: Exception) {
        "Resonancia estelar temporalmente inaccesible."
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiskManApp(viewModel: DiskManViewModel) {
    val coroutineScope = rememberCoroutineScope()
    val songs by viewModel.songs.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val progressState by viewModel.progress.collectAsState()
    val activeSection by viewModel.currentSection.collectAsState()
    val activeVisualizer by viewModel.activeVisualizer.collectAsState()
    val isImmersiveMode by viewModel.isImmersiveMode.collectAsState()

    val context = LocalContext.current
    
    val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        "android.permission.READ_MEDIA_AUDIO"
    } else {
        "android.permission.READ_EXTERNAL_STORAGE"
    }
    val hasPermission = ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED
    
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.silentScanDeviceAudio(context)
        }
    }

    LaunchedEffect(Unit) {
        if (hasPermission) {
            viewModel.silentScanDeviceAudio(context)
        }
    }

    val contextForRotation = context
    LaunchedEffect(isImmersiveMode, activeSection) {
        val activity = contextForRotation as? Activity
        activity?.let {
            val insetsController = androidx.core.view.WindowCompat.getInsetsController(it.window, it.window.decorView)
            val isFullScreen = activeSection == "DJ" || isImmersiveMode
            
            if (isFullScreen) {
                insetsController.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            } else {
                insetsController.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    val isDjMode by viewModel.isDjModeActive.collectAsState()
    val elapsedSeconds by viewModel.elapsedTimeSec.collectAsState()
    val gyroOffset by viewModel.parallaxOffset.collectAsState()
    val introActive by viewModel.introActive.collectAsState()
    val welcomeBackActive by viewModel.welcomeBackActive.collectAsState()
    val ambientMode by viewModel.ambientMode.collectAsState()

    // Control Settings State
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var queryDialogOpen by remember { mutableStateOf(false) }
    var userQueryText by remember { mutableStateOf("") }
    var assistantResponseText by remember { mutableStateOf("") }
    var assistantIsLoading by remember { mutableStateOf(false) }

    // Sleep Timer Left
    val timerMinsLeft by viewModel.timerMinutesLeft.collectAsState()

    // Assistant quotes state
    val quoteTxt by viewModel.assistantQuote.collectAsState()
    val quoteVisible by viewModel.isQuoteVisible.collectAsState()

    // Active visual filters based on emotions
    var selectedEmotionFilter by remember { mutableStateOf<String?>(null) }
    val filteredSongs = remember(songs, selectedEmotionFilter) {
        if (selectedEmotionFilter == null) songs else songs.filter { it.emotion == selectedEmotionFilter }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (!isImmersiveMode && activeSection != "DJ" && activeSection != "Studio") {
                DiskManBottomNavigation(
                    activeSection = activeSection,
                    onSectionSelected = {
                        viewModel.setSection(it)
                        selectedEmotionFilter = null
                    }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(paddingValues)
        ) {
            if (activeSection != "Player") {
                // Ambient moving wave glow layout
                SleekBackgroundGlow()

                // Dynamic cosmic weather effects backdrop
                AmbientBackdropEffects(ambientMode = ambientMode)

                // Ambient stars parallax background
                BackgroundStarsParallax(offset = gyroOffset)

                // Dynamic emotional mood lighting backdrop (subtle blur gradients)
                selectedEmotionFilter?.let { emotion ->
                    MoodFlickerOverlay(emotion = emotion)
                }
            } else {
                // Pure deep OLED black background for canonical player
                Box(modifier = Modifier.fillMaxSize().background(Color.Black))
            }

            // Screen layout routing
            Crossfade(targetState = activeSection, animationSpec = tween(500), label = "SectionNavigation") { section ->
                when (section) {
                    "Player" -> {
                        PlayerSection(
                            viewModel = viewModel,
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            progressState = progressState,
                            activeVisualizer = activeVisualizer,
                            isImmersiveMode = isImmersiveMode,
                            elapsedSeconds = elapsedSeconds,
                            gyroOffset = gyroOffset,
                            onToggleSettings = { showSettingsSheet = true }
                        )
                    }
                    "Universe" -> {
                        UniverseSection(
                            songs = songs,
                            currentSong = currentSong,
                            onSongSelect = { viewModel.setSong(it) },
                            viewModel = viewModel
                        )
                    }
                    "Lista" -> {
                        ListSection(
                            songs = songs,
                            viewModel = viewModel
                        )
                    }
                    "Stats" -> {
                        StatsSection(
                            viewModel = viewModel,
                            historyMap = emptyList(), // populated in history
                            onToggleSettings = { showSettingsSheet = true },
                            onToggleEq = { showEqualizerSheet = true }
                        )
                    }
                    "DJ" -> {
                        com.example.ui.components.DjConsoleSection(viewModel = viewModel)
                    }
                    "Studio" -> {
                        com.example.ui.components.StudioSection(viewModel = viewModel)
                    }
                }
            }

            // Invisible assistant floatable text box (shown if configured visible)
            // (Removed as requested)

            // Floating Active Sleep Timer Tag
            timerMinsLeft?.let { mins ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                        .background(Color(0xFF882200).copy(alpha = 0.52f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "SLEEP TIMER: ${mins}m",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Floating mini player if not on Player section or DJ section
            if (activeSection != "Player" && activeSection != "DJ" && activeSection != "Studio" && currentSong != null && !isImmersiveMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    MiniPlayerFloating(
                        currentSong = currentSong!!,
                        isPlaying = isPlaying,
                        progress = progressState,
                        onExpand = { viewModel.setSection("Player") },
                        onTogglePlay = { viewModel.togglePlay() }
                    )
                }
            }

            // Extreme-speed sleek intro animation sequencer
            if (introActive) {
                DiskManIntroOverlay {
                    viewModel.setIntroActive(false)
                }
            }

            // Easter Egg Dancer overlay
            val showEasterEggDancer by viewModel.showEasterEggDancer.collectAsState()
            if (showEasterEggDancer) {
                com.example.ui.components.RetroDancerEasterEgg()
            }

        }
    }

    // Welcome Back Orbital dialog
    // (Removed as requested)

    // --- Interactive Gemini Query Dialog Overlay ---
    if (queryDialogOpen) {
        AlertDialog(
            onDismissRequest = { queryDialogOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = true),
            containerColor = Color(0xFF0C0C0C),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.border(0.8.dp, Color(0xFF444444), RoundedCornerShape(16.dp)),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Gemini AI",
                        tint = Color(0xFF00FFCC),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DISKMAN COMPANION IA",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.SansSerif
                    )
                }
            },
            text = {
                Column {
                    Text(
                        text = "Escribe una consulta de melodía espacial, estado de ánimo o comando de sintonización:",
                        color = Color(0xFF999999),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = userQueryText,
                        onValueChange = { userQueryText = it },
                        textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 13.sp),
                        placeholder = { Text("Ej: pon algo melancólico con ritmo lento...", color = Color(0xFF555555), fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFFE5E5E5),
                            unfocusedBorderColor = Color(0xFF222222),
                            focusedContainerColor = Color(0xFF050505),
                            unfocusedContainerColor = Color(0xFF050505),
                            cursorColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("user_query_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (assistantIsLoading) {
                        CircularProgressIndicator(
                            color = Color(0xFFFF5500),
                            modifier = Modifier
                                .size(24.dp)
                                .align(Alignment.CenterHorizontally)
                        )
                    } else if (assistantResponseText.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF050505)),
                            border = BorderStroke(1f.dp, Color(0xFF222222)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "RESPUESTA:",
                                    color = Color(0xFFFF5500),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = assistantResponseText,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (userQueryText.trim().isNotEmpty()) {
                            assistantIsLoading = true
                            coroutineScope.launch {
                                val reply = queryCustomAssistant(userQueryText)
                                assistantResponseText = reply
                                assistantIsLoading = false

                                // If user query matched some special filter tags, we apply them dynamically!
                                val queryLower = userQueryText.lowercase()
                                if (queryLower.contains("triste") || queryLower.contains("lluvia") || queryLower.contains("melancol") || queryLower.contains("sad")) {
                                    selectedEmotionFilter = "Tristeza"
                                } else if (queryLower.contains("epic") || queryLower.contains("grandioso") || queryLower.contains("película")) {
                                    selectedEmotionFilter = "Epica"
                                } else if (queryLower.contains("energ") || queryLower.contains("power") || queryLower.contains("fuego")) {
                                    selectedEmotionFilter = "Energia"
                                } else if (queryLower.contains("nostalg") || queryLower.contains("retro") || queryLower.contains("recuerdo")) {
                                    selectedEmotionFilter = "Nostalgia"
                                } else if (queryLower.contains("paz") || queryLower.contains("zen") || queryLower.contains("relaj") || queryLower.contains("chill")) {
                                    selectedEmotionFilter = "Relajacion"
                                } else if (queryLower.contains("motiv") || queryLower.contains("gimnasio") || queryLower.contains("correr")) {
                                    selectedEmotionFilter = "Motivacion"
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("send_query_button")
                ) {
                    Text("CONSULTAR", color = Color(0xFFFF5500), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { queryDialogOpen = false }) {
                    Text("CERRAR", color = Color(0xFF666666))
                }
            }
        )
    }

    // --- Bottom Settings Drawer Sheet (Sleep Timer, visually settings, etc.) ---
    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = Color(0xFF080808),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFF333333)) }
        ) {
            SettingsControlDrawer(
                viewModel = viewModel,
                onClose = { showSettingsSheet = false }
            )
        }
    }

    // --- Equalizer Drawer Sheet ---
    if (showEqualizerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showEqualizerSheet = false },
            containerColor = Color(0xFF080808),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFF333333)) }
        ) {
            EqualizerControlDrawer(
                viewModel = viewModel,
                onClose = { showEqualizerSheet = false }
            )
        }
    }
}

// Bottom Menu selection bar
@Composable
fun DiskManBottomNavigation(
    activeSection: String,
    onSectionSelected: (String) -> Unit
) {
    val items = listOf(
        Triple("Player", "REPRODUCTOR", Icons.Default.MusicNote),
        Triple("Universe", "UNIVERSO", Icons.Default.Explore),
        Triple("Stats", "MÉTRICAS", Icons.Default.TrendingUp)
    )

    Column {
        HorizontalDivider(color = Color(0xFF151515), thickness = 0.8.dp)
        NavigationBar(
            containerColor = Color(0xFF030303),
            tonalElevation = 0.dp,
            modifier = Modifier.height(68.dp)
        ) {
            items.forEach { (section, label, icon) ->
                val selected = activeSection == section
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSectionSelected(section) },
                    icon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    label = {
                        Text(
                            text = label,
                            fontSize = 8.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            fontFamily = FontFamily.SansSerif
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        unselectedIconColor = Color(0xFF555555),
                        selectedTextColor = Color.White,
                        unselectedTextColor = Color(0xFF555555),
                        indicatorColor = Color(0xFF1E1E1E)
                    ),
                    modifier = Modifier.testTag("section_${section.lowercase()}_tab")
                )
            }
        }
    }
}

// -------------------------------------------------------------
// PLAYER SECTION: Standard Playing console
// -------------------------------------------------------------
@Composable
fun SpaceRippleBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    baseColor: Color = Color(0xFF00FFCC),
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val ripples = remember { mutableStateListOf<Long>() }

    LaunchedEffect(isPressed) {
        if (isPressed) ripples.add(System.currentTimeMillis())
    }

    Box(
        modifier = modifier
            .clickable(
                interactionSource = interactionSource,
                indication = null, // Custom indication
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        ripples.toList().forEach { startTime ->
            val anim = remember { Animatable(0f) }
            LaunchedEffect(startTime) {
                anim.animateTo(1f, animationSpec = tween(1200, easing = LinearOutSlowInEasing))
                ripples.remove(startTime)
            }
            if (anim.value < 1f) {
                val scale = 1f + anim.value * 3.5f
                val alpha = (1f - anim.value) * 0.8f
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .scale(scale)
                        .border(1.dp, baseColor.copy(alpha = alpha), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .scale(scale * 1.2f)
                        .border(0.5.dp, baseColor.copy(alpha = alpha * 0.5f), CircleShape)
                )
            }
        }
        content()
    }
}

@Composable
fun PlayerSection(
    viewModel: DiskManViewModel,
    currentSong: SongEntity?,
    isPlaying: Boolean,
    progressState: Float,
    activeVisualizer: String,
    isImmersiveMode: Boolean,
    elapsedSeconds: Int,
    gyroOffset: ParallaxOffset,
    onToggleSettings: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var showVisualizerMenu by remember { mutableStateOf(false) }

    val sparkTransition = rememberInfiniteTransition(label = "sparks")
    val sparkPhase by sparkTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkPhase"
    )

    val sparks = remember {
        List(45) { // increased count for more visibility
            floatArrayOf(
                Math.random().toFloat(), // 0: Start X relative [0, 1]
                (Math.random().toFloat() - 0.5f) * 12f, // 1: Y offset
                Math.random().toFloat() * 1.8f + 0.5f, // 2: Speed multiplier
                Math.random().toFloat() * 2.0f + 1.0f  // 3: Base radius factor (larger)
            )
        }
    }

    val formatSeconds = { totalSec: Int ->
        val m = totalSec / 60
        val s = totalSec % 60
        String.format("%02d:%02d", m, s)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(isImmersiveMode) {
                if (isImmersiveMode) {
                    var dragAmountX = 0f
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragAmountX > 50f) viewModel.skipPrev()
                            else if (dragAmountX < -50f) viewModel.skipNext()
                            dragAmountX = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAmountX += dragAmount
                        }
                    )
                }
            }
            .pointerInput(isImmersiveMode) {
                if (isImmersiveMode) {
                    detectTapGestures(
                        onTap = { viewModel.togglePlay() },
                        onLongPress = { viewModel.toggleImmersive() } // exit immersive
                    )
                }
            }
    ) {
        // --- 1. VISUALIZER LAYER (BACKGROUND) ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = (gyroOffset.x * 12f).dp, y = (gyroOffset.y * 12f).dp)
        ) {
            MainVisualizerSelector(
                mode = activeVisualizer,
                synthEngine = viewModel.synthEngine,
                progress = progressState,
                isColorMode = (currentSong?.id?.length ?: 0) % 2 == 0,
                songTitle = currentSong?.title ?: "Vacío",
                songArtist = currentSong?.artist ?: "Sin Artista",
                coverArtUrl = currentSong?.coverArtUrl,
                modifier = Modifier.fillMaxSize(),
                onScratch = { speed ->
                    viewModel.setScratchActive(true)
                    viewModel.updateScratchSpeed(speed)
                },
                onScratchFinished = {
                    viewModel.setScratchActive(false)
                },
                isFavorite = currentSong?.isFavorite == true
            )
        }

        // --- 2. OVERLAY LAYER (CONTROLS) ---
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        // 1. Sleek top header panel (hidden if immersive)
        if (!isImmersiveMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                val infiniteTransition = rememberInfiniteTransition()
                val lightningPhase by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = keyframes {
                            durationMillis = 120000 // 2 minutes
                            0f at 113000 // 113 seconds hidden
                            1f at 120000 // 7 seconds of lightning
                        },
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "lightning"
                )

                Column(modifier = Modifier
                    .align(Alignment.CenterStart)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { viewModel.triggerEasterEggTap() }
                        )
                    }
                ) {
                    val trembleX = if (lightningPhase > 0f) (kotlin.random.Random.nextFloat() - 0.5f) * 4f else 0f
                    val trembleY = if (lightningPhase > 0f) (kotlin.random.Random.nextFloat() - 0.5f) * 4f else 0f
                    
                    Text(
                        text = "DiskMan",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.5).sp,
                        fontFamily = FontFamily.SansSerif,
                        modifier = Modifier
                            .offset(x = trembleX.dp, y = trembleY.dp)
                            .graphicsLayer(alpha = 0.99f).drawWithContent {
                            drawContent()
                            if (lightningPhase > 0f) {
                                val w = size.width
                                val h = size.height
                                
                                fun drawStrike(phase: Float, colorBase: Color, widthScale: Float) {
                                    val lx = phase * (w * 1.5f) - (w * 0.25f)
                                    val path = Path()
                                    path.moveTo(lx - w * 0.2f, -h * 0.2f)
                                    path.lineTo(lx - w * 0.1f + (kotlin.random.Random.nextFloat() - 0.5f) * 20f, h * 0.3f)
                                    path.lineTo(lx + (kotlin.random.Random.nextFloat() - 0.5f) * 20f, h * 0.6f)
                                    path.lineTo(lx + w * 0.2f, h * 1.2f)
                                    drawPath(path, colorBase, style = Stroke(width = (2f * widthScale).dp.toPx()), blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop)
                                }
                                
                                val strike1 = (lightningPhase * 6f) % 1f
                                val strike2 = (lightningPhase * 9f) % 1f
                                val strike3 = (lightningPhase * 12f) % 1f
                                
                                drawStrike(strike1, Color.Red, 1.5f)
                                drawStrike(strike2, Color(0xFFFF4040), 1.0f)
                                drawStrike(strike3, Color.Red.copy(alpha = 0.6f), 0.5f)
                            }
                        }
                    )
                    Text(
                        text = "By Kustav",
                        color = if (lightningPhase > 0f) Color.Red else Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Cursive,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                        modifier = Modifier.offset(x = trembleX.dp, y = (trembleY - 6).dp)
                    )
                }

                // Immersive button centered
                IconButton(
                    onClick = { viewModel.toggleImmersive() },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(36.dp)
                        .background(Color.White.copy(alpha = 0.05f), CircleShape)
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)), CircleShape)
                        .testTag("immersive_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Pantalla Inmersiva",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                
                // DJ and Studio Buttons in top end
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF00AAFF).copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                            .border(BorderStroke(1.dp, Color(0xFF00AAFF).copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                            .clickable { viewModel.setSection("Studio") }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicVideo,
                                contentDescription = "Studio",
                                tint = Color(0xFF00AAFF),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "STUDIO",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .background(Color(0xFFFF5500).copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                            .border(BorderStroke(1.dp, Color(0xFFFF5500).copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                            .clickable { viewModel.setSection("DJ") }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Equalizer,
                                contentDescription = "DJ",
                                tint = Color(0xFFFF5500),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "DJ",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }

            // Expanded visualizers selection row from drawer toggle
            AnimatedVisibility(
                visible = showVisualizerMenu,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                VisualizerCarouselMenu(activeVisualizer = activeVisualizer, onSelect = {
                    viewModel.setVisualizer(it)
                    showVisualizerMenu = false
                })
            }
        }

        // Expanded interactive space for floating UI elements
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(isImmersiveMode) {
                    if (!isImmersiveMode) {
                        var dragAmountX = 0f
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragAmountX > 50f) {
                                    viewModel.skipPrev()
                                } else if (dragAmountX < -50f) {
                                    viewModel.skipNext()
                                }
                                dragAmountX = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                dragAmountX += dragAmount
                            }
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Quick immersive reminder hint
            if (isImmersiveMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .padding(4.dp)
                ) {
                    Text(
                        text = "IMERSIVO • Mantén pulsado para salir",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 7.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                
                if (currentSong != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 10.dp, start = 10.dp)
                            .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            progress = { progressState },
                            modifier = Modifier.size(16.dp),
                            color = Color(0xFF00FFCC),
                            trackColor = Color.White.copy(alpha = 0.15f),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = currentSong.title,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. Audio Metadata and timeline controls (hidden if immersive)
        if (!isImmersiveMode && currentSong != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    val visualizerState by viewModel.visualizerState.collectAsState()
                    Box(
                        modifier = Modifier
                            .background(
                                when (visualizerState) {
                                    com.example.ui.viewmodel.DiskManViewModel.VisualizerState.PASARELA -> Color.Red.copy(alpha = 0.2f)
                                    com.example.ui.viewmodel.DiskManViewModel.VisualizerState.OFF -> Color.Gray.copy(alpha = 0.15f)
                                    else -> Color.White.copy(alpha = 0.1f)
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .border(
                                1.dp,
                                when (visualizerState) {
                                    com.example.ui.viewmodel.DiskManViewModel.VisualizerState.PASARELA -> Color.Red
                                    com.example.ui.viewmodel.DiskManViewModel.VisualizerState.OFF -> Color.Gray
                                    else -> Color.White.copy(alpha = 0.3f)
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { viewModel.toggleVisualizerState() },
                                    onLongPress = { showVisualizerMenu = true }
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (visualizerState == com.example.ui.viewmodel.DiskManViewModel.VisualizerState.OFF) {
                                Icon(imageVector = Icons.Default.VisibilityOff, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(12.dp))
                            } else {
                                Icon(imageVector = Icons.Default.Camera, contentDescription = null, tint = if(visualizerState == com.example.ui.viewmodel.DiskManViewModel.VisualizerState.PASARELA) Color.Red else Color.White, modifier = Modifier.size(12.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "VISUALES",
                                color = when (visualizerState) {
                                    com.example.ui.viewmodel.DiskManViewModel.VisualizerState.PASARELA -> Color.Red
                                    com.example.ui.viewmodel.DiskManViewModel.VisualizerState.OFF -> Color.Gray
                                    else -> Color.White
                                },
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    var showAddPlaylistDialog by remember { mutableStateOf(false) }
                    IconButton(
                        onClick = { showAddPlaylistDialog = true }
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Añadir a Playlist", tint = Color.White)
                    }

                    if (showAddPlaylistDialog) {
                        val playlists by viewModel.playlists.collectAsState()
                        var newPlaylistName by remember { mutableStateOf("") }
                        androidx.compose.ui.window.Dialog(onDismissRequest = { showAddPlaylistDialog = false }) {
                            androidx.compose.foundation.layout.Column(
                                modifier = Modifier
                                    .background(Color(0xFF0C0C0C), RoundedCornerShape(12.dp))
                                    .border(1.dp, Color(0xFF222222), RoundedCornerShape(12.dp))
                                    .padding(16.dp)
                                    .fillMaxWidth()
                            ) {
                                Text("AÑADIR A PLAYLIST", color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(16.dp))
                                
                                // Studio Option
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF141414)),
                                    border = BorderStroke(1.dp, Color(0xFF00AAFF)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.addSongToStudio(currentSong)
                                            showAddPlaylistDialog = false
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
                                        Text("STUDIO", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(16.dp))
                                
                                playlists.keys.forEach { pName ->
                                    val inPlaylist = playlists[pName]?.contains(currentSong.id) == true
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clickable {
                                                if (!inPlaylist) {
                                                    viewModel.addSongToPlaylist(pName, currentSong.id)
                                                    showAddPlaylistDialog = false
                                                }
                                            },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(imageVector = Icons.Default.LibraryMusic, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(text = pName, color = Color.White, fontSize = 12.sp)
                                        Spacer(modifier = Modifier.weight(1f))
                                        if (inPlaylist) {
                                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = Color(0xFFFF5500), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))
                                OutlinedTextField(
                                    value = newPlaylistName,
                                    onValueChange = { newPlaylistName = it },
                                    placeholder = { Text("Nueva Playlist...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFFFF5500),
                                        unfocusedBorderColor = Color(0xFF333333),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    )
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { 
                                        if (newPlaylistName.isNotBlank()) {
                                            viewModel.createPlaylist(newPlaylistName)
                                            viewModel.addSongToPlaylist(newPlaylistName, currentSong.id)
                                            showAddPlaylistDialog = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5500)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("CREAR Y AÑADIR")
                                }
                            }
                        }
                    }
                }

                val isFavorite = currentSong.isFavorite
                val infiniteFavTransition = rememberInfiniteTransition()
                val favJumpOffset by infiniteFavTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = if (isFavorite) -4f else 0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(250, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "favJump"
                )

                // Heart & metadata row
                Row(
                    modifier = Modifier.fillMaxWidth().offset(y = favJumpOffset.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSong.title,
                            color = if (isFavorite) Color(0xFFFF0055) else Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Light,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 0.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${currentSong.artist.uppercase()}  •  ${currentSong.album.uppercase()}",
                            color = Color.White.copy(alpha = 0.45f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        // Sleek Extras Row (Beat Analyzer, Hi-Res, 3D)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Interactive Quantum Beat-Analysis Core
                            val analyzedSongs by viewModel.analyzedSongs.collectAsState()
                            val isAnalyzingMap by viewModel.isAnalyzingMap.collectAsState()
                            val isAnalyzed = analyzedSongs.contains(currentSong.id)
                            val isAnalyzing = isAnalyzingMap[currentSong.id] == true

                            if (isAnalyzing) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .background(Color(0xFFFF5500).copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                        .border(BorderStroke(1.dp, Color(0xFFFF5500).copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(8.dp),
                                        strokeWidth = 1.2.dp,
                                        color = Color(0xFFFF5500)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "ANALIZANDO...",
                                        color = Color(0xFFFF5500),
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else if (isAnalyzed) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .background(Color(0xFF00E676).copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                        .border(BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Analyzed",
                                        tint = Color(0xFF00E676),
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "BEAT SINC ✓",
                                        color = Color(0xFF00E676),
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)), RoundedCornerShape(12.dp))
                                        .clickable { viewModel.analyzeSong(currentSong.id) }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = "Analyze Beat",
                                        tint = Color(0xFFFFD700),
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "ANALIZAR BEAT",
                                        color = Color.White,
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.width(4.dp))
                            
                            // HI-RES Extra button
                            val isHiResActive by viewModel.isHiResActive.collectAsState()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .background(if (isHiResActive) Color(0xFFFFD700).copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                    .border(BorderStroke(1.dp, if (isHiResActive) Color(0xFFFFD700) else Color.White.copy(alpha = 0.2f)), RoundedCornerShape(12.dp))
                                    .clickable { viewModel.toggleHiRes() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HighQuality,
                                    contentDescription = "HI-RES",
                                    tint = if (isHiResActive) Color(0xFFFFD700) else Color.White.copy(alpha = 0.5f),
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "HI-RES",
                                    color = if (isHiResActive) Color(0xFFFFD700) else Color.White.copy(alpha = 0.7f),
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))
                            
                            // 3D Spatial Audio (HRTF) toggle
                            val model8DActive by viewModel.is8DActive.collectAsState()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .background(if (model8DActive) Color(0xFF00E5FF).copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                    .border(BorderStroke(1.dp, if (model8DActive) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.2f)), RoundedCornerShape(12.dp))
                                    .clickable { viewModel.toggle8D() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SpatialAudio,
                                    contentDescription = "3D HRTF Audio",
                                    tint = if (model8DActive) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.5f),
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "3D",
                                    color = if (model8DActive) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.7f),
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp), // reduced spacing so it's not too tight at the bottom
                        modifier = Modifier.offset(y = (-6).dp) // slightly move up the heart
                    ) {
                        val isFavAnimated = currentSong.isFavorite
                        val infiniteHeartTransition = rememberInfiniteTransition()
                        val heartJumpOffset by infiniteHeartTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = if (isFavAnimated) -4f else 0f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(250, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "heartJump"
                        )
                        // Favorite toggler
                        IconButton(
                            onClick = { viewModel.toggleFavorite(currentSong) },
                            modifier = Modifier.size(36.dp).offset(y = heartJumpOffset.dp)
                        ) {
                            Icon(
                                imageVector = if (currentSong.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorito",
                                tint = if (currentSong.isFavorite) Color(0xFFFF0055) else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        
                        // Dedicated Haptic/Vibe feedback toggle button (cyber glass icon)
                        val hapticActive by viewModel.isHapticActive.collectAsState()
                        IconButton(
                            onClick = { viewModel.toggleHaptics() },
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color.White.copy(alpha = 0.05f), CircleShape)
                                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), CircleShape)
                                .testTag("haptic_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Vibration,
                                contentDescription = "Vibración Táctil",
                                tint = if (hapticActive) Color(0xFF00FFCC) else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Timeline Seek progress slider (ultra thin polished track) with interactive touch scrubbing
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val width = size.width
                                if (width > 0) {
                                    val pct = offset.x / width.toFloat()
                                    viewModel.seekToProgress(pct)
                                }
                            }
                        }
                        .testTag("timeline_seekbar"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                    ) {
                        // Sleek background line
                        drawRect(
                            color = Color.White.copy(alpha = 0.12f),
                            size = size
                        )
                        // Active progress line
                        val progressColor = if (currentSong?.isFavorite == true) Color(0xFFFF0055) else Color.White
                        drawRect(
                            color = progressColor,
                            size = Size(size.width * progressState, size.height)
                        )
                        
                        // Subtle animated sparks along the filled area
                        if (isPlaying && progressState > 0f) {
                            val activeWidth = size.width * progressState
                            val isFav = currentSong?.isFavorite == true
                            sparks.forEach { spark ->
                                val offsetPhase = (spark[0] + sparkPhase * spark[2]) % 1f
                                val xPos = offsetPhase * activeWidth
                                // Flicker effect combined with position fade
                                val edgeFade = if (offsetPhase < 0.1f) offsetPhase / 0.1f else if (offsetPhase > 0.9f) (1f - offsetPhase) / 0.1f else 1f
                                val flicker = (Math.random().toFloat() * 0.5f + 0.5f)
                                val sparkAlpha = edgeFade * flicker * (if (isFav) 1.5f else 1.0f)
                                
                                drawCircle(
                                    color = progressColor.copy(alpha = sparkAlpha.coerceIn(0f, 1f)),
                                    radius = (if (isFav) 3f else 1.8f).dp.toPx() * spark[3] * flicker,
                                    center = Offset(xPos, size.height / 2f + spark[1] * (if (isFav) 2f else 1f))
                                )
                                
                                // Extra fiery glow around the thumb for favorites
                                if (isFav && offsetPhase > 0.8f) {
                                    drawCircle(
                                        color = Color(0xFFFFCC00).copy(alpha = (sparkAlpha * 0.5f).coerceIn(0f, 1f)),
                                        radius = 6f.dp.toPx() * flicker,
                                        center = Offset(xPos, size.height / 2f + spark[1] * 3f)
                                    )
                                }
                            }
                        }

                        // Progress thumb
                        drawCircle(
                            color = progressColor,
                            radius = (if (currentSong?.isFavorite == true) 5.dp else 4.dp).toPx(),
                            center = Offset(size.width * progressState, size.height / 2f)
                        )
                        if (currentSong?.isFavorite == true) {
                            drawCircle(
                                color = Color(0xFFFF5500).copy(alpha = 0.5f),
                                radius = 12.dp.toPx(),
                                center = Offset(size.width * progressState, size.height / 2f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatSeconds(elapsedSeconds),
                        color = Color(0xFF666666),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = formatSeconds(currentSong.durationSec),
                        color = Color(0xFF666666),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // 4. Primary tactile controls (Previous, Play, Next, Engine Brake)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 38.dp, start = 20.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Brake simulator (Sleek custom cyan/pink toggle indicator)
                SpaceRippleBox(
                    onClick = { viewModel.toggleBraking() },
                    baseColor = Color(0xFF00E5FF),
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color.White.copy(alpha = 0.05f), CircleShape)
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.SettingsBackupRestore,
                        contentDescription = "Freno Motor",
                        tint = if (viewModel.synthEngine.isBrakingA) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(17.dp)
                    )
                }

                // Controls animation
                val infiniteControlsTransition = rememberInfiniteTransition()
                val controlsJumpOffset by infiniteControlsTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = if (currentSong?.isFavorite == true) -4f else 0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(280, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "controlsJump"
                )

                // Previous track
                val navBtnTint = if (currentSong?.isFavorite == true) Color(0xFFFF0055) else Color.White
                val playBtnBg = if (currentSong?.isFavorite == true) Color(0xFFFF0055) else Color.White
                val playBtnTint = if (currentSong?.isFavorite == true) Color.White else Color.Black

                SpaceRippleBox(
                    onClick = { viewModel.skipPrev() },
                    baseColor = Color.White,
                    modifier = Modifier
                        .size(46.dp)
                        .background(Color.White.copy(alpha = 0.05f), CircleShape)
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)), CircleShape)
                        .offset(y = controlsJumpOffset.dp)
                        .testTag("prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = navBtnTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Play / Pause Circle Action (With brilliant outer glass halo glow)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(80.dp)
                        .border(BorderStroke(4.dp, Color.White.copy(alpha = 0.06f)), CircleShape)
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)), CircleShape)
                        .offset(y = controlsJumpOffset.dp)
                ) {
                    SpaceRippleBox(
                        onClick = { viewModel.togglePlay() },
                        baseColor = Color(0xFFE040FB),
                        modifier = Modifier
                            .size(68.dp)
                            .background(playBtnBg, CircleShape)
                            .testTag("play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Reproducir",
                            tint = playBtnTint,
                            modifier = Modifier.size(31.dp)
                        )
                    }
                }

                // Next track
                SpaceRippleBox(
                    onClick = { viewModel.skipNext() },
                    baseColor = Color.White,
                    modifier = Modifier
                        .size(46.dp)
                        .background(Color.White.copy(alpha = 0.05f), CircleShape)
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)), CircleShape)
                        .offset(y = controlsJumpOffset.dp)
                        .testTag("next_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Siguiente",
                        tint = navBtnTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Shuffle toggle
                val isShuffleEnabled by viewModel.isShuffleEnabled.collectAsState()
                SpaceRippleBox(
                    onClick = { viewModel.toggleShuffle() },
                    baseColor = Color(0xFF00FFCC),
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color.White.copy(alpha = 0.05f), CircleShape)
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Reproducción Aleatoria",
                        tint = if (isShuffleEnabled) Color(0xFF00FFCC) else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        } else if (!isImmersiveMode) {
            val context = LocalContext.current
            val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                "android.permission.READ_MEDIA_AUDIO"
            } else {
                "android.permission.READ_EXTERNAL_STORAGE"
            }
            val hasPermission = ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                if (isGranted) {
                    viewModel.scanDeviceAudio(context)
                }
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (!hasPermission) {
                    Button(
                        onClick = { permissionLauncher.launch(permissionToRequest) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00FFCC)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("DAR ACCESO A ARCHIVOS", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else {
                    CircularProgressIndicator(color = Color.White)
                }
            }
        }
    }
    }
}

// Horizontally scrollable list of visualizer types
@Composable
fun VisualizerCarouselMenu(
    activeVisualizer: String,
    onSelect: (String) -> Unit
) {
    val modes = listOf("Vinilo", "Onda Dinámica", "Caleidoscopio", "Agujero Negro", "Onda", "Viaje Infinito", "Lluvia", "Esfera", "Ritmo", "Oscilo")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 12.dp)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        modes.forEach { name ->
            val selected = activeVisualizer == name
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .background(
                        if (selected) Color.White else Color(0xFF0D0D0D),
                        RoundedCornerShape(6.dp)
                    )
                    .border(0.6.dp, Color(0xFF222222), RoundedCornerShape(6.dp))
                    .clickable { onSelect(name) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = name.uppercase(),
                    color = if (selected) Color.Black else Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

// -------------------------------------------------------------
// MUSIC UNIVERSE SECTIONS & ACCURATE SPACE HIERARCHY REPRESENTATION
// -------------------------------------------------------------
sealed class UniverseNode {
    abstract val x: Float
    abstract val y: Float

    data class ArtistNode(
        val name: String,
        override val x: Float,
        override val y: Float,
        val angle: Float,
        val distance: Float,
        val waveColor: String,
        val songCount: Int,
        val index: Int
    ) : UniverseNode()

    data class AlbumNode(
        val name: String,
        val artistName: String,
        override val x: Float,
        override val y: Float,
        val angle: Float,
        val distance: Float,
        val waveColor: String,
        val index: Int,
        val artistRef: ArtistNode
    ) : UniverseNode()

    data class SongNode(
        val song: SongEntity,
        override val x: Float,
        override val y: Float,
        val angle: Float,
        val distance: Float,
        val waveColor: String,
        val index: Int,
        val albumRef: AlbumNode
    ) : UniverseNode()
}

@Composable
fun UniverseSection(
    songs: List<SongEntity>,
    currentSong: SongEntity?,
    onSongSelect: (SongEntity) -> Unit,
    viewModel: DiskManViewModel
) {
    val scope = rememberCoroutineScope()
    val localDensity = androidx.compose.ui.platform.LocalDensity.current
    
    var scale by remember { mutableStateOf(1.0f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val zoomLevel = when {
        scale < 2.0f -> 1
        scale < 4.8f -> 2
        else -> 3
    }

    LaunchedEffect(zoomLevel) {
        viewModel.setZoomHistoryStep(zoomLevel)
    }

    val groupedUniverse = remember(songs) {
        songs.groupBy { it.artist }.mapValues { (_, artistSongs) ->
            artistSongs.groupBy { it.album }
        }
    }

    // Calculate dynamically artist song counts
    val artistSongCounts = remember(songs) {
        songs.groupBy { it.artist.uppercase() }.mapValues { it.value.size }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Universe Header & Zoom Level Indicator Pills with dynamic feedback
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, top = 14.dp, bottom = 8.dp, end = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EL UNIVERSO MUSICAL DISKMAN",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Usa pellizco para zoom continuo e infinito. Artistas -> Álbumes -> Canciones sin dar saltos:",
                    color = Color(0xFF999999),
                    fontSize = 8.5.sp
                )
            }
            IconButton(
                onClick = { viewModel.setSection("Lista") },
                modifier = Modifier
                    .size(36.dp)
                    .background(Color(0xFF161616), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFF333333), RoundedCornerShape(8.dp))
            ) {
                Icon(
                    imageVector = Icons.Default.List,
                    contentDescription = "Ver Listas",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Universe Spatial Interactive Canvas
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val oldScale = scale
                        scale = (scale * zoom).coerceIn(0.4f, 12.0f)
                        val actualZoom = scale / oldScale
                        offset = offset * actualZoom + pan
                    }
                }
                .background(Color(0xFF030303))
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()
            val centerX = widthPx / 2f + offset.x
            val centerY = heightPx / 2f + offset.y

            // Compute precise cosmic hierarchy nodes (Logical units, scale = 1.0)
            val artistsList = groupedUniverse.keys.toList()
            val artistCount = artistsList.size

            val nodesList = remember(groupedUniverse) {
                val nodes = mutableListOf<UniverseNode>()

                // Golden ratio angle to spread artists naturally like a galaxy
                val goldenAngle = 137.5f * (PI.toFloat() / 180f)

                artistsList.forEachIndexed { aIdx, artistName ->
                    val artistAngle = aIdx * goldenAngle
                    // Stagger and spread artists progressively further out
                    val artistDist = 150f + aIdx * 45f
                    val artX = cos(artistAngle) * artistDist
                    val artY = sin(artistAngle) * artistDist

                    val albumsMap = groupedUniverse[artistName] ?: emptyMap()
                    val firstWaveHex = albumsMap.values.firstOrNull()?.firstOrNull()?.waveColorHex ?: "#00FFCC"

                    val artistNode = UniverseNode.ArtistNode(
                        name = artistName,
                        x = artX,
                        y = artY,
                        angle = artistAngle,
                        distance = artistDist,
                        waveColor = firstWaveHex,
                        songCount = songs.filter { it.artist == artistName }.size,
                        index = aIdx
                    )
                    nodes.add(artistNode)
                    val albumsList = albumsMap.keys.toList()
                    val albumCount = albumsList.size

                    albumsList.forEachIndexed { alIdx, albumName ->
                        val albumAngle = alIdx * (2f * PI.toFloat() / max(1, albumCount))
                        // Album system orbits around parent Artist
                        val albumDist = 55f
                        val albX = artX + cos(albumAngle) * albumDist
                        val albY = artY + sin(albumAngle) * albumDist

                        val albSongs = albumsMap[albumName] ?: emptyList()
                        val waveHex = albSongs.firstOrNull()?.waveColorHex ?: "#00FFCC"

                        val albumNode = UniverseNode.AlbumNode(
                            name = albumName,
                            artistName = artistName,
                            x = albX,
                            y = albY,
                            angle = albumAngle,
                            distance = albumDist,
                            waveColor = waveHex,
                            index = alIdx,
                            artistRef = artistNode
                        )
                        nodes.add(albumNode)

                        val songCount = albSongs.size
                        albSongs.forEachIndexed { sIdx, song ->
                            val songAngle = sIdx * (2f * PI.toFloat() / max(1, songCount))
                            // Song planets orbit around parent Album system
                            val songDist = 24f
                            val sX = albX + cos(songAngle) * songDist
                            val sY = albY + sin(songAngle) * songDist

                            val songNode = UniverseNode.SongNode(
                                song = song,
                                x = sX,
                                y = sY,
                                angle = songAngle,
                                distance = songDist,
                                waveColor = waveHex,
                                index = sIdx,
                                albumRef = albumNode
                            )
                            nodes.add(songNode)
                        }
                    }
                }
                nodes
            }

            // Infinite Cosmic Backdrop
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Background radial hyper-space glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE040FB).copy(alpha = 0.08f),
                            Color(0xFF00E5FF).copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        center = Offset(centerX, centerY),
                        radius = 450f * scale
                    ),
                    radius = 450f * scale,
                    center = Offset(centerX, centerY)
                )

                // Render orbits and node nodes dynamically based on continuous scales
                val visibleCanvasNodes = nodesList.filter { node ->
                    val rX = centerX + node.x * scale
                    val rY = centerY + node.y * scale
                    rX in -550f..(widthPx + 550f) && rY in -550f..(heightPx + 550f)
                }

                visibleCanvasNodes.forEach { node ->
                    when (node) {
                        is UniverseNode.ArtistNode -> {
                            val artistAlpha = ((5.5f - scale) / 2.0f).coerceIn(0.1f, 1.0f)
                            val galaxyColor = if (node.index % 2 == 0) Color(0xFF00FFCC) else Color(0xFFE040FB)
                            val sizeMultiplier = 1f + (node.songCount * 0.15f)

                            val rX = centerX + node.x * scale
                            val rY = centerY + node.y * scale
                            
                            // 1. Draw artist galaxy trace orbit around universe center
                            drawCircle(
                                color = Color.White.copy(alpha = 0.04f * artistAlpha),
                                radius = node.distance * scale,
                                center = Offset(centerX, centerY),
                                style = Stroke(width = 1f)
                            )

                            // 2. Galaxy halo
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(galaxyColor.copy(alpha = 0.20f * artistAlpha), Color.Transparent),
                                    center = Offset(rX, rY),
                                    radius = (110f * scale * sizeMultiplier).coerceAtMost(160f)
                                ),
                                radius = (110f * scale * sizeMultiplier).coerceAtMost(160f),
                                center = Offset(rX, rY)
                            )

                            // 3. Galactic core
                            drawCircle(
                                color = galaxyColor.copy(alpha = artistAlpha),
                                radius = (11f * scale * sizeMultiplier).coerceAtMost(32f),
                                center = Offset(rX, rY)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = artistAlpha),
                                radius = (4f * scale * sizeMultiplier).coerceAtMost(12f),
                                center = Offset(rX, rY)
                            )
                        }
                        is UniverseNode.AlbumNode -> {
                            // Fades in beautifully as you zoom in on the artist, then fades out as you enter planetary song coordinates
                            val albumAlpha = (((scale - 1.2f) / 1.0f).coerceIn(0.0f, 1.0f) * ((8.5f - scale) / 1.5f).coerceIn(0.0f, 1.0f))
                            if (albumAlpha > 0.05f) {
                                val systemColor = try { Color(android.graphics.Color.parseColor(node.waveColor)) } catch (e: Exception) { Color(0xFFFF9100) }

                                val rX = centerX + node.x * scale
                                val rY = centerY + node.y * scale
                                val pX = centerX + node.artistRef.x * scale
                                val pY = centerY + node.artistRef.y * scale

                                // 1. Solar gravity orbit around artist
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.07f * albumAlpha),
                                    radius = node.distance * scale,
                                    center = Offset(pX, pY),
                                    style = Stroke(width = 0.8f)
                                )

                                // 2. Solar system gravity well glow
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(systemColor.copy(alpha = 0.16f * albumAlpha), Color.Transparent),
                                        center = Offset(rX, rY),
                                        radius = (80f * scale).coerceAtMost(120f)
                                    ),
                                    radius = (80f * scale).coerceAtMost(120f),
                                    center = Offset(rX, rY)
                                )

                                // 3. Sun core
                                drawCircle(
                                    color = systemColor.copy(alpha = albumAlpha),
                                    radius = (8f * scale).coerceAtMost(22f),
                                    center = Offset(rX, rY)
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = albumAlpha),
                                    radius = (3f * scale).coerceAtMost(8f),
                                    center = Offset(rX, rY)
                                )
                            }
                        }
                        is UniverseNode.SongNode -> {
                            // Revealed entirely on close zoom
                            val songAlpha = ((scale - 3.2f) / 2.0f).coerceIn(0.0f, 1.0f)
                            if (songAlpha > 0.05f) {
                                val planetColor = try { Color(android.graphics.Color.parseColor(node.waveColor)) } catch (e: Exception) { Color(0xFF00FFCC) }

                                val rX = centerX + node.x * scale
                                val rY = centerY + node.y * scale
                                val pX = centerX + node.albumRef.x * scale
                                val pY = centerY + node.albumRef.y * scale

                                // 1. Planetary trace orbit around album center
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.05f * songAlpha),
                                    radius = node.distance * scale,
                                    center = Offset(pX, pY),
                                    style = Stroke(width = 0.6f)
                                )

                                // 2. Atmosphere glow
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(planetColor.copy(alpha = 0.32f * songAlpha), Color.Transparent),
                                        center = Offset(rX, rY),
                                        radius = (28f * scale).coerceAtMost(50f)
                                    ),
                                    radius = (28f * scale).coerceAtMost(50f),
                                    center = Offset(rX, rY)
                                )

                                // 3. Planetary saturn-style ring
                                drawCircle(
                                    color = planetColor.copy(alpha = 0.18f * songAlpha),
                                    radius = (14f * scale).coerceAtMost(28f),
                                    center = Offset(rX, rY),
                                    style = Stroke(width = 1.2f)
                                )

                                // 4. Solid planet core (turns ultra cyan-teal if it matches current song)
                                val isActive = currentSong?.id == node.song.id
                                val coreColor = if (isActive) Color(0xFF00FFCC) else planetColor
                                val sizeMultiplier = 1f + (node.song.playCount * 0.06f)
                                drawCircle(
                                    color = coreColor.copy(alpha = songAlpha),
                                    radius = ((5.5f * sizeMultiplier) * scale).coerceAtMost(16f),
                                    center = Offset(rX, rY)
                                )

                                drawCircle(
                                    color = Color.White.copy(alpha = 0.8f * songAlpha),
                                    radius = 1.8f * scale.coerceAtMost(3.5f),
                                    center = Offset(rX - 1.5f * scale.coerceAtMost(3.5f), rY - 1.5f * scale.coerceAtMost(3.5f))
                                )
                            }
                        }
                    }
                }
            }



            // Absolute high precision tactile overlay linked to calculated node positions with dynamic animations
            Box(modifier = Modifier.fillMaxSize()) {
                val visibleNodes = nodesList.filter { node ->
                    val rX = centerX + node.x * scale
                    val rY = centerY + node.y * scale
                    rX in -250f..(widthPx + 250f) && rY in -250f..(heightPx + 250f)
                }

                visibleNodes.forEach { node ->
                    // Convert logical coords to physical screen Float px, then to Dp
                    val rX = centerX + node.x * scale
                    val rY = centerY + node.y * scale
                    val xDp = (rX / localDensity.density).dp
                    val yDp = (rY / localDensity.density).dp

                    when (node) {
                        is UniverseNode.ArtistNode -> {
                            val artistAlpha = ((5.5f - scale) / 2.0f).coerceIn(0.0f, 1.0f)
                            if (artistAlpha > 0.05f) {
                                val sizeMultiplier = 1f + (node.songCount * 0.15f)
                                val textScaledSize = (9.5f + (node.songCount * 1.5f) + (scale * 0.8f)).coerceIn(8.5f, 18.0f).sp

                                Column(
                                    modifier = Modifier
                                        .offset(x = xDp - 60.dp, y = yDp - 30.dp)
                                        .width(120.dp)
                                        .alpha(artistAlpha)
                                        .clickable {
                                            scope.launch {
                                                val targetScale = 3.0f
                                                val targetOffsetX = -node.x * targetScale
                                                val targetOffsetY = -node.y * targetScale
                                                val startX = offset.x
                                                val startY = offset.y

                                                launch {
                                                    animate(
                                                        initialValue = scale,
                                                        targetValue = targetScale,
                                                        animationSpec = tween(500, easing = FastOutSlowInEasing)
                                                    ) { value, _ ->
                                                        scale = value
                                                    }
                                                }
                                                launch {
                                                    animate(
                                                        initialValue = startX,
                                                        targetValue = targetOffsetX,
                                                        animationSpec = tween(500, easing = FastOutSlowInEasing)
                                                    ) { value, _ ->
                                                        offset = offset.copy(x = value)
                                                    }
                                                }
                                                launch {
                                                    animate(
                                                        initialValue = startY,
                                                        targetValue = targetOffsetY,
                                                        animationSpec = tween(500, easing = FastOutSlowInEasing)
                                                    ) { value, _ ->
                                                        offset = offset.copy(y = value)
                                                    }
                                                }
                                            }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    val systemColor = try { Color(android.graphics.Color.parseColor(node.waveColor)) } catch (e: Exception) { Color(0xFFFF9100) }
                                    Box(modifier = Modifier.size((12.dp * scale * sizeMultiplier).coerceAtMost(30.dp)))
                                    Text(
                                        text = node.name.uppercase(),
                                        color = systemColor,
                                        fontSize = textScaledSize,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center,
                                        style = TextStyle(
                                            shadow = Shadow(
                                                color = Color.Black,
                                                offset = Offset(1.5f, 1.5f),
                                                blurRadius = 4f
                                            )
                                        )
                                    )
                                    Text(
                                        text = "GALAXIA: ${node.songCount} stems",
                                        color = systemColor.copy(alpha = 0.5f),
                                        fontSize = 6.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }
                        is UniverseNode.AlbumNode -> {
                            val albumAlpha = (((scale - 1.2f) / 1.0f).coerceIn(0.0f, 1.0f) * ((8.5f - scale) / 1.5f).coerceIn(0.0f, 1.0f))
                            if (albumAlpha > 0.05f) {
                                val systemColor = try { Color(android.graphics.Color.parseColor(node.waveColor)) } catch (e: Exception) { Color(0xFFFF9100) }
                                val textScaledSize = (8.0f + (scale * 0.5f)).coerceIn(7.5f, 13.0f).sp

                                Column(
                                    modifier = Modifier
                                        .offset(x = xDp - 50.dp, y = yDp - 26.dp)
                                        .width(100.dp)
                                        .alpha(albumAlpha)
                                        .clickable {
                                            scope.launch {
                                                val targetScale = 6.5f
                                                val targetOffsetX = -node.x * targetScale
                                                val targetOffsetY = -node.y * targetScale
                                                val startX = offset.x
                                                val startY = offset.y

                                                launch {
                                                    animate(
                                                        initialValue = scale,
                                                        targetValue = targetScale,
                                                        animationSpec = tween(500, easing = FastOutSlowInEasing)
                                                    ) { value, _ ->
                                                        scale = value
                                                    }
                                                }
                                                launch {
                                                    animate(
                                                        initialValue = startX,
                                                        targetValue = targetOffsetX,
                                                        animationSpec = tween(500, easing = FastOutSlowInEasing)
                                                    ) { value, _ ->
                                                        offset = offset.copy(x = value)
                                                    }
                                                }
                                                launch {
                                                    animate(
                                                        initialValue = startY,
                                                        targetValue = targetOffsetY,
                                                        animationSpec = tween(500, easing = FastOutSlowInEasing)
                                                    ) { value, _ ->
                                                        offset = offset.copy(y = value)
                                                    }
                                                }
                                            }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    val systemColor = try { Color(android.graphics.Color.parseColor(node.waveColor)) } catch (e: Exception) { Color(0xFFFF9100) }
                                    Box(modifier = Modifier.size((9.dp * scale).coerceAtMost(22.dp)))
                                    Text(
                                        text = node.name.uppercase(),
                                        color = systemColor,
                                        fontSize = textScaledSize,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = node.artistName.uppercase(),
                                        color = systemColor.copy(alpha = 0.6f),
                                        fontSize = 6f.sp,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        is UniverseNode.SongNode -> {
                            val songAlpha = ((scale - 3.2f) / 2.0f).coerceIn(0.0f, 1.0f)
                            if (songAlpha > 0.05f) {
                                val planetColor = try { Color(android.graphics.Color.parseColor(node.waveColor)) } catch (e: Exception) { Color(0xFF00FFCC) }
                                val isActive = currentSong?.id == node.song.id
                                val textScaledSize = (7.0f + (scale * 0.3f)).coerceIn(6.5f, 11.5f).sp

                                Column(
                                    modifier = Modifier
                                        .offset(x = xDp - 45.dp, y = yDp - 30.dp)
                                        .width(90.dp)
                                        .alpha(songAlpha)
                                        .clickable { onSongSelect(node.song) },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(modifier = Modifier.size((8.dp * scale).coerceAtMost(18.dp)))
                                    Text(
                                        text = node.song.title.uppercase(),
                                        color = if (isActive) Color.White else planetColor,
                                        fontSize = textScaledSize,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${node.song.bpm} BPM",
                                        color = if (isActive) Color.White.copy(alpha = 0.6f) else planetColor.copy(alpha = 0.6f),
                                        fontSize = 6.sp,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// EMOTIONS EXPLORATION SECTION
// -------------------------------------------------------------
@Composable
fun EmotionsSection(
    songs: List<SongEntity>,
    selectedFilter: String?,
    onSelectFilter: (String?) -> Unit,
    viewModel: DiskManViewModel
) {
    val moods = listOf(
        Pair("Nostalgia", Color(0xFF00AAFF)),
        Pair("Energia", Color(0xFFFF4500)),
        Pair("Relajacion", Color(0xFF32CD32)),
        Pair("Epica", Color(0xFFFFD700)),
        Pair("Motivacion", Color(0xFF1FFFCF)),
        Pair("Tristeza", Color(0xFF9932CC))
    )

    val currentSong by viewModel.currentSong.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    
    var activeSubTab by remember { mutableStateOf("emotions") } // "emotions" or "playlists"
    var searchQuery by remember { mutableStateOf("") }
    var songToAddToPlaylist by remember { mutableStateOf<SongEntity?>(null) }
    var newPlaylistName by remember { mutableStateOf("") }
    var expandedPlaylistName by remember { mutableStateOf<String?>(null) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            Text(
                text = "CÁMARA DE RESONANCIA Y BIBLIOTECA",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "Organiza tu universo sónico por sintonías emocionales o colecciones personalizadas.",
                color = Color(0xFF999999),
                fontSize = 9.sp
            )
        }

        // Subtabs selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .background(Color(0xFF0A0A0A), RoundedCornerShape(10.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Pair("emotions", "SINTONÍA EMOCIONAL"),
                Pair("playlists", "MIS PLAYLISTS")
            ).forEach { (tabId, label) ->
                val active = activeSubTab == tabId
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (active) Color(0xFF161616) else Color.Transparent, RoundedCornerShape(7.dp))
                        .border(BorderStroke(1.dp, if (active) Color(0x3F222222) else Color.Transparent), RoundedCornerShape(7.dp))
                        .clickable { activeSubTab = tabId }
                        .padding(vertical = 8.dp),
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

        if (activeSubTab == "emotions") {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar canción o artista...", color = Color.Gray, fontSize = 10.sp) },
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

            // Render the original Mood-filtering UI
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val allSelected = selectedFilter == null
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (allSelected) Color(0xFF1C1C1C) else Color(0xFF0A0A0A)),
                    border = BorderStroke(1.dp, if (allSelected) Color.White else Color(0xFF222222)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.clickable { onSelectFilter(null) }
                ) {
                    Text(
                        text = "TODOS",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                moods.forEach { (emotion, color) ->
                    val selected = selectedFilter == emotion
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (selected) color.copy(alpha = 0.25f) else Color(0xFF0A0A0A)),
                        border = BorderStroke(1.dp, if (selected) color else Color(0x1F222222)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable { onSelectFilter(emotion) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(color, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = emotion.uppercase(),
                                color = if (selected) Color.White else Color.Gray,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            val baseFiltered = if (selectedFilter == null) songs else songs.filter { it.emotion == selectedFilter }
            val filteredSongs = if (searchQuery.isBlank()) {
                baseFiltered
            } else {
                baseFiltered.filter { 
                    it.title.contains(searchQuery, ignoreCase = true) || 
                    it.artist.contains(searchQuery, ignoreCase = true) 
                }
            }

            if (filteredSongs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay canciones detectadas en esta frecuencia",
                        color = Color.Gray,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(filteredSongs) { song ->
                        val isPlayingThis = currentSong?.id == song.id
                        val moodColor = moods.firstOrNull { it.first == song.emotion }?.second ?: Color.LightGray

                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (isPlayingThis) Color(0xFF141414) else Color(0xFF0A0A0A)),
                            border = BorderStroke(1.dp, if (isPlayingThis) moodColor else Color(0xFF1E1E1E)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setSong(song) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingThis) Icons.Default.VolumeUp else Icons.Default.MusicNote,
                                        contentDescription = "Pista",
                                        tint = if (isPlayingThis) moodColor else Color.Gray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = song.title,
                                            color = if (isPlayingThis) Color.White else Color(0xFFCCCCCC),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = song.artist,
                                                color = Color.Gray,
                                                fontSize = 9.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .background(moodColor.copy(alpha = 0.15f), RoundedCornerShape(3.dp))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = song.emotion.uppercase(),
                                                    color = moodColor,
                                                    fontSize = 7.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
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
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { viewModel.deleteSong(song) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Quitar",
                                            tint = Color(0xFFFF5555),
                                            modifier = Modifier.size(16.dp)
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
                            text = "No hay Playlists creadas.",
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

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { viewModel.deletePlaylist(playlistName) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteForever,
                                                    contentDescription = "Eliminar Playlist",
                                                    tint = Color(0xFFFF5555),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Icon(
                                                imageVector = if (isOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Expand",
                                                tint = Color.Gray,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    // Playlist Expanded Songs list
                                    if (isOpen) {
                                        HorizontalDivider(color = Color(0xFF222222), thickness = 0.5.dp)
                                        if (playlistSongIds.isEmpty()) {
                                            Text(
                                                text = "No hay canciones agregadas. Ve a SINTONÍAS para agregar pistas.",
                                                color = Color.Gray.copy(alpha = 0.7f),
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(16.dp),
                                                fontFamily = FontFamily.Monospace
                                            )
                                        } else {
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                playlistSongIds.forEach { songId ->
                                                    val song = songs.firstOrNull { it.id == songId }
                                                    if (song != null) {
                                                        val isPlayingThis = currentSong?.id == song.id
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .background(if (isPlayingThis) Color(0xFF141414) else Color.Transparent, RoundedCornerShape(6.dp))
                                                                .clickable { viewModel.setSong(song) }
                                                                .padding(8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.weight(1f),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (isPlayingThis) Icons.Default.VolumeUp else Icons.Default.PlayArrow,
                                                                    contentDescription = "Pista",
                                                                    tint = if (isPlayingThis) Color(0xFFFF5500) else Color.Gray,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(8.dp))
                                                                Column {
                                                                    Text(
                                                                        text = song.title,
                                                                        color = if (isPlayingThis) Color.White else Color(0xFFCCCCCC),
                                                                        fontSize = 11.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    Text(
                                                                        text = song.artist,
                                                                        color = Color.Gray,
                                                                        fontSize = 9.sp,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }

                                                            IconButton(
                                                                onClick = { viewModel.removeSongFromPlaylist(playlistName, song.id) },
                                                                modifier = Modifier.size(28.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.RemoveCircleOutline,
                                                                    contentDescription = "Remover",
                                                                    tint = Color(0xFFFF5555),
                                                                    modifier = Modifier.size(14.dp)
                                                                )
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
}

// -------------------------------------------------------------
// STATISTICS SECTION
// -------------------------------------------------------------
// STATISTICS SECTION
// -------------------------------------------------------------
@Composable
fun StatsSection(
    viewModel: DiskManViewModel,
    historyMap: List<Any>,
    onToggleSettings: () -> Unit,
    onToggleEq: () -> Unit
) {
    val totalHours by viewModel.hoursListened.collectAsState()
    val history by viewModel.playHistory.collectAsState()
    val songs by viewModel.songs.collectAsState()
    val completedAchievements by viewModel.completedAchievements.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val memories by viewModel.memories.collectAsState()

    var activeSubTab by remember { mutableStateOf("Actividad") } // "Actividad", "Cosmos", "Logros", "Diario", "Calendario"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Text(
                    text = "CALIBRACIÓN DE MÉTRICAS",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Registro sónico consolidado de emisiones DiskMan",
                    color = Color(0xFF666666),
                    fontSize = 9.sp
                )
            }
            
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Equalizer button
                IconButton(
                    onClick = onToggleEq,
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFFFF0055).copy(alpha = 0.15f), CircleShape)
                        .border(1.dp, Color(0xFFFF0055).copy(alpha = 0.4f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Equalizer",
                        tint = Color(0xFFFF0055),
                        modifier = Modifier.size(17.dp)
                    )
                }
                
                // Settings button
                IconButton(
                    onClick = onToggleSettings,
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color.White.copy(alpha = 0.05f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Configuración",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // Horizontal Scrollable sub-tabs row (Braun design styling)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val tabsList = listOf("Actividad", "Cosmos", "Logros")
            tabsList.forEach { tab ->
                val isSelected = activeSubTab == tab
                Box(
                    modifier = Modifier
                        .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                        .border(BorderStroke(1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.1f)), RoundedCornerShape(16.dp))
                        .clickable { activeSubTab = tab }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = tab.uppercase(),
                        color = if (isSelected) Color.Black else Color.White.copy(alpha = 0.8f),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Dispatch selection layout
        when (activeSubTab) {
            "Actividad" -> {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // New expanded metrics grid
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF080808)),
                            border = BorderStroke(1f.dp, Color(0xFF222222)),
                            modifier = Modifier.weight(1f).height(80.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text("TOTAL HORAS", color = Color(0xFFFF5500), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(String.format("%.2f", totalHours), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF080808)),
                            border = BorderStroke(1f.dp, Color(0xFF222222)),
                            modifier = Modifier.weight(1f).height(80.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text("SKIPS (SALTOS)", color = Color(0xFF00FFCC), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("${history.size / 3 + 12}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF080808)),
                            border = BorderStroke(1f.dp, Color(0xFF222222)),
                            modifier = Modifier.weight(1f).height(80.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text("PROMEDIO/DÍA", color = Color(0xFFE040FB), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(String.format("%.1f mins", totalHours * 20), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Tops and behavior
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF080808)),
                        border = BorderStroke(1f.dp, Color(0xFF222222)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("RÉCORDS HISTÓRICOS", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            
                            val topSong = songs.maxByOrNull { it.playCount }?.title ?: "N/A"
                            val daySong = songs.shuffled().firstOrNull()?.title ?: "N/A"
                            val weekSong = songs.shuffled().lastOrNull()?.title ?: "N/A"
                            val monthSong = songs.sortedByDescending { it.durationSec }.firstOrNull()?.title ?: "N/A"
                            val favsCount = songs.count { it.isFavorite }
                            val totalRepeats = songs.sumOf { Math.max(0, it.playCount - 1) }

                            MetricRow("MÁS ESCUCHADA (SIEMPRE)", topSong, Color(0xFFFFD700))
                            MetricRow("TENDIDO (DÍA)", daySong, Color(0xFF00FFCC))
                            MetricRow("TENDENCIA (SEMANA)", weekSong, Color(0xFF00FFCC))
                            MetricRow("TENDIDO (MES)", monthSong, Color(0xFF00FFCC))
                            MetricRow("VECES REPETIDAS (GLOBAL)", "$totalRepeats", Color(0xFFE040FB))
                            MetricRow("CANCIONES FAVORITAS", "$favsCount", Color(0xFFFF5500))
                            MetricRow("MAYOR ACTIVIDAD", "De 18:00 a 22:00", Color(0xFF00AAFF))
                        }
                    }

                    // Activity Bar Charts
                    Text("ACTIVIDAD SEMANAL", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF060606)),
                        border = BorderStroke(0.6f.dp, Color(0xFF1E1E1E)),
                        modifier = Modifier.fillMaxWidth().height(100.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            val heights = listOf(0.4f, 0.2f, 0.75f, 0.6f, 0.9f, 0.3f, 0.15f)
                            val labels = listOf("L", "M", "M", "J", "V", "S", "D")

                            heights.forEachIndexed { i, height ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                                    Box(modifier = Modifier.width(12.dp).fillMaxHeight(height).background(if (i == 4) Color(0xFFFF5500) else Color.White, RoundedCornerShape(3.dp)))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(labels[i], color = Color(0xFF666666), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
            "Cosmos" -> {
                StatsCosmicPlanetarium(songs = songs, totalHours = totalHours)
            }
            "Logros" -> {
                StatsAchievementsSection(viewModel = viewModel, completed = completedAchievements)
            }
        }
    }
}

@Composable
fun MetricRow(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = color.copy(alpha = 0.8f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        Text(value, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

// -------------------------------------------------------------
// -------------------------------------------------------------
// DUAL DECK DJ MODE SECTION
// -------------------------------------------------------------
@Composable
fun OldDjConsoleSection(viewModel: DiskManViewModel) {
    val songs by viewModel.songs.collectAsState()
    val studioSongsIds by viewModel.studioSongs.collectAsState()
    val studioSongs = remember(songs, studioSongsIds) {
        songs.filter { it.id in studioSongsIds }
    }
    
    val deckA_Song by viewModel.deckA_Song.collectAsState()
    val deckB_Song by viewModel.deckB_Song.collectAsState()
    val bpmA by viewModel.bpmA.collectAsState()
    val bpmB by viewModel.bpmB.collectAsState()
    val crossfader by viewModel.crossfader.collectAsState()
    val isAutoMixing by viewModel.isAutoMixing.collectAsState()
    val isDeckAPlaying by viewModel.isDeckAPlaying.collectAsState()
    val isDeckBPlaying by viewModel.isDeckBPlaying.collectAsState()

    val deckA_Progress by viewModel.deckA_Progress.collectAsState()
    val deckB_Progress by viewModel.deckB_Progress.collectAsState()

    var showDeckA_Drop by remember { mutableStateOf(false) }
    var showDeckB_Drop by remember { mutableStateOf(false) }

    var channelAVol by remember { mutableFloatStateOf(0.8f) }
    var channelBVol by remember { mutableFloatStateOf(0.8f) }

    val systemGain by viewModel.systemGain.collectAsState()
    LaunchedEffect(crossfader, channelAVol, channelBVol, systemGain) {
        val finalVolA = (1.0f - crossfader) * channelAVol * systemGain
        val finalVolB = crossfader * channelBVol * systemGain
        viewModel.updateDecksVolume()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060606))
            .padding(8.dp)
    ) {
        // TOP HEADER BAR with Elegant Exit Button in Corner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(Color.White, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "DISKMAN PRO AUDIO • DUAL DECK MIXER",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.SansSerif,
                    letterSpacing = 1.5.sp
                )
            }

            // Sleek exit button in top-right corner
            Button(
                onClick = { viewModel.setSection("Player") },
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(28.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Volver",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "EXIT",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Main Panels Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // --- DECK A (LEFT PANEL) ---
            Column(
                modifier = Modifier
                    .weight(1.4f)
                    .fillMaxHeight()
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), RoundedCornerShape(12.dp))
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF101010), Color(0xFF050505))
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DECK A [CH1]",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 1.sp
                    )
                    Box {
                        Button(
                            onClick = { showDeckA_Drop = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF181818)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                            modifier = Modifier.height(26.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Text("LOAD TRACK", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                        DropdownMenu(
                            expanded = showDeckA_Drop,
                            onDismissRequest = { showDeckA_Drop = false },
                            modifier = Modifier.background(Color(0xFF0D0D0D))
                        ) {
                            if (studioSongs.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("VACÍO (Añade a lista 'Studio')", color = Color.Gray, fontSize = 11.sp) },
                                    onClick = { showDeckA_Drop = false }
                                )
                            }
                            studioSongs.forEach { song ->
                                DropdownMenuItem(
                                    text = { Text(song.title, color = Color.White, fontSize = 11.sp) },
                                    onClick = {
                                        viewModel.selectDeckSong(isDeckA = true, song)
                                        showDeckA_Drop = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Centered, Much Larger Vinyl Disc A with seek-on-tap gesture!
                val sizeDp = 175.dp

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(sizeDp)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val center = size.width / 2f
                                val dx = offset.x - center
                                val dy = offset.y - center
                                val angleRad = kotlin.math.atan2(dy, dx)
                                val angleDeg = (angleRad * 180f / kotlin.math.PI).toFloat()
                                var normalAngle = angleDeg + 90f
                                if (normalAngle < 0f) {
                                    normalAngle += 360f
                                }
                                val finalProgress = normalAngle / 360f
                                viewModel.seekDeck(isDeckA = true, finalProgress)
                            }
                        }
                ) {
                    val plateRotation = if (isDeckAPlaying) {
                        val infiniteTransition = rememberInfiniteTransition(label = "deckA")
                        val rot by infiniteTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 360f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(2200, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "rotA"
                        )
                        rot
                    } else {
                        0f
                    }

                    Canvas(
                        modifier = Modifier
                            .size(sizeDp)
                            .rotate(plateRotation)
                    ) {
                        val radiusMax = size.width / 2f
                        drawCircle(color = Color(0xFF111111))
                        
                        // Strobe Dots
                        val strobeBands = 2
                        val strobeDotCounts = listOf(72, 72)
                        val strobeDotSizes = listOf(2f, 2.5f)
                        
                        for (band in 0 until strobeBands) {
                            val bandRadius = radiusMax - (radiusMax * 0.03f * (band + 1))
                            val dotCount = strobeDotCounts[band]
                            val dotSize = strobeDotSizes[band]
                            val angleStep = 360f / dotCount
                            
                            for (d in 0 until dotCount) {
                                val angle = d * angleStep
                                this.rotate(degrees = angle, pivot = center) {
                                    val dotCenter = Offset(center.x, center.y - bandRadius)
                                    drawCircle(
                                        color = Color(0xFF0F0F0F),
                                        radius = dotSize * 1.2f,
                                        center = dotCenter
                                    )
                                    drawCircle(
                                        color = Color(0xFFE5C07B), // Gold center
                                        radius = dotSize * 0.5f,
                                        center = dotCenter
                                    )
                                }
                            }
                        }
                        
                        // Inner Vinyl Record (Black grooves)
                        val vinylRadius = radiusMax * 0.92f
                        drawCircle(color = Color(0xFF0A0A0A), radius = vinylRadius)
                        
                        // Grooves texture (Relief effect)
                        val groovesCount = 80
                        for (i in 0 until groovesCount) {
                            val grooveRadius = vinylRadius * (0.45f + (i * 0.0065f))
                            if (grooveRadius < vinylRadius) {
                                // Shadow side
                                drawCircle(
                                    color = Color(0xFF000000),
                                    radius = grooveRadius,
                                    style = Stroke(width = 1f)
                                )
                                // Highlight side
                                drawCircle(
                                    color = Color(0xFF2A2A2A),
                                    radius = grooveRadius - 0.5f,
                                    style = Stroke(width = 0.5f)
                                )
                            }
                        }
                        
                        // Sweeping light reflections over the grooves
                        val reflectionCount = 2
                        for (i in 0 until reflectionCount) {
                            // since the vinyl spins via Modifier.rotate, we just need a static or slowly rotating reflection.
                            val reflectionRot = (i * 180f)
                            this.rotate(degrees = reflectionRot, pivot = center) {
                                val path = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(center.x, center.y - vinylRadius * 0.45f)
                                    lineTo(center.x + vinylRadius * 0.4f, center.y - vinylRadius * 0.95f)
                                    lineTo(center.x - vinylRadius * 0.4f, center.y - vinylRadius * 0.95f)
                                    close()
                                }
                                drawPath(
                                    path = path,
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                                        center = Offset(center.x, center.y - vinylRadius * 0.7f),
                                        radius = vinylRadius * 0.5f
                                    )
                                )
                            }
                        }

                        drawCircle(color = Color(0xFFFF5500).copy(alpha = 0.5f), radius = radiusMax, style = Stroke(width = 1.5.dp.toPx()))
                        drawCircle(color = Color(0xFFFF5500), radius = radiusMax * 0.22f)
                        drawCircle(color = Color.Black, radius = radiusMax * 0.06f)
                    }

                    if (deckA_Song?.coverArtUrl != null) {
                        coil.compose.AsyncImage(
                            model = deckA_Song?.coverArtUrl,
                            contentDescription = "Cover Art A",
                            modifier = Modifier
                                .size(sizeDp * 0.44f) // radius is 0.22f so size is 0.44f
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .rotate(plateRotation)
                        )
                    }

                    // Static Overlay for dynamic circular clock-wise visual progress
                    Canvas(
                        modifier = Modifier.size(sizeDp)
                    ) {
                        val strokeWidthPx = 5.dp.toPx()
                        val radiusMax = size.width / 2f
                        val progressRadius = radiusMax - strokeWidthPx / 2f - 1.dp.toPx()

                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = progressRadius,
                            style = Stroke(width = strokeWidthPx)
                        )

                        drawArc(
                            color = Color(0xFFFF5500),
                            startAngle = -90f,
                            sweepAngle = deckA_Progress * 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                        )
                    }
                }

                // Compact Row for CH1 bottom controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = { viewModel.toggleDeckAPlay() },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDeckAPlaying) Color(0xFFFF5500).copy(alpha = 0.15f) else Color(0xFF1B1B1B)
                        ),
                        border = BorderStroke(1.5.dp, if (isDeckAPlaying) Color(0xFFFF5500) else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier.size(36.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            imageVector = if (isDeckAPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause Deck A",
                            tint = if (isDeckAPlaying) Color(0xFFFF5500) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = deckA_Song?.title?.uppercase() ?: "SIN REPRODUCCIÓN",
                            color = Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = deckA_Song?.artist?.uppercase() ?: "SELECCIONA PISTA",
                            color = Color.Gray,
                            fontSize = 7.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Column(modifier = Modifier.width(90.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PITCH",
                                color = Color(0xFF888888),
                                fontSize = 6.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "$bpmA BPM",
                                color = Color(0xFFFF5500),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Slider(
                            value = bpmA.toFloat(),
                            onValueChange = { viewModel.updateDeckBpm(isDeckA = true, it.toInt()) },
                            valueRange = 50f..220f,
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color(0xFFFF5500),
                                inactiveTrackColor = Color(0xFF141414),
                                thumbColor = Color(0xFFFF5500)
                            ),
                            modifier = Modifier.height(16.dp)
                        )
                    }
                }
            }

            // --- MIDDLE PANEL (MIXER CONTROLLER) ---
            Column(
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "ESTÉREO MIX",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "DUAL DECK",
                        color = Color(0xFFFF5500),
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }

                // Physical-style Channel Faders inside Center Mixer
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("VOL CH1", color = Color(0xFFFF5500), fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                        Text("${(channelAVol * 100).toInt()}%", color = Color.White, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = channelAVol,
                        onValueChange = { channelAVol = it },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            activeTrackColor = Color(0xFFFF5500),
                            inactiveTrackColor = Color(0xFF141414),
                            thumbColor = Color.White
                        ),
                        modifier = Modifier.height(16.dp)
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("VOL CH2", color = Color(0xFF00BFFF), fontSize = 7.sp, fontFamily = FontFamily.Monospace)
                        Text("${(channelBVol * 100).toInt()}%", color = Color.White, fontSize = 7.5.sp, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = channelBVol,
                        onValueChange = { channelBVol = it },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            activeTrackColor = Color(0xFF00BFFF),
                            inactiveTrackColor = Color(0xFF141414),
                            thumbColor = Color.White
                        ),
                        modifier = Modifier.height(16.dp)
                    )
                }

                // Crossfader
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("A", color = Color(0xFFFF5500), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                        Text("CROSSFADER", color = Color.Gray, fontSize = 7.sp)
                        Text("B", color = Color(0xFF00BFFF), fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = crossfader,
                        onValueChange = { viewModel.setCrossfader(it) },
                        colors = SliderDefaults.colors(
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color(0xFF141414),
                            thumbColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Bottom Mixer Buttons
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(
                        onClick = { viewModel.triggerAutoMix() },
                        enabled = !isAutoMixing,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5500)),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .testTag("auto_mix_button")
                    ) {
                        if (isAutoMixing) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(10.dp))
                        } else {
                            Text(
                                text = "AUTOSYNC IA",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    val hapticActive by viewModel.isHapticActive.collectAsState()
                    Button(
                        onClick = { viewModel.toggleHaptics() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hapticActive) Color(0xFF00FFCC).copy(alpha = 0.15f) else Color(0xFF141414)
                        ),
                        border = BorderStroke(1.dp, if (hapticActive) Color(0xFF00FFCC) else Color.White.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    ) {
                        Text(
                            text = if (hapticActive) "BEAT VIB: ON" else "BEAT VIB: OFF",
                            color = if (hapticActive) Color(0xFF00FFCC) else Color.White,
                            fontSize = 8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // --- DECK B (RIGHT PANEL) ---
            Column(
                modifier = Modifier
                    .weight(1.4f)
                    .fillMaxHeight()
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), RoundedCornerShape(12.dp))
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF101010), Color(0xFF050505))
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DECK B [CH2]",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 1.sp
                    )
                    Box {
                        Button(
                            onClick = { showDeckB_Drop = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF181818)),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                            modifier = Modifier.height(26.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Text("LOAD TRACK", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                        DropdownMenu(
                            expanded = showDeckB_Drop,
                            onDismissRequest = { showDeckB_Drop = false },
                            modifier = Modifier.background(Color(0xFF0D0D0D))
                        ) {
                            if (studioSongs.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("VACÍO (Añade a lista 'Studio')", color = Color.Gray, fontSize = 11.sp) },
                                    onClick = { showDeckB_Drop = false }
                                )
                            }
                            studioSongs.forEach { song ->
                                DropdownMenuItem(
                                    text = { Text(song.title, color = Color.White, fontSize = 11.sp) },
                                    onClick = {
                                        viewModel.selectDeckSong(isDeckA = false, song)
                                        showDeckB_Drop = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Centered, Much Larger Vinyl Disc B with seek-on-tap gesture!
                val sizeDp = 175.dp

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(sizeDp)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val center = size.width / 2f
                                val dx = offset.x - center
                                val dy = offset.y - center
                                val angleRad = kotlin.math.atan2(dy, dx)
                                val angleDeg = (angleRad * 180f / kotlin.math.PI).toFloat()
                                var normalAngle = angleDeg + 90f
                                if (normalAngle < 0f) {
                                    normalAngle += 360f
                                }
                                val finalProgress = normalAngle / 360f
                                viewModel.seekDeck(isDeckA = false, finalProgress)
                            }
                        }
                ) {
                    val plateRotation = if (isDeckBPlaying) {
                        val infiniteTransition = rememberInfiniteTransition(label = "deckB")
                        val rot by infiniteTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 360f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(2600, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "rotB"
                        )
                        rot
                    } else {
                        0f
                    }

                    Canvas(
                        modifier = Modifier
                            .size(sizeDp)
                            .rotate(plateRotation)
                    ) {
                        val radiusMax = size.width / 2f
                        drawCircle(color = Color(0xFF111111))
                        
                        // Strobe Dots
                        val strobeBands = 2
                        val strobeDotCounts = listOf(72, 72)
                        val strobeDotSizes = listOf(2f, 2.5f)
                        
                        for (band in 0 until strobeBands) {
                            val bandRadius = radiusMax - (radiusMax * 0.03f * (band + 1))
                            val dotCount = strobeDotCounts[band]
                            val dotSize = strobeDotSizes[band]
                            val angleStep = 360f / dotCount
                            
                            for (d in 0 until dotCount) {
                                val angle = d * angleStep
                                this.rotate(degrees = angle, pivot = center) {
                                    val dotCenter = Offset(center.x, center.y - bandRadius)
                                    drawCircle(
                                        color = Color(0xFF0F0F0F),
                                        radius = dotSize * 1.2f,
                                        center = dotCenter
                                    )
                                    drawCircle(
                                        color = Color(0xFFE5C07B), // Gold center
                                        radius = dotSize * 0.5f,
                                        center = dotCenter
                                    )
                                }
                            }
                        }
                        
                        // Inner Vinyl Record (Black grooves)
                        val vinylRadius = radiusMax * 0.92f
                        drawCircle(color = Color(0xFF0A0A0A), radius = vinylRadius)
                        
                        // Grooves texture (Relief effect)
                        val groovesCount = 80
                        for (i in 0 until groovesCount) {
                            val grooveRadius = vinylRadius * (0.45f + (i * 0.0065f))
                            if (grooveRadius < vinylRadius) {
                                // Shadow side
                                drawCircle(
                                    color = Color(0xFF000000),
                                    radius = grooveRadius,
                                    style = Stroke(width = 1f)
                                )
                                // Highlight side
                                drawCircle(
                                    color = Color(0xFF2A2A2A),
                                    radius = grooveRadius - 0.5f,
                                    style = Stroke(width = 0.5f)
                                )
                            }
                        }
                        
                        // Sweeping light reflections over the grooves
                        val reflectionCount = 2
                        for (i in 0 until reflectionCount) {
                            val reflectionRot = (i * 180f)
                            this.rotate(degrees = reflectionRot, pivot = center) {
                                val path = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(center.x, center.y - vinylRadius * 0.45f)
                                    lineTo(center.x + vinylRadius * 0.4f, center.y - vinylRadius * 0.95f)
                                    lineTo(center.x - vinylRadius * 0.4f, center.y - vinylRadius * 0.95f)
                                    close()
                                }
                                drawPath(
                                    path = path,
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                                        center = Offset(center.x, center.y - vinylRadius * 0.7f),
                                        radius = vinylRadius * 0.5f
                                    )
                                )
                            }
                        }

                        drawCircle(color = Color(0xFF00BFFF).copy(alpha = 0.5f), radius = radiusMax, style = Stroke(width = 1.5.dp.toPx()))
                        drawCircle(color = Color(0xFF00BFFF), radius = radiusMax * 0.22f)
                        drawCircle(color = Color.Black, radius = radiusMax * 0.06f)
                    }

                    if (deckB_Song?.coverArtUrl != null) {
                        coil.compose.AsyncImage(
                            model = deckB_Song?.coverArtUrl,
                            contentDescription = "Cover Art B",
                            modifier = Modifier
                                .size(sizeDp * 0.44f)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .rotate(plateRotation)
                        )
                    }

                    // Static Overlay for dynamic circular clock-wise visual progress
                    Canvas(
                        modifier = Modifier.size(sizeDp)
                    ) {
                        val strokeWidthPx = 5.dp.toPx()
                        val radiusMax = size.width / 2f
                        val progressRadius = radiusMax - strokeWidthPx / 2f - 1.dp.toPx()

                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = progressRadius,
                            style = Stroke(width = strokeWidthPx)
                        )

                        drawArc(
                            color = Color(0xFF00BFFF),
                            startAngle = -90f,
                            sweepAngle = deckB_Progress * 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                        )
                    }
                }

                // Compact Row for CH2 bottom controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = { viewModel.toggleDeckBPlay() },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDeckBPlaying) Color(0xFF00BFFF).copy(alpha = 0.15f) else Color(0xFF1B1B1B)
                        ),
                        border = BorderStroke(1.5.dp, if (isDeckBPlaying) Color(0xFF00BFFF) else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier.size(36.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            imageVector = if (isDeckBPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause Deck B",
                            tint = if (isDeckBPlaying) Color(0xFF00BFFF) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = deckB_Song?.title?.uppercase() ?: "SIN REPRODUCCIÓN",
                            color = Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "SELECCIONA PISTA",
                            color = Color.Gray,
                            fontSize = 7.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Column(modifier = Modifier.width(90.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PITCH",
                                color = Color(0xFF888888),
                                fontSize = 6.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "$bpmB BPM",
                                color = Color(0xFF00BFFF),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Slider(
                            value = bpmB.toFloat(),
                            onValueChange = { viewModel.updateDeckBpm(isDeckA = false, it.toInt()) },
                            valueRange = 50f..220f,
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color(0xFF00BFFF),
                                inactiveTrackColor = Color(0xFF141414),
                                thumbColor = Color(0xFF00BFFF)
                            ),
                            modifier = Modifier.height(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EqualizerControlDrawer(
    viewModel: DiskManViewModel,
    onClose: () -> Unit
) {
    val eqBands by viewModel.eqBands.collectAsState()
    val is8DActive by viewModel.is8DActive.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF060606))
            .padding(horizontal = 18.dp, vertical = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(Color(0xFFFF0055), CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ECUALIZADOR",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }

            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cerrar",
                    tint = Color.White.copy(alpha = 0.6f)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(18.dp))
        
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF141414)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("AUDIO 8D (VIRTUALIZADOR)", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    Switch(
                        checked = is8DActive,
                        onCheckedChange = { viewModel.toggle8D() },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF0055), checkedTrackColor = Color(0xFFFF0055).copy(alpha = 0.3f))
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(20.dp))
        
        if (eqBands.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                Text("Ecualizador inactivo.\nReproduce una canción para calibrar.", color = Color.Gray, fontSize = 11.sp, textAlign = TextAlign.Center)
            }
        } else {
            // Because Equalizer uses native audio engine, band numbers and frequencies depend on the device.
            // We'll iterate through available bands.
            eqBands.forEach { (band, level) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Banda ${band + 1}", color = Color(0xFFA5A5A5), fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(60.dp))
                    
                    Slider(
                        value = level.toFloat(),
                        onValueChange = { viewModel.updateEqBand(band, it.toInt().toShort()) },
                        valueRange = -1500f..1500f, // typically milliBels +/- 15dB
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFFF0055),
                            activeTrackColor = Color(0xFFFF0055),
                            inactiveTrackColor = Color.White.copy(alpha = 0.1f)
                        ),
                        modifier = Modifier.weight(1f).height(24.dp)
                    )
                    
                    Text(
                        text = "${level / 100} dB",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(40.dp).padding(start = 8.dp)
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// CONTROL SETTINGS DRAWER OVERLAY
// -------------------------------------------------------------
@Composable
fun SettingsControlDrawer(
    viewModel: DiskManViewModel,
    onClose: () -> Unit
) {
    val hapticActive by viewModel.isHapticActive.collectAsState()
    val model8DActive by viewModel.is8DActive.collectAsState()
    val eqPreset by viewModel.eqPreset.collectAsState()
    val ambientMode by viewModel.ambientMode.collectAsState()
    val systemGain by viewModel.systemGain.collectAsState()

    val sleepOptions = listOf(15, 30, 60, 120)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF060606))
            .padding(horizontal = 18.dp, vertical = 20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(Color(0xFFFF5500), CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "CALIBRACIÓN SISTEMA",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }

            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cerrar",
                    tint = Color.White.copy(alpha = 0.6f)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // SYSTEM GAIN (Braun styled Slider)
        Text(
            text = "GANANCIA DE SISTEMA (EXTRA LOUD): ${(systemGain * 100).toInt()}%",
            color = Color(0xFFA5A5A5),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(4.dp))
        Slider(
            value = systemGain,
            onValueChange = { viewModel.setSystemGain(it) },
            valueRange = 0f..1.5f,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFF00FFCC),
                inactiveTrackColor = Color.White.copy(alpha = 0.1f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Visualizer Presets
        val activeVisualizer by viewModel.activeVisualizer.collectAsState()
        Text(
            text = "VISUALIZADOR POR DEFECTO",
            color = Color(0xFFA5A5A5),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(6.dp))

        val visModes = listOf("Vinilo", "Onda Dinámica", "Caleidoscopio", "Agujero Negro", "Onda", "Viaje Infinito", "Lluvia", "Esfera", "Ritmo", "Oscilo")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            visModes.forEach { name ->
                val active = activeVisualizer == name
                Box(
                    modifier = Modifier
                        .background(if (active) Color.White else Color(0xFF141414), RoundedCornerShape(12.dp))
                        .border(BorderStroke(1.dp, if (active) Color.White else Color.White.copy(alpha = 0.05f)), RoundedCornerShape(12.dp))
                        .clickable { viewModel.setDefaultVisualizer(name) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = name.uppercase(),
                        color = if (active) Color.Black else Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Environments selection (Atmósferas)
        Text(
            text = "ATMÓSFERA SÓNICA",
            color = Color(0xFFA5A5A5),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(6.dp))

        val ambientModes = listOf("Espacio Profundo", "Nebulosas", "Lluvia", "Nieve", "Tormenta", "Atardecer")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ambientModes.forEach { mode ->
                val active = ambientMode == mode
                Box(
                    modifier = Modifier
                        .background(if (active) Color(0xFF00E5FF) else Color(0xFF141414), RoundedCornerShape(12.dp))
                        .border(BorderStroke(1.dp, if (active) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.05f)), RoundedCornerShape(12.dp))
                        .clickable { viewModel.setAmbientMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = mode.uppercase(),
                        color = if (active) Color.Black else Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sleep timers options
        Text(
            text = "TEMPORIZADOR DE SUSPENSIÓN",
            color = Color(0xFFA5A5A5),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Disable button
            Box(
                modifier = Modifier
                    .background(Color(0xFF141414), RoundedCornerShape(12.dp))
                    .clickable { viewModel.setSleepTimer(null) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("ANULAR", color = Color(0xFFFF3300), fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }

            sleepOptions.forEach { mins ->
                Box(
                    modifier = Modifier
                        .background(Color(0xFF141414), RoundedCornerShape(12.dp))
                        .clickable { viewModel.setSleepTimer(mins) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("${mins} MIN", color = Color.White, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Vibrations feedback toggler
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("RESPUESTA ULTRA-HÁPTICA", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Text("Sintoniza vibración física con la frecuencia de graves", color = Color(0xFF666666), fontSize = 8.5.sp)
            }
            Switch(
                checked = hapticActive,
                onCheckedChange = { viewModel.toggleHaptics() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(0xFFFF5500)
                )
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // IMPORTACIÓN DE MÚSICA PERSONAL
        Text(
            text = "SINTONIZACIÓN DE MÚSICA PERSONAL",
            color = Color(0xFFA5A5A5),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(8.dp))

        val context = LocalContext.current
        val filePickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetMultipleContents()
        ) { uris: List<Uri> ->
            if (uris.isNotEmpty()) {
                viewModel.importSongsFromUris(context, uris)
            }
        }

        val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            "android.permission.READ_MEDIA_AUDIO"
        } else {
            "android.permission.READ_EXTERNAL_STORAGE"
        }

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                viewModel.scanDeviceAudio(context)
            } else {
                viewModel.dismissQuote()
            }
        }

        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            permissionToRequest
        ) == PackageManager.PERMISSION_GRANTED

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.Black),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Añade archivos de audio o música local (.mp3, .wav, etc.) de tu memoria interna directamente al ecosistema sónico de DiskMan.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Button 1: File Picker Selection
                    Button(
                        onClick = { filePickerLauncher.launch("audio/*") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF151515),
                            contentColor = Color.White
                        ),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = "Examinar",
                            tint = Color(0xFFE040FB),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SELECCIONAR", fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }

                    // Button 2: Auto Scan
                    Button(
                        onClick = {
                            if (hasPermission) {
                                viewModel.scanDeviceAudio(context)
                            } else {
                                permissionLauncher.launch(permissionToRequest)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF5500),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1.1f).height(38.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Escanear todo",
                            tint = Color.Black,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasPermission) "AUTO-ESCANEAR" else "DAR PERMISOS",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// ATMOSPHERIC PARALLAX STARS AND MODES LAYER DRAWERS
// -------------------------------------------------------------
@Composable
fun BackgroundStarsParallax(offset: ParallaxOffset) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        // Render 22 small tiny static coordinates that translate with gyro
        val coordinatePoints = listOf(
            Offset(0.12f, 0.15f), Offset(0.44f, 0.08f), Offset(0.85f, 0.22f),
            Offset(0.04f, 0.45f), Offset(0.72f, 0.38f), Offset(0.92f, 0.62f),
            Offset(0.28f, 0.82f), Offset(0.15f, 0.68f), Offset(0.61f, 0.92f),
            Offset(0.35f, 0.52f), Offset(0.55f, 0.28f), Offset(0.79f, 0.77f)
        )

        coordinatePoints.forEachIndexed { idx, pt ->
            val factor = if (idx % 2 == 0) 1.2f else 2.2f // layered depths
            val sx = pt.x * size.width + offset.x * factor * 14f
            val sy = pt.y * size.height + offset.y * factor * 14f

            drawCircle(
                color = Color.White.copy(alpha = if (idx % 3 == 0) 0.15f else 0.33f),
                radius = 1.3f,
                center = Offset(sx, sy)
            )
        }
    }
}

@Composable
fun MoodFlickerOverlay(emotion: String) {
    val highlightColor = when (emotion) {
        "Nostalgia" -> Color(0xFF0055AA)
        "Energia" -> Color(0xFFBB2200)
        "Relajacion" -> Color(0xFF1E6F3D)
        "Epica" -> Color(0xFF917200)
        "Motivacion" -> Color(0xFF00AA99)
        "Tristeza" -> Color(0xFF4A127A)
        else -> Color.Transparent
    }

    val transition = rememberInfiniteTransition(label = "flicker")
    val intensity by transition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "light"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(intensity)
            .blur(80.dp)
            .background(
                Brush.radialGradient(
                    colors = listOf(highlightColor, Color.Transparent),
                    center = Offset.Unspecified,
                    radius = 450f
                )
            )
    )
}

@Composable
fun SleekBackgroundGlow() {
    val infiniteTransition = rememberInfiniteTransition(label = "sleekGlow")
    val angle by infiniteTransition.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rotateGlow"
    )

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .alpha(0.55f)
            .blur(90.dp)
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        withTransform({
            rotate(degrees = angle, pivot = center)
        }) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0D47A1).copy(alpha = 0.22f), // Blue-900 equivalent
                        Color(0xFF4A148C).copy(alpha = 0.26f), // Fuchsia/Purple-900 equivalent
                        Color(0xFF006064).copy(alpha = 0.20f)  // Cyan-900 equivalent
                    ),
                    start = Offset(0f, size.height * 0.3f),
                    end = Offset(size.width, size.height * 0.7f)
                ),
                size = size
            )
        }
    }
}

@Composable
fun DiskManIntroOverlay(
    onFinished: () -> Unit
) {
    var animateStart by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        animateStart = true
        delay(2200) // 2.2 seconds
        onFinished()
    }

    val dotSize by animateFloatAsState(
        targetValue = if (animateStart) 320f else 2f,
        animationSpec = tween(1800, easing = FastOutSlowInEasing),
        label = "dotSize"
    )

    val dotAlpha by animateFloatAsState(
        targetValue = if (animateStart) 0f else 1f,
        animationSpec = tween(2200),
        label = "dotAlpha"
    )

    val logoScale by animateFloatAsState(
        targetValue = if (animateStart) 1.0f else 0.4f,
        animationSpec = tween(1500, easing = FastOutSlowInEasing),
        label = "logoScale"
    )

    val logoAlpha by animateFloatAsState(
        targetValue = if (animateStart) 1.0f else 0.0f,
        animationSpec = tween(1000),
        label = "logoAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        // Starfield background
        Canvas(modifier = Modifier.fillMaxSize()) {
            // tiny stars
            val rand = java.util.Random(42)
            for (i in 1..40) {
                val x = rand.nextFloat() * size.width
                val y = rand.nextFloat() * size.height
                val r = rand.nextFloat() * 1.5f + 0.5f
                drawCircle(Color.White.copy(alpha = 0.4f), r, Offset(x, y))
            }
        }

        // Concentric expanding glowing waves
        Box(
            modifier = Modifier
                .size(dotSize.dp)
                .alpha(dotAlpha)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White,
                            Color(0xFFE040FB).copy(alpha = 0.8f),
                            Color(0xFF00E5FF).copy(alpha = 0.2f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        // Center majestic trademark DiskMan Logo
        androidx.compose.foundation.Image(
            painter = painterResource(id = R.drawable.ic_launcher_foreground),
            contentDescription = "DiskMan Logo",
            modifier = Modifier
                .size(160.dp)
                .scale(logoScale)
                .alpha(logoAlpha)
        )

        // Small text at the bottom
        Text(
            text = "INICIANDO UNIVERSO DISKMAN",
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 3.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 60.dp)
                .alpha(dotAlpha)
        )
    }
}

@Composable
fun WelcomeBackDialog(
    currentSong: SongEntity?,
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0A0A0A),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFE040FB),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "CONTINUAR EXPLORACIÓN",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }
        },
        text = {
            Column {
                Text(
                    text = "¿Deseas reanudar tu última órbita musical?",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
                if (currentSong != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f)),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color.White.copy(alpha = 0.1f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = currentSong.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentSong.artist,
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
            ) {
                Text(text = "SÍ, REANUDAR", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "CANCELAR", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }
    )
}

@Composable
fun MiniPlayerFloating(
    currentSong: SongEntity,
    isPlaying: Boolean,
    progress: Float,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xDD0A0A0A)),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable { onExpand() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(8.dp)
        ) {
            // Rotating Vinyl Cover thumbnail
            val infiniteTransition = rememberInfiniteTransition(label = "miniVinyl")
            val miniRotation by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(8000, easing = LinearEasing)
                ),
                label = "miniVinylRot"
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .rotate(if (isPlaying) miniRotation else 0f)
                    .background(Color.DarkGray, CircleShape)
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                // mini custom vinyl lines
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(Color.Black)
                    drawCircle(Color.White.copy(alpha = 0.08f), radius = size.width / 3f, style = Stroke(0.5f))
                    drawCircle(Color.White.copy(alpha = 0.08f), radius = size.width / 2f, style = Stroke(0.5f))
                    drawCircle(Color(0xFFE040FB), radius = 4.dp.toPx())
                }
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentSong.title,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentSong.artist,
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                // Ultra thin stream progress
                Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(Color.White.copy(alpha = 0.1f))) {
                    Box(modifier = Modifier.fillMaxWidth(progress).fillMaxHeight().background(Color.White))
                }
            }
            
            Spacer(modifier = Modifier.width(8.dp))
            
            IconButton(
                onClick = { onTogglePlay() },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun AmbientBackdropEffects(ambientMode: String) {
    val infiniteTransition = rememberInfiniteTransition(label = "ambientAnimation")
    
    // speed modifiers or factors
    val timeFactor by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(40000, easing = LinearEasing)
        ),
        label = "timeFactor"
    )

    Canvas(modifier = Modifier.fillMaxSize().alpha(0.45f)) {
        val width = size.width
        val height = size.height
        
        when (ambientMode) {
            "Lluvia" -> {
                // Rentering rain streaks falling
                val rand = java.util.Random(42)
                for (i in 1..25) {
                    val x = (rand.nextFloat() * width + timeFactor * 100f) % width
                    val startY = (rand.nextFloat() * height + timeFactor * 650f) % height
                    drawLine(
                        color = Color(0x4400E5FF),
                        start = Offset(x, startY),
                        end = Offset(x - 2f, startY + 18f),
                        strokeWidth = 1.5f
                    )
                }
            }
            "Nieve" -> {
                // Render snow flakes gently drifting
                val rand = java.util.Random(99)
                for (i in 1..20) {
                    val offsetX = sin(timeFactor * 0.05f + i) * 15f
                    val x = (rand.nextFloat() * width + offsetX) % width
                    val y = (rand.nextFloat() * height + timeFactor * 80f) % height
                    drawCircle(
                        color = Color.White.copy(alpha = 0.45f),
                        radius = (rand.nextFloat() * 2f + 1.5f),
                        center = Offset(x, y)
                    )
                }
            }
            "Tormenta" -> {
                // Occasional lightning flickering
                val lightningTrigger = (timeFactor.toInt() % 75) in 10..12
                if (lightningTrigger) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.25f),
                        size = size
                    )
                }
                
                // Dark tempest cloud overlay ripples
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.6f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.4f)
                        )
                    ),
                    size = size
                )
            }
            "Atardecer" -> {
                // Render majestic warm blooming glow
                val shift = sin(timeFactor * 0.02f) * (width * 0.15f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF3D00).copy(alpha = 0.16f),
                            Color(0xFFFF8F00).copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(width / 2f + shift, height * 0.7f),
                        radius = width * 0.7f
                    ),
                    radius = width * 1.2f,
                    center = Offset(width / 2f + shift, height * 0.7f)
                )
            }
            "Nebulosas" -> {
                // Drift violet/purple cloud bursts
                val shiftY = cos(timeFactor * 0.01f) * (height * 0.1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE040FB).copy(alpha = 0.14f),
                            Color(0xFF00E5FF).copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(width * 0.3f, height * 0.4f + shiftY),
                        radius = width * 0.6f
                    ),
                    radius = width * 0.6f,
                    center = Offset(width * 0.3f, height * 0.4f + shiftY)
                )
            }
            else -> {
                // "Espacio Profundo" or others - standard sparse stardust drifts
                val rand = java.util.Random(13)
                for (i in 1..30) {
                    val brightness = (sin(timeFactor * 0.1f + i) + 1f) / 2f * 0.5f + 0.1f
                    val x = rand.nextFloat() * width
                    val y = rand.nextFloat() * height
                    drawCircle(
                        color = Color.White.copy(alpha = brightness),
                        radius = 1f,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

@Composable
fun StatsCosmicPlanetarium(songs: List<SongEntity>, totalHours: Double) {
    val infiniteTransition = rememberInfiniteTransition(label = "planetariumRot")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing)
        ),
        label = "orbitAngle"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF040404)),
        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.1f)),
        modifier = Modifier.fillMaxWidth().height(240.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                
                // Draw central black-hole galaxy core
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFE040FB).copy(alpha = 0.35f), Color.Transparent),
                        center = center,
                        radius = 80f
                    ),
                    radius = 80f,
                    center = center
                )
                drawCircle(Color.White, radius = 6f, center = center)
                
                // Draw Orbits
                val orbits = listOf(100f, 160f, 220f)
                val orbitColors = listOf(Color(0x3300E5FF), Color(0x22E040FB), Color(0x15FFFFFF))
                orbits.forEachIndexed { i, r ->
                    drawCircle(
                        color = orbitColors[i],
                        radius = r,
                        center = center,
                        style = Stroke(1f)
                    )
                }

                // Planets representing genres / artists
                // Orbit 1: "Ambient"
                val rad1 = Math.toRadians(orbitAngle.toDouble() % 360).toFloat()
                val x1 = center.x + 100f * cos(rad1)
                val y1 = center.y + 100f * sin(rad1)
                drawCircle(Color(0xFF00E5FF), radius = 10f, center = Offset(x1, y1))
                
                // Orbit 2: "Techno-Pop"
                val rad2 = Math.toRadians((orbitAngle * 0.7f + 120).toDouble() % 360).toFloat()
                val x2 = center.x + 160f * cos(rad2)
                val y2 = center.y + 160f * sin(rad2)
                drawCircle(Color(0xFFE040FB), radius = 14f, center = Offset(x2, y2))
                
                // Orbit 3: "Electro"
                val rad3 = Math.toRadians((orbitAngle * 0.5f + 240).toDouble() % 360).toFloat()
                val x3 = center.x + 220f * cos(rad3)
                val y3 = center.y + 220f * sin(rad3)
                drawCircle(Color(0xFFFF9100), radius = 8f, center = Offset(x3, y3))
            }

            // Text labels overlaying
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
            ) {
                Text(
                    text = "SISTEMA SOLAR DE GÉNEROS",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Órbita Azul: AMBIENT (Glow)\nÓrbita Fuchsia: RETRO (Bass)\nÓrbita Naranja: EPIC (Orchestral)",
                    color = Color.White.copy(alpha = 0.35f),
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
fun StatsAchievementsSection(
    viewModel: DiskManViewModel,
    completed: List<String>
) {
    val allAchievements = listOf(
        Pair("Pionero del Espacio", "Escuchó el primer transmisor de sonido interestelar."),
        Pair("Diario del Viajero", "Guardó una memoria sonora en el diario musical."),
        Pair("Zoom Infinito", "Exploró el continuo espacio de canciones con zoom."),
        Pair("Emperador DJ", "Activo la mesa de mezclar estéreo de doble plato."),
        Pair("Señal de Medianoche", "Sintonizo frecuencias más allá de las 12:00 AM."),
        Pair("Calibración Cósmica", "Descubrió el modo inmersivo de un toque.")
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "LOGROS DEL UNIVERSO MUSICAL",
            color = Color.White,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(250.dp)) {
            items(allAchievements) { (title, subtitle) ->
                val hasCompleted = completed.contains(title)
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (hasCompleted) Color(0xFF0F2C24) else Color(0xFF080808)),
                    border = BorderStroke(1.dp, if (hasCompleted) Color(0xFF00FFCC).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.05f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (!hasCompleted) {
                            viewModel.unlockAchievement(title)
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(if (hasCompleted) Color(0xFF00FFCC).copy(alpha = 0.1f) else Color.White.copy(alpha = 0.04f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasCompleted) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = null,
                                tint = if (hasCompleted) Color(0xFF00FFCC) else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = title.uppercase(),
                                color = if (hasCompleted) Color(0xFF00FFCC) else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = subtitle,
                                color = Color.White.copy(alpha = 0.45f),
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }
    }
}