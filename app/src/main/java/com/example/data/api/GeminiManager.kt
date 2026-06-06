package com.example.data.api

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiManager {
    private const val TAG = "GeminiManager"
    private const val MODEL = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    // Elegant minimalist fallback phrases following Apple & Braun guidelines
    private val fallbackResponses = listOf(
        "Este pulso de frecuencia se integra perfectamente con tu concentración nocturna.",
        "Hace tiempo que no sintonizabas a esta resonancia estelar.",
        "Tu espectro energético hoy registra frecuencias inusualmente elevadas.",
        "La simetría acústica de este álbum evoca una simplicidad reconfortante.",
        "Menos, pero mejor. Esta progresión sónica define la elegancia absoluta.",
        "Sincronizando tus ondas neuronales con las órbitas del vacío.",
        "La gravedad de estos bajos distorsiona ligeramente tu eje espacial primario.",
        "La nostalgia es la forma en que el tiempo nos recuerda que estuvimos allí.",
        "Cada oscilación geométrica de este ritmo reescribe tu coordenadas celestes.",
        "Un compañero silencioso para un viaje interminable a través del cosmos."
    )

    suspend fun generateAssistantQuote(
        songTitle: String,
        artist: String,
        emotion: String,
        bpm: Int,
        historicalPlays: Int
    ): String = withContext(Dispatchers.IO) {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Exception) {
            ""
        }

        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.d(TAG, "No real apiKey configured. Using beautiful local fallback.")
            return@withContext fallbackResponses.random()
        }

        val prompt = """
            Genera una frase extremadamente minimalista, corta y elegante (máximo 12 palabras, sin emojis, sin exclamaciones, sin títulos) en español, actuando como un 'asistente invisible' y compañero tecnológico para el reproductor musical futurista DiskMan.
            El usuario está escuchando la canción '$songTitle' de '$artist', que tiene una emoción '$emotion', BPM $bpm y se ha reproducido $historicalPlays veces en su historial.
            Haz que parezca un pensamiento refinado de inteligencia profunda, con la filosofía discreta y pulida de Braun y Apple.
            No uses negrita ni marcas de formato. Da solo la respuesta literal.
        """.trimIndent()

        try {
            // Build direct JSON payload
            val jsonBody = JSONObject().apply {
                val contentsArr = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", prompt)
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
                .url("$BASE_URL?key=$apiKey")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "API failed response: ${response.code}")
                    return@withContext fallbackResponses.random()
                }

                val bodyStr = response.body?.string() ?: return@withContext fallbackResponses.random()
                val jsonResponse = JSONObject(bodyStr)
                val candidates = jsonResponse.optJSONArray("candidates")
                val contentObj = candidates?.optJSONObject(0)?.optJSONObject("content")
                val parts = contentObj?.optJSONArray("parts")
                val quote = parts?.optJSONObject(0)?.optString("text")?.trim()

                if (!quote.isNullOrEmpty()) {
                    // Strip enclosing quotes or trailing markers if model over-decorated
                    quote.replace("\"", "").replace("«", "").replace("»", "")
                } else {
                    fallbackResponses.random()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error reaching Gemini API: ${e.message}", e)
            fallbackResponses.random()
        }
    }
}
