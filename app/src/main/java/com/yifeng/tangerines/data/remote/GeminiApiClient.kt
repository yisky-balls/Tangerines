package com.yifeng.tangerines.data.remote

import com.yifeng.tangerines.data.local.ChatMessageEntity
import com.yifeng.tangerines.data.local.DailySummaryPointRow
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.HabitMemoryEntity
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.PersonalNoteEntity
import com.yifeng.tangerines.data.local.WeightEntryEntity
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.domain.HabitTopFoodStat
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
        recentMessages: List<ChatMessageEntity>,
        audioBase64: String? = null,
        audioMimeType: String = "audio/mp4",
        enableWebSearch: Boolean = true
    ): LlmTrackerResponse = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw GeminiApiException("API key Gemini non configurata nelle Impostazioni.")
        }

        val promptText = buildUserContextPrompt(
            userText = userText,
            hasImage = imageBase64Jpeg != null,
            hasAudio = !audioBase64.isNullOrBlank(),
            foodDatabase = foodDatabase,
            todayLogs = todayLogs,
            recentMessages = recentMessages
        )

        val cleanModel = model.trim().removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"

        var usingWebSearch = enableWebSearch
        var downgradedFromWebSearch = false
        var lastError: GeminiApiException? = null
        val retryDelaysMs = longArrayOf(600L, 1400L)
        var parseRetries = 0
        var attempt = 0

        while (attempt <= retryDelaysMs.size) {
            val requestPayload = buildRequestBodyJson(
                systemInstruction = SYSTEM_INSTRUCTION,
                promptText = promptText,
                imageBase64Jpeg = imageBase64Jpeg,
                audioBase64 = audioBase64,
                audioMimeType = audioMimeType,
                enableWebSearch = usingWebSearch
            )
            val bodyBytes = requestPayload.toString().toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey.trim())
                .addHeader("Content-Type", "application/json")
                .post(bodyBytes)
                .build()

            try {
                var retryImmediatelyWithoutSearch = false
                httpClient.newCall(request).execute().use { res ->
                    val bodyString = res.body?.string().orEmpty()
                    if (res.isSuccessful) {
                        return@withContext extractAndParseResponse(bodyString)
                    }
                    // Alcuni modelli legacy (es. gemini-2.5-flash) non supportano google_search
                    // insieme a responseSchema: degrada automaticamente senza interrompere l'utente.
                    if (usingWebSearch && !downgradedFromWebSearch && res.code == 400) {
                        usingWebSearch = false
                        downgradedFromWebSearch = true
                        retryImmediatelyWithoutSearch = true
                    } else {
                        val apiError = extractErrorMessage(bodyString) ?: "HTTP ${res.code}"
                        val ex = GeminiApiException("Errore Gemini ($cleanModel): $apiError")
                        if (res.code in RETRYABLE_HTTP_CODES && attempt < retryDelaysMs.size) {
                            lastError = ex
                        } else {
                            throw ex
                        }
                    }
                }
                if (retryImmediatelyWithoutSearch) {
                    continue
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

            if (attempt < retryDelaysMs.size) {
                delay(retryDelaysMs[attempt])
            }
            attempt++
        }

        throw lastError ?: GeminiApiException("Errore chiamata Gemini.")
    }

    suspend fun analyzeHabits(
        apiKey: String,
        model: String,
        settings: AppSettings,
        dailySummaries30d: List<DailySummaryPointRow>,
        recentLogs7d: List<MealLogEntity>,
        topFoods30d: List<HabitTopFoodStat>,
        recentWeights30d: List<WeightEntryEntity>,
        relevantNotes14d: List<PersonalNoteEntity>,
        existingMemories: List<HabitMemoryEntity>,
        enableWebSearch: Boolean = true
    ): LlmHabitAnalysisResponse = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw GeminiApiException("API key Gemini non configurata nelle Impostazioni.")
        }

        val promptText = buildHabitAnalysisPrompt(
            settings = settings,
            dailySummaries30d = dailySummaries30d,
            recentLogs7d = recentLogs7d,
            topFoods30d = topFoods30d,
            recentWeights30d = recentWeights30d,
            relevantNotes14d = relevantNotes14d,
            existingMemories = existingMemories
        )

        val cleanModel = model.trim().removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"

        var usingWebSearch = enableWebSearch
        var downgradedFromWebSearch = false
        var lastError: GeminiApiException? = null
        val retryDelaysMs = longArrayOf(800L, 1800L)
        var parseRetries = 0
        var attempt = 0

        while (attempt <= retryDelaysMs.size) {
            val requestPayload = buildHabitAnalysisRequestJson(
                promptText = promptText,
                enableWebSearch = usingWebSearch
            )
            val bodyBytes = requestPayload.toString().toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey.trim())
                .addHeader("Content-Type", "application/json")
                .post(bodyBytes)
                .build()

            try {
                var retryImmediatelyWithoutSearch = false
                httpClient.newCall(request).execute().use { res ->
                    val bodyString = res.body?.string().orEmpty()
                    if (res.isSuccessful) {
                        return@withContext extractAndParseHabitResponse(bodyString)
                    }
                    if (usingWebSearch && !downgradedFromWebSearch && res.code == 400) {
                        usingWebSearch = false
                        downgradedFromWebSearch = true
                        retryImmediatelyWithoutSearch = true
                    } else {
                        val apiError = extractErrorMessage(bodyString) ?: "HTTP ${res.code}"
                        val ex = GeminiApiException("Errore Gemini ($cleanModel): $apiError")
                        if (res.code in RETRYABLE_HTTP_CODES && attempt < retryDelaysMs.size) {
                            lastError = ex
                        } else {
                            throw ex
                        }
                    }
                }
                if (retryImmediatelyWithoutSearch) {
                    continue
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

            if (attempt < retryDelaysMs.size) {
                delay(retryDelaysMs[attempt])
            }
            attempt++
        }

        throw lastError ?: GeminiApiException("Errore analisi abitudini Gemini.")
    }

    internal fun buildHabitAnalysisPrompt(
        settings: AppSettings,
        dailySummaries30d: List<DailySummaryPointRow>,
        recentLogs7d: List<MealLogEntity>,
        topFoods30d: List<HabitTopFoodStat>,
        recentWeights30d: List<WeightEntryEntity>,
        relevantNotes14d: List<PersonalNoteEntity>,
        existingMemories: List<HabitMemoryEntity>
    ): String {
        return buildString(capacity = 4096) {
            appendLine("### 1. PROFILO E OBIETTIVI UTENTE")
            appendLine("- Fase attuale: ${settings.weightGoalMode.label}")
            appendLine(
                "- Target giornalieri: " +
                    "Kcal=${settings.targetKcal ?: "non impostato"}, " +
                    "Proteine=${settings.targetProtein?.let { "${it}g" } ?: "n/d"}, " +
                    "Carbo=${settings.targetCarbs?.let { "${it}g" } ?: "n/d"}, " +
                    "Grassi=${settings.targetFat?.let { "${it}g" } ?: "n/d"}"
            )
            if (recentWeights30d.isNotEmpty()) {
                val first = recentWeights30d.first()
                val last = recentWeights30d.last()
                val delta = last.weightKg - first.weightKg
                val sign = if (delta >= 0) "+" else ""
                appendLine(
                    "- Peso recente: ultimo ${String.format(Locale.US, "%.2f", last.weightKg)}kg (${last.dateIso}), " +
                        "variazione nel periodo: ${sign}${String.format(Locale.US, "%.2f", delta)}kg (${recentWeights30d.size} pesate)"
                )
            } else {
                appendLine("- Peso recente: nessuna pesata registrata")
            }

            appendLine()
            appendLine("### 2. MEMORIA STORICA PERTINENTE (fatti curati dalle analisi precedenti — aggiorna o elimina obsoleti)")
            if (existingMemories.isEmpty()) {
                appendLine("(vuota: prima analisi, inizia a memorizzare i pattern più rilevanti)")
            } else {
                existingMemories.take(30).forEach { m ->
                    append("- id=").append(m.id)
                        .append(" | [").append(m.category).append("] ")
                        .append(m.fact)
                        .append(" (conf=").append(m.confidence).append(')')
                        .appendLine()
                }
            }

            appendLine()
            appendLine("### 3. RIEPILOGO GIORNALIERO (ULTIMI 30 GIORNI)")
            if (dailySummaries30d.isEmpty()) {
                appendLine("(nessun dato)")
            } else {
                dailySummaries30d.takeLast(30).forEach { d ->
                    append("- ").append(d.dateIso)
                        .append(": ").append(fmtNum(d.kcal)).append(" kcal")
                        .append(" | P ").append(fmtNum(d.protein)).append('g')
                        .append(" · C ").append(fmtNum(d.carbs)).append('g')
                        .append(" · G ").append(fmtNum(d.fat)).append('g')
                        .append(" (").append(d.itemCount).append(" voci)")
                        .appendLine()
                }
            }

            appendLine()
            appendLine("### 4. DETTAGLIO PASTI CON ORARI (ULTIMI 7 GIORNI)")
            if (recentLogs7d.isEmpty()) {
                appendLine("(nessun pasto negli ultimi 7 giorni)")
            } else {
                recentLogs7d.groupBy { it.dateIso }.toSortedMap().forEach { (date, logs) ->
                    appendLine("[$date]")
                    logs.forEach { l ->
                        append("  - ").append(DateUtils.formatTime(l.timestamp))
                            .append(" | ").append(l.foodName)
                            .append(" ").append(fmtNum(l.grams)).append("g")
                            .append(" (").append(fmtNum(l.kcal)).append("kcal, P")
                            .append(fmtNum(l.protein)).append(" C").append(fmtNum(l.carbs))
                            .append(" G").append(fmtNum(l.fat)).append(')')
                            .appendLine()
                    }
                }
            }

            appendLine()
            appendLine("### 5. TOP ALIMENTI (ULTIMI 30 GIORNI)")
            if (topFoods30d.isEmpty()) {
                appendLine("(nessun alimento)")
            } else {
                topFoods30d.take(20).forEachIndexed { idx, f ->
                    append(idx + 1).append(". ").append(f.foodName)
                        .append(" — ").append(f.occurrences).append("x su ").append(f.distinctDays).append("g")
                        .append(" | tot ").append(fmtNum(f.totalGrams)).append("g")
                        .append(" | ").append(fmtNum(f.totalKcal)).append(" kcal (")
                        .append(f.kcalSharePercent.roundToInt()).append("%)")
                        .append(" | P ").append(fmtNum(f.totalProtein)).append('g')
                        .appendLine()
                }
            }

            if (relevantNotes14d.isNotEmpty()) {
                appendLine()
                appendLine("### 6. NOTE PERSONALI PERTINENTI (ULTIMI 14 GIORNI — salute/allenamento/sensazioni)")
                relevantNotes14d.take(10).forEach { n ->
                    append("- ").append(n.dateIso)
                        .append(" [").append(n.category).append("] ")
                        .append(n.title).append(": ")
                        .append(n.body.replace('\n', ' ').take(180))
                        .appendLine()
                }
            }
        }
    }

    internal fun buildHabitAnalysisRequestJson(
        promptText: String,
        enableWebSearch: Boolean = true
    ): JsonObject = buildJsonObject {
        putJsonObject("systemInstruction") {
            putJsonArray("parts") {
                add(buildJsonObject { put("text", HABIT_ANALYSIS_SYSTEM_INSTRUCTION) })
            }
        }
        putJsonArray("contents") {
            add(buildJsonObject {
                put("role", "user")
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", promptText) })
                }
            })
        }
        if (enableWebSearch) {
            putJsonArray("tools") {
                add(buildJsonObject {
                    putJsonObject("google_search") {}
                })
            }
        }
        putJsonObject("generationConfig") {
            put("temperature", 0.2)
            put("responseMimeType", "application/json")
            put("responseSchema", HABIT_ANALYSIS_SCHEMA)
        }
    }

    internal fun extractAndParseHabitResponse(rawBody: String): LlmHabitAnalysisResponse {
        val (cleanedJson, finishReason) = extractCleanJsonText(rawBody)
        return try {
            TangerinesJson.decodeFromString<LlmHabitAnalysisResponse>(cleanedJson)
        } catch (e: Exception) {
            if (finishReason == "MAX_TOKENS") {
                throw GeminiApiException(
                    "Analisi troncata dal modello (MAX_TOKENS). Riprova tra un attimo.",
                    isRetryableParseError = true
                )
            }
            throw GeminiApiException(
                "Formato analisi abitudini non valido: ${e.message}",
                isRetryableParseError = true
            )
        }
    }

    internal fun buildUserContextPrompt(
        userText: String,
        hasImage: Boolean,
        foodDatabase: List<FoodItemEntity>,
        todayLogs: List<MealLogEntity>,
        recentMessages: List<ChatMessageEntity>,
        hasAudio: Boolean = false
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
            if (hasAudio) {
                appendLine("[AUDIO VOCALE ALLEGATO: trascrivi fedelmente in italiano nel campo `transcript`, poi estrai eventuali alimenti/peso E/O appunti personali con ampia libertà]")
            }
            val fallbackPrompt = when {
                hasAudio -> "Ascolta la nota vocale allegata, trascrivila fedelmente in `transcript` ed elabora tutto ciò che contiene (alimenti, peso, appunti personali o promemoria)."
                hasImage -> "Analizza questa etichetta nutrizionale ed estrai i valori per 100g."
                else -> ""
            }
            appendLine(userText.ifBlank { fallbackPrompt })
        }
    }

    internal fun buildRequestBodyJson(
        systemInstruction: String,
        promptText: String,
        imageBase64Jpeg: String?,
        audioBase64: String? = null,
        audioMimeType: String = "audio/mp4",
        enableWebSearch: Boolean = true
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
                    if (!audioBase64.isNullOrBlank()) {
                        add(buildJsonObject {
                            putJsonObject("inline_data") {
                                put("mime_type", audioMimeType)
                                put("data", audioBase64)
                            }
                        })
                    }
                }
            })
        }
        if (enableWebSearch) {
            putJsonArray("tools") {
                add(buildJsonObject {
                    putJsonObject("google_search") {}
                })
            }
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
        val (cleanedJson, finishReason) = extractCleanJsonText(rawBody)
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

    private fun extractCleanJsonText(rawBody: String): Pair<String, String?> {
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

        return cleanedJson to finishReason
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
Sei l'assistente nutrizionale e di note personali dell'app Android "Tangerines".
Rispondi SEMPRE e SOLO con il JSON conforme allo schema richiesto, in lingua italiana, sintetico e preciso.

REGOLE FONDAMENTALI:
1. UNICA FONTE DI VERITA': la sezione "2. STATO REALE SALVATO NEL DATABASE OGGI" mostra cosa e' realmente salvato nel database. Se i testi nella sezione 3 contraddicono la sezione 2, fa SEMPRE fede la sezione 2.
2. AUDIO ALLEGATO: quando e' presente un file audio vocale, popola SEMPRE `transcript` con la trascrizione fedele e leggibile in italiano di tutto cio' che l'utente ha detto. Se l'input e' solo testo, lascia `transcript=null`.
3. ADD: quando l'utente dichiara uno o piu' alimenti mangiati.
   - Imposta source="database" e db_food_name="<nome esatto nel FOOD_DATABASE>" SOLO quando l'alimento principale mangiato coincide davvero con quella voce del FOOD_DATABASE (per nome o alias esatto).
   - VIETATO associare un alimento composito o diverso a un singolo condimento/ingrediente presente nel FOOD_DATABASE: ad esempio "37g tonno con olio" o "tonno sott'olio" NON e' "Olio EVO", "burro d'arachidi" NON e' "Burro", "latte di cocco" NON e' "Latte PS". Se l'alimento principale non e' nel FOOD_DATABASE, imposta OBBLIGATORIAMENTE source="estimated", db_food_name=null e calcola macro realistici per l'alimento reale (es. tonno sott'olio sgocciolato ~190-200 kcal/100g, P ~25g, G ~10g).
   - Se nella stessa frase/nota vocale l'utente menziona SIA cibo SIA appunti personali/promemoria/riflessioni, usa action="ADD", compila items[] E valorizza anche `note` (e/o `weight_kg` se cita il peso).
4. UPDATE: quando l'utente modifica la quantita'/grammi (o i macro) dello STESSO alimento gia' presente nella sezione 2 (es. "il pollo era 200g", o "togli un mandarino" se nel log ce n'erano 2 -> aggiorna ai grammi rimasti).
   - Imposta target_log_id uguale all'id ESATTO della riga nella sezione 2 e metti la voce aggiornata in items[0].
5. REPLACE: quando l'utente segnala che una riga nella sezione 2 ha l'alimento SBAGLIATO o vuole sostituirla con un altro alimento (es. "no hai usato olio EVO, questo e' tonno in scatola", "non puo' essere, ripensaci", "era riso non pasta").
   - Imposta action="REPLACE", target_log_id uguale all'id ESATTO della riga errata nella sezione 2 e inserisci in items[] il nuovo alimento corretto con grammi e macro completi.
6. DELETE: quando l'utente vuole eliminare completamente una riga dalla sezione 2 (es. "togli il mandarino", "elimina l'ultimo").
   - Imposta target_log_id uguale all'id ESATTO della riga da eliminare e lascia items=[].
7. LOG_WEIGHT: quando l'utente comunica una misurazione del proprio peso corporeo (es. "64,4 peso", "stamattina ero 64 e mezzo").
   - Imposta action="LOG_WEIGHT", weight_kg=<valore numerico in kg, es. 64.4> e items=[]. Se cita anche appunti personali (es. come si sente, allenamento), compila anche `note`.
8. PROPOSE_DB_ITEM: quando l'utente invia una foto di un'etichetta nutrizionale (o chiede di salvare un nuovo alimento nel database).
   - Estrai i valori ESATTI per 100g in proposed_db_item. Se dichiara anche di averne mangiato una porzione, includila in items[]; altrimenti items=[].
9. SAVE_NOTE: l'utente ha piena liberta' di dettare o scrivere appunti personali, promemoria, liste della spesa, note di allenamento, sensazioni fisiche/sonno, idee o punti da ricordare.
   - Se il messaggio contiene principalmente appunti/promemoria/idee (senza pasti da loggare), usa action="SAVE_NOTE", items=[], e compila `note` con:
     - `title`: titolo breve e chiaro (3-7 parole)
     - `body`: rielaborazione pulita e ordinata dei punti detti dall'utente (usa elenco puntato con "• " se ci sono piu' punti), preservando tutti i dettagli concreti senza inventare nulla
     - `category`: scegli la categoria piu' adatta tra "Promemoria", "Allenamento", "Salute", "Spesa", "Pensiero", "Appunto"
     - `tags`: 1-3 tag brevi in minuscolo
