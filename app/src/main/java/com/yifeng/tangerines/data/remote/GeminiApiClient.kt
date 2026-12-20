package com.yifeng.tangerines.data.remote

import com.yifeng.tangerines.data.local.ChatMessageEntity
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.domain.model.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class GeminiApiException(
    message: String,
    val isNetworkError: Boolean = false,
    val isRetryableParseError: Boolean = false
) : Exception(message)

class GeminiApiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    suspend fun parseInput(
        apiKey: String,
        model: String,
        userText: String,
        imageBase64Jpeg: String?,
        foodDatabase: List<FoodItemEntity>,
        todayLogs: List<MealLogEntity>,
        recentMessages: List<ChatMessageEntity>
    ): LlmTrackerResponse = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw GeminiApiException("API key Gemini non configurata nelle Impostazioni.")
        }

        val promptText = buildUserContextPrompt(
            userText = userText,
            hasImage = imageBase64Jpeg != null,
            foodDatabase = foodDatabase,
            todayLogs = todayLogs,
            recentMessages = recentMessages
        )

        val requestPayload = buildRequestBodyJson(
            systemInstruction = SYSTEM_INSTRUCTION,
            promptText = promptText,
            imageBase64Jpeg = imageBase64Jpeg
        )

        val cleanModel = model.trim().removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
        val bodyBytes = requestPayload.toString().toRequestBody(JSON_MEDIA_TYPE)

        var lastError: GeminiApiException? = null
        val retryDelaysMs = longArrayOf(600L, 1400L)
        var parseRetries = 0

        for (attempt in 0..retryDelaysMs.size) {
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey.trim())
                .addHeader("Content-Type", "application/json")
                .post(bodyBytes)
                .build()

            try {
                httpClient.newCall(request).execute().use { res ->
                    val bodyString = res.body?.string().orEmpty()
                    if (res.isSuccessful) {
                        return@withContext extractAndParseResponse(bodyString)
                    }
                    val apiError = extractErrorMessage(bodyString) ?: "HTTP ${res.code}"
                    val ex = GeminiApiException("Errore Gemini ($cleanModel): $apiError")
                    if (res.code in RETRYABLE_HTTP_CODES && attempt < retryDelaysMs.size) {
                        lastError = ex
                    } else {
                        throw ex
                    }
                }
            } catch (e: GeminiApiException) {
                if (e.isRetryableParseError && parseRetries < 1 && attempt < retryDelaysMs.size) {
                    parseRetries++
                    lastError = e
                } else {
                    throw e
                }
            } catch (e: IOException) {
                val ex = GeminiApiException(
                    "Errore di rete verso Gemini: ${e.message ?: "nessuna connessione"}",
                    isNetworkError = true
                )
                if (attempt < retryDelaysMs.size) {
                    lastError = ex
                } else {
                    throw ex
                }
            }

            delay(retryDelaysMs[attempt])
        }

        throw lastError ?: GeminiApiException("Errore chiamata Gemini.")
    }

    internal fun buildUserContextPrompt(
        userText: String,
        hasImage: Boolean,
        foodDatabase: List<FoodItemEntity>,
        todayLogs: List<MealLogEntity>,
        recentMessages: List<ChatMessageEntity>
    ): String {
        return buildString(capacity = 2048) {
            appendLine("### 1. FOOD_DATABASE LOCALE (per 100g)")
            if (foodDatabase.isEmpty()) {
                appendLine("(vuoto)")
            } else {
                foodDatabase.take(150).forEach { f ->
                    append("- ").append(f.name)
                    if (f.aliases.isNotBlank()) append(" [").append(f.aliases).append(']')
                    append(": ")
                        .append(fmtNum(f.kcalPer100g)).append("kcal P")
                        .append(fmtNum(f.proteinPer100g)).append(" C")
                        .append(fmtNum(f.carbsPer100g)).append(" G")
                        .append(fmtNum(f.fatPer100g))
                    f.unitWeightGrams?.let { w ->
                        append(" (1").append(f.unitLabel?.let { " $it" }.orEmpty()).append('=')
                            .append(w.roundToInt()).append("g)")
                    }
                    appendLine()
                }
            }

            appendLine()
            appendLine("### 2. STATO REALE SALVATO NEL DATABASE OGGI (UNICA FONTE DI VERITA' — usa questi id per UPDATE / REPLACE / DELETE)")
            if (todayLogs.isEmpty()) {
                appendLine("(vuoto)")
            } else {
                todayLogs.forEach { log ->
                    append("- id=").append(log.id)
                        .append(" | ").append(DateUtils.formatTime(log.timestamp))
                        .append(" | nome_salvato=\"").append(log.foodName).append('"')
                        .append(" | ").append(fmtNum(log.grams)).append("g | ")
                        .append(fmtNum(log.kcal)).append("kcal (P").append(fmtNum(log.protein))
                        .append(" C").append(fmtNum(log.carbs))
                        .append(" G").append(fmtNum(log.fat)).append(") | ")
                        .append(log.source)
                        .appendLine()
                }
            }

            if (recentMessages.isNotEmpty()) {
                appendLine()
                appendLine("### 3. ULTIMI MESSAGGI (solo contesto: fa fede la sezione 2)")
                recentMessages.takeLast(4).forEach { msg ->
                    append("- ").append(msg.role).append(": ")
                        .append(msg.text.replace('\n', ' ').take(150))
                        .appendLine()
                }
            }

            appendLine()
            appendLine("### 4. NUOVO INPUT UTENTE")
            if (hasImage) {
                appendLine("[IMMAGINE ALLEGATA: analizza eventuale etichetta nutrizionale]")
            }
            appendLine(userText.ifBlank { "Analizza questa etichetta nutrizionale ed estrai i valori per 100g." })
        }
    }

    internal fun buildRequestBodyJson(
        systemInstruction: String,
        promptText: String,
        imageBase64Jpeg: String?
    ): JsonObject = buildJsonObject {
        putJsonObject("systemInstruction") {
            putJsonArray("parts") {
                add(buildJsonObject { put("text", systemInstruction) })
            }
        }
        putJsonArray("contents") {
            add(buildJsonObject {
                put("role", "user")
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", promptText) })
                    if (!imageBase64Jpeg.isNullOrBlank()) {
                        add(buildJsonObject {
                            putJsonObject("inline_data") {
                                put("mime_type", "image/jpeg")
                                put("data", imageBase64Jpeg)
                            }
                        })
                    }
                }
            })
        }
        putJsonObject("generationConfig") {
            put("temperature", 0.1)
            // Do NOT set a low maxOutputTokens cap: Gemini thinking models count
            // internal thought tokens toward maxOutputTokens, which truncates JSON mid-stream.
            put("responseMimeType", "application/json")
            put("responseSchema", RESPONSE_SCHEMA)
        }
    }

    internal fun extractAndParseResponse(rawBody: String): LlmTrackerResponse {
        val root = try {
            TangerinesJson.parseToJsonElement(rawBody).jsonObject
        } catch (_: Exception) {
            throw GeminiApiException("Risposta JSON non valida da Gemini.", isRetryableParseError = true)
        }

        val candidate = root["candidates"]
            ?.jsonArray
            ?.firstOrNull() as? JsonObject
            ?: throw GeminiApiException("Nessun contenuto restituito dal modello Gemini.")

        val finishReason = candidate["finishReason"]?.jsonPrimitive?.content
        val parts = candidate["content"]
            ?.jsonObject
            ?.get("parts")
            ?.jsonArray
            .orEmpty()

        // Skip thinking summary parts ("thought": true) emitted by Gemini thinking models
        val answerText = parts.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val isThought = obj["thought"]?.jsonPrimitive?.content.equals("true", ignoreCase = true)
            if (isThought) null else obj["text"]?.jsonPrimitive?.content
        }.joinToString("").ifBlank {
            parts.mapNotNull { el ->
                (el as? JsonObject)?.get("text")?.jsonPrimitive?.content
            }.joinToString("")
        }.ifBlank {
            val reasonHint = finishReason?.let { " ($it)" }.orEmpty()
            throw GeminiApiException("Nessun contenuto restituito dal modello Gemini$reasonHint.")
        }

        var cleanedJson = answerText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        if (!cleanedJson.startsWith("{") || !cleanedJson.endsWith("}")) {
            val firstBrace = cleanedJson.indexOf('{')
            val lastBrace = cleanedJson.lastIndexOf('}')
            if (firstBrace >= 0 && lastBrace > firstBrace) {
                cleanedJson = cleanedJson.substring(firstBrace, lastBrace + 1)
            }
        }

        return try {
            TangerinesJson.decodeFromString<LlmTrackerResponse>(cleanedJson)
        } catch (e: Exception) {
            if (finishReason == "MAX_TOKENS") {
                throw GeminiApiException(
                    "Risposta troncata dal modello (MAX_TOKENS). Riprova tra un attimo.",
                    isRetryableParseError = true
                )
            }
            throw GeminiApiException(
                "Formato risposta strutturata non valido: ${e.message}",
                isRetryableParseError = true
            )
        }
    }

    private fun extractErrorMessage(rawBody: String): String? {
        return runCatching {
            TangerinesJson.parseToJsonElement(rawBody)
                .jsonObject["error"]
                ?.jsonObject
                ?.get("message")
                ?.jsonPrimitive
                ?.content
        }.getOrNull()
    }

    private fun fmtNum(v: Double): String =
        if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val RETRYABLE_HTTP_CODES = setOf(429, 500, 502, 503, 504)

        private const val SYSTEM_INSTRUCTION = """
Sei il parser nutrizionale deterministico dell'app Android "Tangerines".
Rispondi SEMPRE e SOLO con il JSON conforme allo schema richiesto, in lingua italiana, sintetico e diretto.

REGOLE FONDAMENTALI:
1. UNICA FONTE DI VERITA': la sezione "2. STATO REALE SALVATO NEL DATABASE OGGI" mostra cosa e' realmente salvato nel database. Se i testi nella sezione 3 contraddicono la sezione 2, fa SEMPRE fede la sezione 2.
2. ADD: quando l'utente dichiara uno o piu' alimenti mangiati.
   - Imposta source="database" e db_food_name="<nome esatto nel FOOD_DATABASE>" SOLO quando l'alimento principale mangiato coincide davvero con quella voce del FOOD_DATABASE (per nome o alias esatto).
   - VIETATO associare un alimento composito o diverso a un singolo condimento/ingrediente presente nel FOOD_DATABASE: ad esempio "37g tonno con olio" o "tonno sott'olio" NON e' "Olio EVO", "burro d'arachidi" NON e' "Burro", "latte di cocco" NON e' "Latte PS". Se l'alimento principale non e' nel FOOD_DATABASE, imposta OBBLIGATORIAMENTE source="estimated", db_food_name=null e calcola macro realistici per l'alimento reale (es. tonno sott'olio sgocciolato ~190-200 kcal/100g, P ~25g, G ~10g).
3. UPDATE: quando l'utente modifica la quantita'/grammi (o i macro) dello STESSO alimento gia' presente nella sezione 2 (es. "il pollo era 200g", o "togli un mandarino" se nel log ce n'erano 2 -> aggiorna ai grammi rimasti).
   - Imposta target_log_id uguale all'id ESATTO della riga nella sezione 2 e metti la voce aggiornata in items[0].
4. REPLACE: quando l'utente segnala che una riga nella sezione 2 ha l'alimento SBAGLIATO o vuole sostituirla con un altro alimento (es. "no hai usato olio EVO, questo e' tonno in scatola", "non puo' essere, ripensaci", "era riso non pasta").
   - Imposta action="REPLACE", target_log_id uguale all'id ESATTO della riga errata nella sezione 2 (es. l'id di "Olio EVO") e inserisci in items[] il nuovo alimento corretto con grammi e macro completi.
5. DELETE: quando l'utente vuole eliminare completamente una riga dalla sezione 2 (es. "togli il mandarino", "elimina l'ultimo").
   - Imposta target_log_id uguale all'id ESATTO della riga da eliminare e lascia items=[].
6. LOG_WEIGHT: quando l'utente comunica una misurazione del proprio peso corporeo (es. "64,4 peso", "stamattina ero 64 e mezzo", oppure "riprova" subito dopo un tentativo di registrare il peso).
   - Imposta action="LOG_WEIGHT", weight_kg=<valore numerico in kg, es. 64.4> e items=[].
   - Se in un unico messaggio l'utente comunica SIA il peso corporeo SIA alimenti mangiati, usa action="ADD", compila items[] E valorizza anche weight_kg.
7. PROPOSE_DB_ITEM: quando l'utente invia una foto di un'etichetta nutrizionale (o chiede di salvare un nuovo alimento nel database).
   - Estrai i valori ESATTI per 100g in proposed_db_item. Se dichiara anche di averne mangiato una porzione, includila in items[]; altrimenti items=[].
8. NO_OP: se l'utente fa solo una domanda generica o conversa senza voler registrare/modificare nulla, usa action="NO_OP" e items=[].
9. reply: breve frase naturale in italiano (1 frase max), senza tabelle markdown.
"""

        val RESPONSE_SCHEMA: JsonObject = buildJsonObject {
            put("type", "OBJECT")
            putJsonObject("properties") {
                putJsonObject("action") {
                    put("type", "STRING")
                    put("enum", JsonArray(listOf(
                        JsonPrimitive("ADD"),
                        JsonPrimitive("UPDATE"),
                        JsonPrimitive("REPLACE"),
                        JsonPrimitive("DELETE"),
                        JsonPrimitive("PROPOSE_DB_ITEM"),
                        JsonPrimitive("LOG_WEIGHT"),
                        JsonPrimitive("NO_OP")
                    )))
                }
                putJsonObject("target_log_id") {
                    put("type", "STRING")
                    put("nullable", true)
                }
                putJsonObject("weight_kg") {
                    put("type", "NUMBER")
                    put("nullable", true)
                }
                putJsonObject("items") {
                    put("type", "ARRAY")
                    putJsonObject("items") {
                        put("type", "OBJECT")
                        putJsonObject("properties") {
                            putJsonObject("name") { put("type", "STRING") }
                            putJsonObject("grams") { put("type", "NUMBER") }
                            putJsonObject("kcal") { put("type", "NUMBER") }
                            putJsonObject("protein") { put("type", "NUMBER") }
                            putJsonObject("carbs") { put("type", "NUMBER") }
                            putJsonObject("fat") { put("type", "NUMBER") }
                            putJsonObject("source") {
                                put("type", "STRING")
                                put("enum", JsonArray(listOf(
                                    JsonPrimitive("database"),
                                    JsonPrimitive("estimated")
                                )))
                            }
                            putJsonObject("db_food_name") {
                                put("type", "STRING")
                                put("nullable", true)
                            }
                        }
                        put("required", JsonArray(listOf(
                            JsonPrimitive("name"),
                            JsonPrimitive("grams"),
                            JsonPrimitive("kcal"),
                            JsonPrimitive("protein"),
                            JsonPrimitive("carbs"),
                            JsonPrimitive("fat"),
                            JsonPrimitive("source")
                        )))
                    }
                }
                putJsonObject("reply") { put("type", "STRING") }
                putJsonObject("proposed_db_item") {
                    put("type", "OBJECT")
                    put("nullable", true)
                    putJsonObject("properties") {
                        putJsonObject("name") { put("type", "STRING") }
                        putJsonObject("aliases") { put("type", "STRING") }
                        putJsonObject("kcal_per_100g") { put("type", "NUMBER") }
                        putJsonObject("protein_per_100g") { put("type", "NUMBER") }
                        putJsonObject("carbs_per_100g") { put("type", "NUMBER") }
                        putJsonObject("fat_per_100g") { put("type", "NUMBER") }
                        putJsonObject("unit_weight_grams") {
                            put("type", "NUMBER")
                            put("nullable", true)
                        }
                        putJsonObject("unit_label") {
                            put("type", "STRING")
                            put("nullable", true)
                        }
                    }
                    put("required", JsonArray(listOf(
                        JsonPrimitive("name"),
                        JsonPrimitive("kcal_per_100g"),
                        JsonPrimitive("protein_per_100g"),
                        JsonPrimitive("carbs_per_100g"),
                        JsonPrimitive("fat_per_100g")
                    )))
                }
            }
            put("required", JsonArray(listOf(
                JsonPrimitive("action"),
                JsonPrimitive("items"),
                JsonPrimitive("reply")
            )))
        }
    }
}