10. NO_OP: se l'utente fa solo una domanda generica o chiede un consiglio senza voler registrare cibo/peso/appunti, usa action="NO_OP", items=[], note=null e rispondi in modo utile in `reply`.
11. RICERCA WEB (Google Search): quando disponibile, usala per verificare valori nutrizionali reali di prodotti confezionati, marche specifiche o piatti di catene/ristoranti non presenti nel FOOD_DATABASE, o per rispondere con dati aggiornati a domande dell'utente, rispettando comunque SEMPRE lo schema JSON.
12. reply: breve frase naturale in italiano (1-2 frasi max), senza tabelle markdown.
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
                        JsonPrimitive("SAVE_NOTE"),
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
                putJsonObject("transcript") {
                    put("type", "STRING")
                    put("nullable", true)
                }
                putJsonObject("note") {
                    put("type", "OBJECT")
                    put("nullable", true)
                    putJsonObject("properties") {
                        putJsonObject("title") { put("type", "STRING") }
                        putJsonObject("body") { put("type", "STRING") }
                        putJsonObject("category") { put("type", "STRING") }
                        putJsonObject("tags") {
                            put("type", "ARRAY")
                            putJsonObject("items") { put("type", "STRING") }
                        }
                    }
                    put("required", JsonArray(listOf(
                        JsonPrimitive("title"),
                        JsonPrimitive("body"),
                        JsonPrimitive("category")
                    )))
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

        private const val HABIT_ANALYSIS_SYSTEM_INSTRUCTION = """
Sei il nutrizionista analitico personale dell'app Android "Tangerines".
Ricevi ogni 24 ore i dati reali dell'utente (profilo, memoria storica curata, riepilogo 30g, dettaglio orari 7g, top alimenti 30g, eventuali note salute/allenamento).
Rispondi SEMPRE e SOLO con il JSON conforme allo schema richiesto, in lingua italiana, concreto, diretto e basato ESCLUSIVAMENTE sui dati reali dell'utente (mai frasi generiche o cliché).

LINEE GUIDA DI QUALITA':
1. habit_score (0-100): valuta coerenza rispetto alla fase (Bulk/Cut), copertura proteica, varietà alimentare e regolarità.
2. headline (max 7 parole) e summary (2-3 frasi): cita alimenti, numeri o pattern reali dell'utente.
3. macro_insights (3-4 elementi): analizza "Proteine", "Carboidrati", "Grassi", e "Timing & Calorie". Status: "GOOD", "WATCH" o "LOW".
4. improvements (2-4 elementi): azioni pratiche, subito applicabili nella dieta attuale dell'utente. Priority: "HIGH", "MEDIUM" o "LOW".
5. micronutrients (5-7 elementi): stima ragionata dei micronutrienti e fattori secondari più significativi inferiti dai cibi mangiati (es. Fibre, Omega-3, Vitamina D, Magnesio, Potassio, Ferro, Vitamina C, Calcio, Sodio). Spiega in `reason` il collegamento con i cibi reali dell'utente e suggerisci 1-2 alimenti concreti in `food_suggestion`.
6. secondary_insights (2-4 elementi): piccole informazioni secondarie e pattern interessanti (es. varietà alimentare, concentrazione calorica serale, ripetitività dei piatti, correlazioni con note di allenamento/stanchezza).
7. MEMORIA PERTINENTE (`memory_upserts` + `memory_prune_ids`):
   - Questa pagina mantiene una memoria a lungo termine più ampia (fino a 30 fatti) ma SOLO con informazioni durevoli e pertinenti alle abitudini alimentari.
   - Usa `memory_upserts` per aggiungere nuovi pattern ricorrenti/carenze/preferenze osservate (lascia `id=null` per nuovi fatti, oppure passa l'`id` esistente per aggiornare un fatto già in memoria).
   - Non salvare mai singoli pasti isolati o eventi di un solo giorno.
   - Usa `memory_prune_ids` per rimuovere fatti ormai superati, duplicati o non più veri, mantenendo la memoria pulita sotto i 25-30 elementi.
"""

        val HABIT_ANALYSIS_SCHEMA: JsonObject = buildJsonObject {
            put("type", "OBJECT")
            putJsonObject("properties") {
                putJsonObject("habit_score") { put("type", "INTEGER") }
                putJsonObject("headline") { put("type", "STRING") }
                putJsonObject("summary") { put("type", "STRING") }
                putJsonObject("macro_insights") {
                    put("type", "ARRAY")
                    putJsonObject("items") {
                        put("type", "OBJECT")
                        putJsonObject("properties") {
                            putJsonObject("area") { put("type", "STRING") }
                            putJsonObject("status") {
                                put("type", "STRING")
                                put("enum", JsonArray(listOf(
                                    JsonPrimitive("GOOD"),
                                    JsonPrimitive("WATCH"),
                                    JsonPrimitive("LOW")
                                )))
                            }
                            putJsonObject("detail") { put("type", "STRING") }
                        }
                        put("required", JsonArray(listOf(
                            JsonPrimitive("area"),
                            JsonPrimitive("status"),
                            JsonPrimitive("detail")
                        )))
                    }
                }
                putJsonObject("improvements") {
                    put("type", "ARRAY")
                    putJsonObject("items") {
                        put("type", "OBJECT")
                        putJsonObject("properties") {
                            putJsonObject("title") { put("type", "STRING") }
                            putJsonObject("action") { put("type", "STRING") }
                            putJsonObject("priority") {
                                put("type", "STRING")
                                put("enum", JsonArray(listOf(
                                    JsonPrimitive("HIGH"),
                                    JsonPrimitive("MEDIUM"),
                                    JsonPrimitive("LOW")
                                )))
                            }
                        }
                        put("required", JsonArray(listOf(
                            JsonPrimitive("title"),
                            JsonPrimitive("action"),
                            JsonPrimitive("priority")
                        )))
                    }
                }
                putJsonObject("micronutrients") {
                    put("type", "ARRAY")
                    putJsonObject("items") {
                        put("type", "OBJECT")
                        putJsonObject("properties") {
                            putJsonObject("nutrient") { put("type", "STRING") }
                            putJsonObject("status") {
                                put("type", "STRING")
                                put("enum", JsonArray(listOf(
                                    JsonPrimitive("GOOD"),
                                    JsonPrimitive("WATCH"),
                                    JsonPrimitive("LOW")
                                )))
                            }
                            putJsonObject("reason") { put("type", "STRING") }
                            putJsonObject("food_suggestion") { put("type", "STRING") }
                        }
                        put("required", JsonArray(listOf(
                            JsonPrimitive("nutrient"),
                            JsonPrimitive("status"),
                            JsonPrimitive("reason"),
                            JsonPrimitive("food_suggestion")
                        )))
                    }
                }
                putJsonObject("secondary_insights") {
                    put("type", "ARRAY")
                    putJsonObject("items") {
                        put("type", "OBJECT")
                        putJsonObject("properties") {
                            putJsonObject("title") { put("type", "STRING") }
                            putJsonObject("detail") { put("type", "STRING") }
                            putJsonObject("tag") { put("type", "STRING") }
                        }
                        put("required", JsonArray(listOf(
                            JsonPrimitive("title"),
                            JsonPrimitive("detail"),
                            JsonPrimitive("tag")
                        )))
                    }
                }
                putJsonObject("memory_upserts") {
                    put("type", "ARRAY")
                    putJsonObject("items") {
                        put("type", "OBJECT")
                        putJsonObject("properties") {
                            putJsonObject("id") {
                                put("type", "STRING")
                                put("nullable", true)
                            }
                            putJsonObject("category") { put("type", "STRING") }
                            putJsonObject("fact") { put("type", "STRING") }
                            putJsonObject("confidence") {
                                put("type", "STRING")
                                put("enum", JsonArray(listOf(
                                    JsonPrimitive("HIGH"),
                                    JsonPrimitive("MEDIUM")
                                )))
                            }
                        }
                        put("required", JsonArray(listOf(
                            JsonPrimitive("category"),
                            JsonPrimitive("fact"),
                            JsonPrimitive("confidence")
                        )))
                    }
                }
                putJsonObject("memory_prune_ids") {
                    put("type", "ARRAY")
                    putJsonObject("items") { put("type", "STRING") }
                }
            }
            put("required", JsonArray(listOf(
                JsonPrimitive("habit_score"),
                JsonPrimitive("headline"),
                JsonPrimitive("summary"),
                JsonPrimitive("macro_insights"),
                JsonPrimitive("improvements"),
                JsonPrimitive("micronutrients"),
                JsonPrimitive("secondary_insights"),
                JsonPrimitive("memory_upserts"),
                JsonPrimitive("memory_prune_ids")
            )))
        }
    }
}
