package com.yifeng.tangerines.data.repository

import android.content.Context
import android.os.PowerManager
import androidx.room.withTransaction
import com.yifeng.tangerines.data.local.ChatMessageEntity
import com.yifeng.tangerines.data.local.ChatRole
import com.yifeng.tangerines.data.local.DailySummaryPointRow
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.FoodPeriodAggregateRow
import com.yifeng.tangerines.data.local.FoodSource
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.PersonalNoteEntity
import com.yifeng.tangerines.data.local.SyncStatus
import com.yifeng.tangerines.data.local.TangerinesDatabase
import com.yifeng.tangerines.data.local.WeightEntryEntity
import com.yifeng.tangerines.data.prefs.SettingsRepository
import com.yifeng.tangerines.data.remote.GeminiApiClient
import com.yifeng.tangerines.data.remote.GeminiApiException
import com.yifeng.tangerines.data.remote.LlmTrackerResponse
import com.yifeng.tangerines.data.remote.SheetsSyncClient
import com.yifeng.tangerines.data.remote.SheetsSyncResponse
import com.yifeng.tangerines.data.remote.TangerinesJson
import com.yifeng.tangerines.data.remote.TrackerAction
import com.yifeng.tangerines.domain.CsvFoodCodec
import com.yifeng.tangerines.domain.LocalOfflineParser
import com.yifeng.tangerines.domain.MacroCalculator
import com.yifeng.tangerines.domain.OfflineParseOutcome
import com.yifeng.tangerines.domain.WeightAnalytics
import com.yifeng.tangerines.domain.WeightInputParser
import com.yifeng.tangerines.domain.WeightSummary
import com.yifeng.tangerines.domain.model.ChatEntryUi
import com.yifeng.tangerines.domain.model.DailyTotals
import com.yifeng.tangerines.domain.model.DateUtils
import com.yifeng.tangerines.domain.model.ProposedFoodItem
import com.yifeng.tangerines.domain.model.QueuedInputStatus
import com.yifeng.tangerines.domain.model.QueuedUserInput
import com.yifeng.tangerines.sync.SheetsSyncScheduler
import com.yifeng.tangerines.util.ImageLabelHelper
import com.yifeng.tangerines.util.VoiceNoteHelper
import com.yifeng.tangerines.widget.TangerinesWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

sealed interface SendInputOutcome {
    data class Success(val summary: String) : SendInputOutcome
    data object NoOp : SendInputOutcome
    data class Failure(val reason: String) : SendInputOutcome
}

class TrackerRepository(
    private val context: Context,
    private val database: TangerinesDatabase,
    private val settingsRepository: SettingsRepository,
    private val geminiApiClient: GeminiApiClient,
    private val sheetsSyncClient: SheetsSyncClient
) {
    private val foodDao = database.foodItemDao()
    private val mealLogDao = database.mealLogDao()
    private val chatDao = database.chatMessageDao()
    private val weightDao = database.weightEntryDao()
    private val noteDao = database.personalNoteDao()

    private val queueScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inputChannel = Channel<QueuedUserInput>(Channel.UNLIMITED)
    private val canceledQueueIds = ConcurrentHashMap.newKeySet<String>()
    private val reprocessingMessageIds = ConcurrentHashMap.newKeySet<String>()
    private val _queuedInputs = MutableStateFlow<List<QueuedUserInput>>(emptyList())
    val queuedInputsFlow: StateFlow<List<QueuedUserInput>> = _queuedInputs.asStateFlow()

    init {
        queueScope.launch {
            for (queued in inputChannel) {
                if (canceledQueueIds.remove(queued.id)) {
                    _queuedInputs.update { list -> list.filterNot { it.id == queued.id } }
                    continue
                }
                _queuedInputs.update { list ->
                    list.map { if (it.id == queued.id) it.copy(status = QueuedInputStatus.PROCESSING) else it }
                }
                try {
                    sendUserInput(
                        dateIso = queued.dateIso,
                        rawText = queued.text,
                        imagePath = queued.imagePath,
                        audioPath = queued.audioPath,
                        audioDurationMs = queued.audioDurationMs
                    )
                } catch (_: Throwable) {
                    // Errori gestiti internamente con bolla ERROR da sendUserInput
                } finally {
                    _queuedInputs.update { list -> list.filterNot { it.id == queued.id } }
                }
            }
        }
    }

    /**
     * Accoda l'input utente in modalità 100% non bloccante (zero cooldown):
     * l'elemento appare subito come bolla ottimistica in chat ed è elaborato
     * in ordine FIFO dal worker sequenziale (così un messaggio successivo vede i log del precedente).
     */
    fun enqueueUserInput(
        dateIso: String,
        rawText: String,
        imagePath: String? = null
    ): String? {
        val trimmed = rawText.trim()
        if (trimmed.isBlank() && imagePath == null) return null
        val item = QueuedUserInput(
            id = UUID.randomUUID().toString(),
            dateIso = dateIso,
            text = trimmed.ifBlank { "Foto etichetta nutrizionale" },
            imagePath = imagePath,
            createdAt = System.currentTimeMillis(),
            status = QueuedInputStatus.QUEUED
        )
        _queuedInputs.update { it + item }
        inputChannel.trySend(item)
        return item.id
    }

    /**
     * Accoda una registrazione vocale AAC/M4A (es. da Essential Key):
     * il file è già salvato localmente in Tangerines e viene elaborato in sequenza da Gemini.
     */
    fun enqueueAudioInput(
        dateIso: String,
        audioPath: String,
        audioDurationMs: Long
    ): String {
        val label = "Nota vocale (${VoiceNoteHelper.formatDuration(audioDurationMs)})"
        val item = QueuedUserInput(
            id = UUID.randomUUID().toString(),
            dateIso = dateIso,
            text = label,
            audioPath = audioPath,
            audioDurationMs = audioDurationMs,
            createdAt = System.currentTimeMillis(),
            status = QueuedInputStatus.QUEUED
        )
        _queuedInputs.update { it + item }
        inputChannel.trySend(item)
        return item.id
    }

    fun cancelQueuedInput(queueId: String) {
        val target = _queuedInputs.value.firstOrNull { it.id == queueId } ?: return
        if (target.status != QueuedInputStatus.QUEUED) return
        canceledQueueIds.add(queueId)
        _queuedInputs.update { list -> list.filterNot { it.id == queueId } }
    }

    suspend fun ensureStarterFoodsSeeded() {
        val settings = settingsRepository.getSettings()
        if (!settings.starterSeeded && foodDao.count() == 0) {
            foodDao.upsertAll(TangerinesDatabase.STARTER_FOODS)
            settingsRepository.markStarterSeeded()
            TangerinesWidgetUpdater.refreshAll(context)
        }
    }

    fun observeTotalsForDate(dateIso: String): Flow<DailyTotals> {
        return mealLogDao.observeTotalsForDate(dateIso).map { DailyTotals.fromRow(it) }
    }

    fun observeActiveLogsForDate(dateIso: String): Flow<List<MealLogEntity>> =
        mealLogDao.observeActiveForDate(dateIso)

    fun observeWeightForDate(dateIso: String): Flow<WeightEntryEntity?> =
        weightDao.observeForDate(dateIso)

    fun observeFoodTotalsSince(cutoffIso: String?): Flow<List<FoodPeriodAggregateRow>> =
        if (cutoffIso == null) mealLogDao.observeAllFoodTotals() else mealLogDao.observeFoodTotalsSince(cutoffIso)

    fun observePendingSyncCount(): Flow<Int> = combine(
        mealLogDao.observePendingSyncCount(),
        weightDao.observePendingSyncCount()
    ) { pendingMeals, pendingWeights -> pendingMeals + pendingWeights }

    fun observeAllFoods(): Flow<List<FoodItemEntity>> = foodDao.observeAll()

    fun observeWeightSummary(): Flow<WeightSummary> =
        weightDao.observeAllAsc().map { WeightAnalytics.computeSummary(it) }

    fun observeDailyCalorieSummaries(): Flow<List<DailySummaryPointRow>> =
        mealLogDao.observeDailySummariesAsc()

    suspend fun upsertWeight(dateIso: String, weightKg: Double, note: String = "") {
        val cleanKg = WeightAnalytics.round2(weightKg.coerceIn(20.0, 300.0))
        weightDao.upsert(
            WeightEntryEntity(
                dateIso = dateIso,
                weightKg = cleanKg,
                note = note.trim(),
                syncStatus = SyncStatus.PENDING,
                updatedAt = System.currentTimeMillis()
            )
        )
        SheetsSyncScheduler.enqueueSync(context)
    }

    suspend fun deleteWeight(dateIso: String) {
        weightDao.deleteByDate(dateIso)
    }

    fun observeAllNotes(): Flow<List<PersonalNoteEntity>> = noteDao.observeAllActive()

    suspend fun toggleNotePin(noteId: String) {
        val existing = noteDao.getById(noteId) ?: return
        noteDao.setPinned(noteId, !existing.isPinned, System.currentTimeMillis())
    }

    suspend fun updateNote(noteId: String, title: String, body: String, category: String) {
        val cleanTitle = title.trim().ifBlank { "Appunto" }
        val cleanBody = body.trim()
        val cleanCat = category.trim().ifBlank { "Appunto" }
        noteDao.updateContent(noteId, cleanTitle, cleanBody, cleanCat, System.currentTimeMillis())
    }

    suspend fun deleteNote(noteId: String) {
        noteDao.softDelete(noteId, System.currentTimeMillis())
    }

    fun observeChatEntries(dateIso: String): Flow<List<ChatEntryUi>> {
        return combine(
            chatDao.observeForDate(dateIso),
            mealLogDao.observeActiveForDate(dateIso),
            noteDao.observeActiveForDate(dateIso)
        ) { messages, logs, notes ->
            val logsByMessageId = logs.groupBy { it.chatMessageId }
            val notesByMessageId = notes.groupBy { it.chatMessageId }
            messages.map { msg ->
                val attachedLogs = logsByMessageId[msg.id].orEmpty()
                val attachedNotes = notesByMessageId[msg.id].orEmpty()
                val proposed = msg.proposedFoodJson?.let { raw ->
                    runCatching {
                        TangerinesJson.decodeFromString<ProposedFoodItem>(raw)
                    }.getOrNull()
                }
                ChatEntryUi(
                    message = msg,
                    items = attachedLogs,
                    notes = attachedNotes,
                    proposedFood = proposed
                )
            }
        }
    }

    suspend fun getFoodById(id: String): FoodItemEntity? = foodDao.getById(id)

    /**
     * Rielabora con Gemini una nota vocale già salvata in Chat (es. registrata offline o dopo un errore).
     * Protetto da deduplicazione per evitare doppie chiamate su tap rapidi ripetuti.
     */
    suspend fun reprocessVoiceMessage(messageId: String): SendInputOutcome {
        if (!reprocessingMessageIds.add(messageId)) return SendInputOutcome.NoOp
        return try {
            val msg = chatDao.getById(messageId) ?: return SendInputOutcome.NoOp
            val audioPath = msg.audioPath ?: return SendInputOutcome.NoOp
            processSavedAudioMessage(
                userMessage = msg,
                dateIso = msg.dateIso,
                audioPath = audioPath,
                audioDurationMs = msg.audioDurationMs
            )
        } finally {
            reprocessingMessageIds.remove(messageId)
        }
    }

    suspend fun sendUserInput(
        dateIso: String,
        rawText: String,
        imagePath: String? = null,
        audioPath: String? = null,
        audioDurationMs: Long? = null
    ): SendInputOutcome {
        val trimmedText = rawText.trim()
        if (trimmedText.isBlank() && imagePath == null && audioPath == null) return SendInputOutcome.NoOp

        val now = System.currentTimeMillis()
        val initialBubbleText = when {
            audioPath != null -> "Nota vocale (${VoiceNoteHelper.formatDuration(audioDurationMs)})"
            trimmedText.isNotBlank() -> trimmedText
            else -> "Foto etichetta nutrizionale"
        }
        val userMessage = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            dateIso = dateIso,
            timestamp = now,
            role = ChatRole.USER,
            text = initialBubbleText,
            imagePath = imagePath,
            audioPath = audioPath,
            audioDurationMs = audioDurationMs
        )
        chatDao.insert(userMessage)

        // 0. Nota vocale audio persistita (Essential Key): invia l'audio direttamente a Gemini multimodale
        if (audioPath != null) {
            return processSavedAudioMessage(
                userMessage = userMessage,
                dateIso = dateIso,
                audioPath = audioPath,
                audioDurationMs = audioDurationMs
            )
        }

        // 1. Riconoscimento deterministico immediato peso corporeo in chat / voce ("peso 62.8", "64,4 peso", "62,85 kg")
        if (imagePath == null) {
            val parsedWeight = WeightInputParser.parseWeightKg(trimmedText)
            if (parsedWeight != null) {
                val confirmation = commitWeightAndBuildConfirmation(dateIso, parsedWeight)
                chatDao.insert(
                    ChatMessageEntity(
                        id = UUID.randomUUID().toString(),
                        dateIso = dateIso,
                        timestamp = now + 1,
                        role = ChatRole.ASSISTANT,
                        text = confirmation,
                        actionType = "WEIGHT"
                    )
                )
                return SendInputOutcome.Success(confirmation)
            }
        }

        val foods = foodDao.getAll()
        val todayLogs = mealLogDao.getActiveForDate(dateIso)
        val recentMessages = chatDao.getRecentForDate(dateIso, limit = 6)
            .reversed()
            .filter { it.id != userMessage.id }
            .takeLast(5)
        val settings = settingsRepository.getSettings()
        val online = ImageLabelHelper.isNetworkAvailable(context)

        // 1b. Fast Path locale istantaneo (~5ms, zero attesa rete) per aggiunte certe al 100% nel FoodDatabase
        if (imagePath == null) {
            val fastAdd = LocalOfflineParser.tryInstantDatabaseAdd(trimmedText, foods)
            if (fastAdd != null) {
                return applyParsedResponse(dateIso, fastAdd, foods, todayLogs, isOffline = false)
            }
        }

        // 2. Foto etichetta richiede Gemini multimodale
        if (imagePath != null) {
            if (!settings.hasGeminiKey) {
                val msg = "Configura la tua API key Gemini nelle Impostazioni per leggere automaticamente le etichette nutrizionali."
                insertAssistantError(dateIso, msg)
                return SendInputOutcome.Failure(msg)
            }
            if (!online) {
                val msg = "Sei offline: la lettura foto etichette richiede connessione. Riprova appena torna la rete."
                insertAssistantError(dateIso, msg)
                return SendInputOutcome.Failure(msg)
            }
            val base64 = ImageLabelHelper.encodeImageToBase64Jpeg(imagePath)
            if (base64 == null) {
                val msg = "Impossibile leggere l'immagine selezionata."
                insertAssistantError(dateIso, msg)
                return SendInputOutcome.Failure(msg)
            }
            return try {
                val parsed = geminiApiClient.parseInput(
                    apiKey = settings.geminiApiKey,
                    model = settings.geminiModel,
                    userText = trimmedText,
                    imageBase64Jpeg = base64,
                    foodDatabase = foods,
                    todayLogs = todayLogs,
                    recentMessages = recentMessages,
                    enableWebSearch = settings.geminiWebSearchEnabled
                )
                applyParsedResponse(dateIso, parsed, foods, todayLogs, isOffline = false)
            } catch (e: Exception) {
                val msg = e.message ?: "Errore durante l'analisi dell'etichetta."
                insertAssistantError(dateIso, msg)
                SendInputOutcome.Failure(msg)
            }
        }

        // 3. Input testuale / vocale: se Gemini configurato e online, chiama Gemini (con fallback offline)
        if (settings.hasGeminiKey && online) {
            try {
                val parsed = geminiApiClient.parseInput(
                    apiKey = settings.geminiApiKey,
                    model = settings.geminiModel,
                    userText = trimmedText,
                    imageBase64Jpeg = null,
                    foodDatabase = foods,
                    todayLogs = todayLogs,
                    recentMessages = recentMessages,
                    enableWebSearch = settings.geminiWebSearchEnabled
                )
                return applyParsedResponse(dateIso, parsed, foods, todayLogs, isOffline = false)
            } catch (e: GeminiApiException) {
                if (e.isNetworkError) {
                    val offlineResult = LocalOfflineParser.parse(trimmedText, foods, todayLogs)
                    if (offlineResult is OfflineParseOutcome.Matched) {
                        return applyParsedResponse(dateIso, offlineResult.response, foods, todayLogs, isOffline = true)
                    }
                }
                val msg = e.message ?: "Errore chiamata Gemini."
                insertAssistantError(dateIso, msg)
                return SendInputOutcome.Failure(msg)
            } catch (e: Exception) {
                val msg = e.message ?: "Errore imprevisto durante il parsing."
                insertAssistantError(dateIso, msg)
                return SendInputOutcome.Failure(msg)
            }
        }

        // 4. Modalità offline o senza API key: parser locale deterministico sui fissi in FoodDatabase
        return when (val offline = LocalOfflineParser.parse(trimmedText, foods, todayLogs)) {
            is OfflineParseOutcome.Matched -> {
                applyParsedResponse(dateIso, offline.response, foods, todayLogs, isOffline = true)
            }
            is OfflineParseOutcome.Unmatched -> {
                val hint = if (!settings.hasGeminiKey) {
                    "${offline.reason}\nAggiungi l'alimento nel FoodDatabase oppure inserisci la tua Gemini API key nelle Impostazioni per stimare alimenti liberi."
                } else {
                    "${offline.reason}\nSei offline: sono disponibili subito tutti gli alimenti presenti nel FoodDatabase locale."
                }
                insertAssistantError(dateIso, hint)
                SendInputOutcome.Failure(offline.reason)
            }
        }
    }

    private suspend fun processSavedAudioMessage(
        userMessage: ChatMessageEntity,
        dateIso: String,
        audioPath: String,
        audioDurationMs: Long?
    ): SendInputOutcome {
        // Mantiene la CPU sveglia durante upload/parsing Gemini anche quando la nota è partita a schermo spento
        val uploadWakeLock = runCatching {
            val pm = context.getSystemService(PowerManager::class.java)
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tangerines:essential_audio_upload")?.apply {
                setReferenceCounted(false)
                acquire(90_000L)
            }
        }.getOrNull()

        return try {
            val foods = foodDao.getAll()
            val todayLogs = mealLogDao.getActiveForDate(dateIso)
            val recentMessages = chatDao.getRecentForDate(dateIso, limit = 6)
                .reversed()
                .filter { it.id != userMessage.id }
                .takeLast(5)
            val settings = settingsRepository.getSettings()
            val online = ImageLabelHelper.isNetworkAvailable(context)

            if (!settings.hasGeminiKey) {
                val msg = "Audio salvato in Tangerines. Configura la Gemini API key nelle Impostazioni e premi \"Analizza\" per elaborarlo."
                insertAssistantError(dateIso, msg)
                return SendInputOutcome.Failure(msg)
            }
            if (!online) {
                val msg = "Audio salvato in Tangerines (sei offline). Appena torna la rete premi \"Analizza\" sulla nota vocale."
                insertAssistantError(dateIso, msg)
                return SendInputOutcome.Failure(msg)
            }
            val audioBase64 = VoiceNoteHelper.encodeAudioToBase64(audioPath)
            if (audioBase64 == null) {
                val msg = "Impossibile leggere il file audio salvato."
                insertAssistantError(dateIso, msg)
                return SendInputOutcome.Failure(msg)
            }

            try {
                val parsed = geminiApiClient.parseInput(
                    apiKey = settings.geminiApiKey,
                    model = settings.geminiModel,
                    userText = "",
                    imageBase64Jpeg = null,
                    foodDatabase = foods,
                    todayLogs = todayLogs,
                    recentMessages = recentMessages,
                    audioBase64 = audioBase64,
                    audioMimeType = "audio/mp4",
                    enableWebSearch = settings.geminiWebSearchEnabled
                )
                // Aggiorna la bolla utente con la trascrizione fedele mantenendo l'audio allegato
                parsed.transcript?.trim()?.takeIf { it.isNotBlank() }?.let { transcript ->
                    chatDao.updateMessageTextKeepTimestamp(userMessage.id, transcript)
                }
                applyParsedResponse(
                    dateIso = dateIso,
                    response = parsed,
                    foods = foods,
                    todayLogs = todayLogs,
                    isOffline = false,
                    sourceAudioPath = audioPath,
                    sourceAudioDurationMs = audioDurationMs
                )
            } catch (e: Exception) {
                val msg = "Audio salvato, ma errore Gemini: ${e.message ?: "riprova con Analizza"}"
                insertAssistantError(dateIso, msg)
                SendInputOutcome.Failure(msg)
            }
        } finally {
            runCatching {
                if (uploadWakeLock != null && uploadWakeLock.isHeld) {
                    uploadWakeLock.release()
                }
            }
        }
    }

    /**
     * Esegue prima le transazioni Room e genera SEMPRE il testo di conferma a partire
     * dalle entità effettivamente salvate nel DB (Single Source of Truth), rendendo impossibile
     * qualsiasi disallineamento tra il messaggio testuale e la card nutrizionale sottostante.
     */
    private suspend fun applyParsedResponse(
        dateIso: String,
        response: LlmTrackerResponse,
        foods: List<FoodItemEntity>,
        todayLogs: List<MealLogEntity>,
        isOffline: Boolean,
        sourceAudioPath: String? = null,
        sourceAudioDurationMs: Long? = null
    ): SendInputOutcome {
        val assistantMsgId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val action = response.action.uppercase(Locale.ROOT)
        var mutatedLogs = false

        // Eventuale peso corporeo restituito da Gemini (azione LOG_WEIGHT o messaggio combinato peso + pasto)
        val weightConfirmation = response.weightKg
            ?.takeIf { it in 30.0..250.0 }
            ?.let { commitWeightAndBuildConfirmation(dateIso, it) }

        // Eventuale appunto personale estratto (standalone SAVE_NOTE oppure combinato a cibo/peso)
        val pendingNote = response.note?.takeIf {
            it.title.isNotBlank() || it.body.isNotBlank()
        }?.let { n ->
            PersonalNoteEntity(
                id = UUID.randomUUID().toString(),
                dateIso = dateIso,
                timestamp = now,
                title = n.title.trim().ifBlank { "Appunto vocale" },
                body = n.body.trim().ifBlank { response.transcript?.trim().orEmpty() },
                category = n.category.trim().ifBlank { "Appunto" },
                tags = n.tags.map { it.trim().lowercase(Locale.ITALIAN) }.filter { it.isNotBlank() }.distinct().joinToString(", "),
                audioPath = sourceAudioPath,
                audioDurationMs = sourceAudioDurationMs,
                chatMessageId = assistantMsgId,
                isPinned = false,
                isDeleted = false,
                updatedAt = now
            )
        }

        val proposedJson = response.proposedDbItem?.let { p ->
            TangerinesJson.encodeToString(
                ProposedFoodItem.serializer(),
                ProposedFoodItem(
                    name = p.name.trim(),
                    aliases = p.aliases.trim(),
                    kcalPer100g = MacroCalculator.round1(p.kcalPer100g),
                    proteinPer100g = MacroCalculator.round1(p.proteinPer100g),
                    carbsPer100g = MacroCalculator.round1(p.carbsPer100g),
                    fatPer100g = MacroCalculator.round1(p.fatPer100g),
                    unitWeightGrams = p.unitWeightGrams?.takeIf { it > 0.0 }?.let(MacroCalculator::round1),
                    unitLabel = p.unitLabel?.trim()?.takeIf { it.isNotBlank() }
                )
            )
        }

        var deterministicReply: String? = null
        var effectiveActionType: String = if (isOffline) "OFFLINE_$action" else action
        var outcome: SendInputOutcome = SendInputOutcome.NoOp
        var earlyFailure: SendInputOutcome.Failure? = null

        database.withTransaction {
            when (action) {
                TrackerAction.ADD -> {
                    val newLogs = response.items.mapNotNull { item ->
                        if (item.grams <= 0.0 && item.kcal <= 0.0) return@mapNotNull null
                        val calc = MacroCalculator.resolveHybridItem(item, foods)
                        calc.foodItemId?.let { foodDao.incrementUsage(it) }
                        MealLogEntity(
                            id = UUID.randomUUID().toString(),
                            dateIso = dateIso,
                            timestamp = now,
                            foodName = calc.resolvedName,
                            foodItemId = calc.foodItemId,
                            grams = calc.grams,
                            kcal = calc.kcal,
                            protein = calc.protein,
                            carbs = calc.carbs,
                            fat = calc.fat,
                            source = calc.source,
                            chatMessageId = assistantMsgId,
                            syncStatus = SyncStatus.PENDING,
                            isDeleted = false,
                            updatedAt = now
                        )
                    }
                    if (newLogs.isNotEmpty()) {
                        mealLogDao.upsertAll(newLogs)
                        mutatedLogs = true
                        val foodReply = formatAddedLogsConfirmation(newLogs, isOffline)
                        deterministicReply = listOfNotNull(foodReply, weightConfirmation).joinToString(" ")
                        outcome = SendInputOutcome.Success(deterministicReply!!)
                    } else if (weightConfirmation != null) {
                        deterministicReply = weightConfirmation
                        effectiveActionType = "WEIGHT"
                        outcome = SendInputOutcome.Success(weightConfirmation)
                    } else {
                        deterministicReply = response.reply.ifBlank { "Dimmi pure cosa hai mangiato o il tuo peso." }
                        effectiveActionType = TrackerAction.NO_OP
                        outcome = SendInputOutcome.NoOp
                    }
                }

                TrackerAction.UPDATE, TrackerAction.REPLACE -> {
                    val fallbackName = if (action == TrackerAction.UPDATE) {
                        response.items.firstOrNull()?.name
                    } else {
                        null
                    }
                    val target = resolveTargetLog(response.targetLogId, fallbackName, todayLogs)
                    val firstItem = response.items.firstOrNull()

                    if (target == null || firstItem == null) {
                        val errText = "Non ho trovato una voce corrispondente nei pasti salvati di questa giornata da modificare."
                        insertAssistantError(dateIso, errText)
                        earlyFailure = SendInputOutcome.Failure(errText)
                        return@withTransaction
                    }

                    val oldMessageId = target.chatMessageId
                    val oldFoodName = target.foodName
                    val oldGrams = target.grams

                    val freshCalc = MacroCalculator.resolveHybridItem(firstItem, foods)
                    val isSameFood = action != TrackerAction.REPLACE && (
                        (target.foodItemId != null && freshCalc.foodItemId == target.foodItemId) ||
                            MacroCalculator.normalizeText(firstItem.name) == MacroCalculator.normalizeText(target.foodName) ||
                            MacroCalculator.normalizeText(freshCalc.resolvedName) == MacroCalculator.normalizeText(target.foodName)
                        )

                    val updatedPrimary = if (isSameFood) {
                        val targetGrams = if (firstItem.grams > 0.0) firstItem.grams else target.grams
                        val linked = target.foodItemId?.let { id -> foods.firstOrNull { it.id == id } }
                        if (linked != null) {
                            MacroCalculator.recalculateForNewGrams(target, linked, targetGrams, now)
                        } else if (firstItem.kcal > 0.0 && abs(targetGrams - target.grams) < 0.1) {
                            target.copy(
                                kcal = freshCalc.kcal,
                                protein = freshCalc.protein,
                                carbs = freshCalc.carbs,
                                fat = freshCalc.fat,
                                syncStatus = SyncStatus.PENDING,
                                updatedAt = now
                            )
                        } else {
                            MacroCalculator.recalculateForNewGrams(target, null, targetGrams, now)
                        }
                    } else {
                        // Sostituzione vera dell'alimento (es. da "Olio EVO" a "Tonno in scatola"):
                        // NON eredita mai il vecchio foodItemId!
                        val targetGrams = if (freshCalc.grams > 0.0) freshCalc.grams else target.grams
                        val finalCalc = if (freshCalc.foodItemId != null) {
                            val newDbFood = foods.first { it.id == freshCalc.foodItemId }
                            foodDao.incrementUsage(newDbFood.id)
                            MacroCalculator.calculateFromDatabase(newDbFood, targetGrams)
                        } else {
                            val scale = if (freshCalc.grams > 0.0) targetGrams / freshCalc.grams else 1.0
                            freshCalc.copy(
                                grams = MacroCalculator.round1(targetGrams),
                                kcal = MacroCalculator.round1(freshCalc.kcal * scale),
                                protein = MacroCalculator.round1(freshCalc.protein * scale),
                                carbs = MacroCalculator.round1(freshCalc.carbs * scale),
                                fat = MacroCalculator.round1(freshCalc.fat * scale)
                            )
                        }
                        target.copy(
                            foodName = finalCalc.resolvedName,
                            foodItemId = finalCalc.foodItemId,
                            grams = finalCalc.grams,
                            kcal = finalCalc.kcal,
                            protein = finalCalc.protein,
                            carbs = finalCalc.carbs,
                            fat = finalCalc.fat,
                            source = finalCalc.source,
                            syncStatus = SyncStatus.PENDING,
                            updatedAt = now
                        )
                    }.copy(chatMessageId = assistantMsgId)

                    val extraReplacementLogs = response.items.drop(1).mapNotNull { extra ->
                        if (extra.grams <= 0.0 && extra.kcal <= 0.0) return@mapNotNull null
                        val c = MacroCalculator.resolveHybridItem(extra, foods)
                        c.foodItemId?.let { foodDao.incrementUsage(it) }
                        MealLogEntity(
                            id = UUID.randomUUID().toString(),
                            dateIso = dateIso,
                            timestamp = now,
                            foodName = c.resolvedName,
                            foodItemId = c.foodItemId,
                            grams = c.grams,
                            kcal = c.kcal,
                            protein = c.protein,
                            carbs = c.carbs,
                            fat = c.fat,
                            source = c.source,
                            chatMessageId = assistantMsgId,
                            syncStatus = SyncStatus.PENDING,
                            isDeleted = false,
                            updatedAt = now
                        )
                    }

                    val committed = listOf(updatedPrimary) + extraReplacementLogs
                    mealLogDao.upsertAll(committed)
                    mutatedLogs = true

                    markPreviousBubbleSupersededIfEmpty(
                        oldMessageId = oldMessageId,
                        newMessageId = assistantMsgId,
                        note = "Voce aggiornata sotto (era $oldFoodName · ${oldGrams.roundToInt()}g)."
                    )

                    deterministicReply = when {
                        committed.size > 1 -> {
                            val totKcal = committed.sumOf { it.kcal }.roundToInt()
                            "Sostituito $oldFoodName con ${committed.size} alimenti ($totKcal kcal)."
                        }
                        !isSameFood || !updatedPrimary.foodName.equals(oldFoodName, ignoreCase = true) -> {
                            "Sostituito $oldFoodName con ${updatedPrimary.foodName} (${updatedPrimary.grams.roundToInt()}g · ${updatedPrimary.kcal.roundToInt()} kcal)."
                        }
                        else -> {
                            "Aggiornato: ${updatedPrimary.foodName} (${updatedPrimary.grams.roundToInt()}g · ${updatedPrimary.kcal.roundToInt()} kcal)."
                        }
                    }
                    outcome = SendInputOutcome.Success(deterministicReply!!)
                }

                TrackerAction.DELETE -> {
                    val target = resolveTargetLog(
                        response.targetLogId,
                        response.items.firstOrNull()?.name,
                        todayLogs
                    )
                    if (target == null) {
                        val errText = "Non ho trovato la voce da eliminare nei pasti di questa giornata."
                        insertAssistantError(dateIso, errText)
                        earlyFailure = SendInputOutcome.Failure(errText)
                        return@withTransaction
                    }

                    mealLogDao.upsert(
                        target.copy(
                            isDeleted = true,
                            syncStatus = SyncStatus.PENDING,
                            updatedAt = now
                        )
                    )
                    mutatedLogs = true

                    markPreviousBubbleSupersededIfEmpty(
                        oldMessageId = target.chatMessageId,
                        newMessageId = assistantMsgId,
                        note = "Voce rimossa (${target.foodName} · ${target.grams.roundToInt()}g)."
                    )

                    deterministicReply = "Rimosso: ${target.foodName} (${target.grams.roundToInt()}g · ${target.kcal.roundToInt()} kcal)."
                    outcome = SendInputOutcome.Success(deterministicReply!!)
                }

                TrackerAction.LOG_WEIGHT -> {
                    if (weightConfirmation != null) {
                        deterministicReply = weightConfirmation
                        effectiveActionType = "WEIGHT"
                        outcome = SendInputOutcome.Success(weightConfirmation)
                    } else {
                        val errText = "Non ho riconosciuto il valore in kg. Scrivi ad esempio \"peso 64,4\"."
                        insertAssistantError(dateIso, errText)
                        earlyFailure = SendInputOutcome.Failure(errText)
                        return@withTransaction
                    }
                }

                TrackerAction.PROPOSE_DB_ITEM -> {
                    val newLogs = response.items.mapNotNull { item ->
                        if (item.grams <= 0.0) return@mapNotNull null
                        val proposed = response.proposedDbItem
                        val calc = if (proposed != null && proposed.kcalPer100g > 0.0) {
                            val tempFood = FoodItemEntity(
                                id = "",
                                name = proposed.name,
                                kcalPer100g = proposed.kcalPer100g,
                                proteinPer100g = proposed.proteinPer100g,
                                carbsPer100g = proposed.carbsPer100g,
                                fatPer100g = proposed.fatPer100g
                            )
                            MacroCalculator.calculateFromDatabase(tempFood, item.grams).copy(foodItemId = null)
                        } else {
                            MacroCalculator.resolveHybridItem(item, foods)
                        }
                        MealLogEntity(
                            id = UUID.randomUUID().toString(),
                            dateIso = dateIso,
                            timestamp = now,
                            foodName = calc.resolvedName,
                            foodItemId = calc.foodItemId,
                            grams = calc.grams,
                            kcal = calc.kcal,
                            protein = calc.protein,
                            carbs = calc.carbs,
                            fat = calc.fat,
                            source = calc.source,
                            chatMessageId = assistantMsgId,
                            syncStatus = SyncStatus.PENDING,
                            isDeleted = false,
                            updatedAt = now
                        )
                    }
                    if (newLogs.isNotEmpty()) {
                        mealLogDao.upsertAll(newLogs)
                        mutatedLogs = true
                        deterministicReply = "Etichetta estratta e registrato: ${newLogs.first().foodName} (${newLogs.first().grams.roundToInt()}g · ${newLogs.first().kcal.roundToInt()} kcal)."
                    } else {
                        deterministicReply = response.proposedDbItem?.let {
                            "Etichetta estratta per ${it.name} (${it.kcalPer100g.roundToInt()} kcal/100g). Puoi salvarla nel FoodDatabase."
                        } ?: response.reply.ifBlank { "Etichetta analizzata." }
                    }
                    outcome = SendInputOutcome.Success(deterministicReply!!)
                }

                TrackerAction.SAVE_NOTE -> {
                    if (pendingNote != null) {
                        noteDao.upsert(pendingNote)
                        val noteReply = "Appunto salvato (${pendingNote.category}): ${pendingNote.title}."
                        deterministicReply = listOfNotNull(noteReply, weightConfirmation).joinToString(" ")
                        effectiveActionType = TrackerAction.SAVE_NOTE
                        outcome = SendInputOutcome.Success(deterministicReply!!)
                    } else {
                        val fallbackBody = response.transcript?.trim().orEmpty().ifBlank { response.reply.trim() }
                        if (fallbackBody.isNotBlank()) {
                            val fallbackNote = PersonalNoteEntity(
                                id = UUID.randomUUID().toString(),
                                dateIso = dateIso,
                                timestamp = now,
                                title = "Nota personale",
                                body = fallbackBody,
                                category = "Appunto",
                                audioPath = sourceAudioPath,
                                audioDurationMs = sourceAudioDurationMs,
                                chatMessageId = assistantMsgId,
                                updatedAt = now
                            )
                            noteDao.upsert(fallbackNote)
                            deterministicReply = "Appunto salvato."
                            effectiveActionType = TrackerAction.SAVE_NOTE
                            outcome = SendInputOutcome.Success("Appunto salvato.")
                        } else {
                            deterministicReply = response.reply.ifBlank { "Nota ricevuta." }
                            effectiveActionType = TrackerAction.NO_OP
                            outcome = SendInputOutcome.NoOp
                        }
                    }
                }

                else -> {
                    if (pendingNote != null) {
                        noteDao.upsert(pendingNote)
                        val noteReply = "Appunto salvato (${pendingNote.category}): ${pendingNote.title}."
                        deterministicReply = listOfNotNull(weightConfirmation, noteReply).joinToString(" ")
                        effectiveActionType = TrackerAction.SAVE_NOTE
                        outcome = SendInputOutcome.Success(deterministicReply!!)
                    } else {
                        deterministicReply = weightConfirmation
                            ?: response.reply.ifBlank { "Dimmi pure cosa hai mangiato, il tuo peso o un appunto da salvare." }
                        effectiveActionType = if (weightConfirmation != null) "WEIGHT" else TrackerAction.NO_OP
                        outcome = if (weightConfirmation != null) {
                            SendInputOutcome.Success(weightConfirmation)
                        } else {
                            SendInputOutcome.NoOp
                        }
                    }
                }
            }

            // Se nella stessa voce/messaggio (es. ADD o LOG_WEIGHT) era presente anche un appunto personale, salvalo atomicamente!
            if (pendingNote != null && action != TrackerAction.SAVE_NOTE && effectiveActionType != TrackerAction.SAVE_NOTE) {
                noteDao.upsert(pendingNote)
                val noteTail = "Appunto salvato: ${pendingNote.title}."
                deterministicReply = listOfNotNull(deterministicReply?.takeIf { it.isNotBlank() }, noteTail).joinToString(" ")
            }

            chatDao.insert(
                ChatMessageEntity(
                    id = assistantMsgId,
                    dateIso = dateIso,
                    timestamp = now + 1,
                    role = ChatRole.ASSISTANT,
                    text = deterministicReply ?: "Fatto.",
                    actionType = effectiveActionType,
                    proposedFoodJson = proposedJson,
                    proposedFoodSaved = false
                )
            )
        }

        earlyFailure?.let { return it }

        if (mutatedLogs) {
            onLogsMutated()
        }
        return outcome
    }

    private suspend fun commitWeightAndBuildConfirmation(dateIso: String, weightKg: Double): String {
        upsertWeight(dateIso = dateIso, weightKg = weightKg)
        val summary = WeightAnalytics.computeSummary(weightDao.getAllAsc())
        val avgText = summary.sevenDayAvgKg?.let {
            String.format(Locale.ITALIAN, " · Media 7gg: %.2f kg", it)
        }.orEmpty()
        val weightFmt = String.format(Locale.ITALIAN, "%.2f kg", weightKg)
        return "Peso registrato: $weightFmt$avgText."
    }

    private fun formatAddedLogsConfirmation(logs: List<MealLogEntity>, isOffline: Boolean): String {
        val prefix = if (isOffline) "Registrato offline" else "Aggiunto"
        return if (logs.size == 1) {
            val l = logs.first()
            "$prefix: ${l.foodName} (${l.grams.roundToInt()}g · ${l.kcal.roundToInt()} kcal)."
        } else {
            val totalKcal = logs.sumOf { it.kcal }.roundToInt()
            val pluralPrefix = if (isOffline) "Registrati offline" else "Aggiunti"
            "$pluralPrefix ${logs.size} alimenti ($totalKcal kcal)."
        }
    }

    private suspend fun markPreviousBubbleSupersededIfEmpty(
        oldMessageId: String?,
        newMessageId: String,
        note: String
    ) {
        if (oldMessageId.isNullOrBlank() || oldMessageId == newMessageId) return
        val remaining = mealLogDao.getActiveByMessageId(oldMessageId)
        if (remaining.isEmpty()) {
            chatDao.updateMessageTextKeepTimestamp(oldMessageId, note)
        }
    }

    suspend fun updateLogGrams(logId: String, newGrams: Double) {
        val mutated = database.withTransaction {
            val existing = mealLogDao.getById(logId) ?: return@withTransaction false
            val linkedFood = existing.foodItemId?.let { foodDao.getById(it) }
            val updated = MacroCalculator.recalculateForNewGrams(existing, linkedFood, newGrams)
            mealLogDao.upsert(updated)
            syncParentBubbleHeaderIfSingleItem(updated)
            true
        }
        if (mutated) onLogsMutated()
    }

    suspend fun replaceLogWithDatabaseFood(logId: String, foodId: String, grams: Double) {
        val mutated = database.withTransaction {
            val existing = mealLogDao.getById(logId) ?: return@withTransaction false
            val food = foodDao.getById(foodId) ?: return@withTransaction false
            val calc = MacroCalculator.calculateFromDatabase(food, grams.coerceAtLeast(1.0))
            foodDao.incrementUsage(food.id)
            val updated = existing.copy(
                foodName = calc.resolvedName,
                foodItemId = food.id,
                grams = calc.grams,
                kcal = calc.kcal,
                protein = calc.protein,
                carbs = calc.carbs,
                fat = calc.fat,
                source = FoodSource.DATABASE,
                syncStatus = SyncStatus.PENDING,
                updatedAt = System.currentTimeMillis()
            )
            mealLogDao.upsert(updated)
            syncParentBubbleHeaderIfSingleItem(updated)
            true
        }
        if (mutated) onLogsMutated()
    }

    suspend fun updateLogCustomDetails(
        logId: String,
        foodName: String,
        grams: Double,
        kcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double
    ) {
        val mutated = database.withTransaction {
            val existing = mealLogDao.getById(logId) ?: return@withTransaction false
            val cleanName = foodName.trim().ifBlank { existing.foodName }
            val updated = existing.copy(
                foodName = cleanName,
                foodItemId = null,
                grams = MacroCalculator.round1(grams.coerceAtLeast(1.0)),
                kcal = MacroCalculator.round1(kcal.coerceAtLeast(0.0)),
                protein = MacroCalculator.round1(protein.coerceAtLeast(0.0)),
                carbs = MacroCalculator.round1(carbs.coerceAtLeast(0.0)),
                fat = MacroCalculator.round1(fat.coerceAtLeast(0.0)),
                source = FoodSource.ESTIMATED,
                syncStatus = SyncStatus.PENDING,
                updatedAt = System.currentTimeMillis()
            )
            mealLogDao.upsert(updated)
            syncParentBubbleHeaderIfSingleItem(updated)
            true
        }
        if (mutated) onLogsMutated()
    }

    private suspend fun syncParentBubbleHeaderIfSingleItem(updated: MealLogEntity) {
        val msgId = updated.chatMessageId ?: return
        val siblings = mealLogDao.getActiveByMessageId(msgId)
        if (siblings.size != 1) return
        val msg = chatDao.getById(msgId) ?: return
        if (msg.proposedFoodJson != null) return

        val newText = if (msgId.startsWith("counter-")) {
            val unitW = updated.foodItemId?.let { foodDao.getById(it)?.unitWeightGrams }?.takeIf { it > 0.0 }
            val pieces = unitW?.let { (updated.grams / it).roundToInt().coerceAtLeast(1) }
            if (pieces != null) {
                "Contatore rapido: $pieces × ${updated.foodName} (${updated.grams.roundToInt()}g · ${updated.kcal.roundToInt()} kcal)."
            } else {
                "Aggiornato: ${updated.foodName} (${updated.grams.roundToInt()}g · ${updated.kcal.roundToInt()} kcal)."
            }
        } else {
            "Registrato: ${updated.foodName} (${updated.grams.roundToInt()}g · ${updated.kcal.roundToInt()} kcal)."
        }
        chatDao.updateMessageTextKeepTimestamp(msgId, newText)
    }

    suspend fun deleteLog(logId: String) {
        val mutated = database.withTransaction {
            val existing = mealLogDao.getById(logId) ?: return@withTransaction false
            mealLogDao.upsert(
                existing.copy(
                    isDeleted = true,
                    syncStatus = SyncStatus.PENDING,
                    updatedAt = System.currentTimeMillis()
                )
            )
            markPreviousBubbleSupersededIfEmpty(
                oldMessageId = existing.chatMessageId,
                newMessageId = "",
                note = "Voce rimossa (${existing.foodName} · ${existing.grams.roundToInt()}g)."
            )
            true
        }
        if (mutated) onLogsMutated()
    }

    suspend fun quickLogFood(
        foodId: String,
        grams: Double? = null,
        dateIso: String = DateUtils.todayIso()
    ) {
        val mutated = database.withTransaction {
            val food = foodDao.getById(foodId) ?: return@withTransaction false
            val targetGrams = grams ?: food.unitWeightGrams ?: 100.0
            val calc = MacroCalculator.calculateFromDatabase(food, targetGrams)
            val now = System.currentTimeMillis()
            val msgId = UUID.randomUUID().toString()

            foodDao.incrementUsage(food.id)
            mealLogDao.upsert(
                MealLogEntity(
                    id = UUID.randomUUID().toString(),
                    dateIso = dateIso,
                    timestamp = now,
                    foodName = calc.resolvedName,
                    foodItemId = food.id,
                    grams = calc.grams,
                    kcal = calc.kcal,
                    protein = calc.protein,
                    carbs = calc.carbs,
                    fat = calc.fat,
                    source = calc.source,
                    chatMessageId = msgId,
                    syncStatus = SyncStatus.PENDING,
                    isDeleted = false,
                    updatedAt = now
                )
            )
            chatDao.insert(
                ChatMessageEntity(
                    id = msgId,
                    dateIso = dateIso,
                    timestamp = now,
                    role = ChatRole.ASSISTANT,
                    text = "Aggiunto rapidamente: ${calc.resolvedName} (${calc.grams.roundToInt()}g · ${calc.kcal.roundToInt()} kcal).",
                    actionType = "QUICK_ADD"
                )
            )
            true
        }
        if (mutated) onLogsMutated()
    }

    /**
     * Incrementa di +1 unità il contatore rapido del widget 4x1 (es. Mandarino, Mela).
     * Consolida i tap della stessa giornata in un'unica riga di log e un'unica card in chat
     * per evitare rumore anche con 15-20 tap al giorno.
     */
    suspend fun incrementQuickCounter(
        preferredFoodId: String? = null,
        dateIso: String = DateUtils.todayIso()
    ) {
        val food = resolveQuickCounterFood(preferredFoodId) ?: return
        val unitGrams = food.unitWeightGrams?.takeIf { it > 0.0 } ?: 100.0
        val counterMsgId = "counter-$dateIso-${food.id}"
        val now = System.currentTimeMillis()

        database.withTransaction {
            val existing = mealLogDao.getByDateAndMessage(dateIso, counterMsgId)
            foodDao.incrementUsage(food.id)

            if (existing != null) {
                val newGrams = MacroCalculator.round1(existing.grams + unitGrams)
                val calc = MacroCalculator.calculateFromDatabase(food, newGrams)
                val pieces = (newGrams / unitGrams).roundToInt().coerceAtLeast(1)
                mealLogDao.upsert(
                    existing.copy(
                        foodName = calc.resolvedName,
                        grams = calc.grams,
                        kcal = calc.kcal,
                        protein = calc.protein,
                        carbs = calc.carbs,
                        fat = calc.fat,
                        source = calc.source,
                        syncStatus = SyncStatus.PENDING,
                        updatedAt = now
                    )
                )
                chatDao.updateMessageText(
                    messageId = counterMsgId,
                    text = "Contatore rapido: $pieces × ${calc.resolvedName} (${calc.grams.roundToInt()}g · ${calc.kcal.roundToInt()} kcal).",
                    timestamp = now
                )
            } else {
                val calc = MacroCalculator.calculateFromDatabase(food, unitGrams)
                mealLogDao.upsert(
                    MealLogEntity(
                        id = UUID.randomUUID().toString(),
                        dateIso = dateIso,
                        timestamp = now,
                        foodName = calc.resolvedName,
                        foodItemId = food.id,
                        grams = calc.grams,
                        kcal = calc.kcal,
                        protein = calc.protein,
                        carbs = calc.carbs,
                        fat = calc.fat,
                        source = calc.source,
                        chatMessageId = counterMsgId,
                        syncStatus = SyncStatus.PENDING,
                        isDeleted = false,
                        updatedAt = now
                    )
                )
                chatDao.insert(
                    ChatMessageEntity(
                        id = counterMsgId,
                        dateIso = dateIso,
                        timestamp = now,
                        role = ChatRole.ASSISTANT,
                        text = "Contatore rapido: 1 × ${calc.resolvedName} (${calc.grams.roundToInt()}g · ${calc.kcal.roundToInt()} kcal).",
                        actionType = "QUICK_ADD"
                    )
                )
            }
        }
        onLogsMutated()
    }

    suspend fun resolveQuickCounterFood(preferredFoodId: String? = null): FoodItemEntity? {
        val targetId = preferredFoodId ?: settingsRepository.getSettings().quickCounterFoodId
        if (!targetId.isNullOrBlank()) {
            foodDao.getById(targetId)?.let { return it }
        }
        val all = foodDao.getAll()
        return all.firstOrNull { MacroCalculator.normalizeText(it.name) == "mandarino" }
            ?: all.firstOrNull { it.unitWeightGrams != null && it.unitWeightGrams > 0.0 }
            ?: all.firstOrNull()
    }

    suspend fun saveProposedFoodToDatabase(messageId: String, proposed: ProposedFoodItem) {
        database.withTransaction {
            val existingFoods = foodDao.getAll()
            val existing = existingFoods.firstOrNull {
                MacroCalculator.normalizeText(it.name) == MacroCalculator.normalizeText(proposed.name)
            }
            val entity = FoodItemEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = proposed.name.trim(),
                aliases = proposed.aliases.trim(),
                kcalPer100g = proposed.kcalPer100g,
                proteinPer100g = proposed.proteinPer100g,
                carbsPer100g = proposed.carbsPer100g,
                fatPer100g = proposed.fatPer100g,
                unitWeightGrams = proposed.unitWeightGrams,
                unitLabel = proposed.unitLabel,
                usageCount = existing?.usageCount ?: 1
            )
            foodDao.upsert(entity)
            chatDao.markProposedFoodSaved(messageId)
        }
        TangerinesWidgetUpdater.refreshAll(context)
    }

    suspend fun upsertFood(item: FoodItemEntity) {
        foodDao.upsert(item)
        TangerinesWidgetUpdater.refreshAll(context)
    }

    suspend fun deleteFood(id: String) {
        foodDao.deleteById(id)
        TangerinesWidgetUpdater.refreshAll(context)
    }

    suspend fun importFoodsCsv(rawCsv: String): Int {
        val parsed = CsvFoodCodec.importFromCsv(rawCsv)
        if (parsed.isEmpty()) return 0
        val existingByNormName = foodDao.getAll().associateBy { MacroCalculator.normalizeText(it.name) }
        val toInsert = parsed.map { imported ->
            val existing = existingByNormName[MacroCalculator.normalizeText(imported.name)]
            if (existing != null) {
                imported.copy(id = existing.id, usageCount = existing.usageCount)
            } else {
                imported
            }
        }
        foodDao.upsertAll(toInsert)
        TangerinesWidgetUpdater.refreshAll(context)
        return toInsert.size
    }

    suspend fun exportFoodsCsv(): String {
        return CsvFoodCodec.exportToCsv(foodDao.getAll())
    }

    fun triggerSyncNow() {
        SheetsSyncScheduler.enqueueSync(context)
    }

    suspend fun testSheetsConnection(
        endpointUrl: String,
        secretToken: String
    ): Result<SheetsSyncResponse> {
        return sheetsSyncClient.ping(endpointUrl, secretToken)
    }

    private suspend fun onLogsMutated() {
        SheetsSyncScheduler.enqueueSync(context)
        TangerinesWidgetUpdater.refreshAll(context)
    }

    private suspend fun insertAssistantError(dateIso: String, text: String) {
        chatDao.insert(
            ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                dateIso = dateIso,
                timestamp = System.currentTimeMillis() + 1,
                role = ChatRole.ASSISTANT,
                text = text,
                actionType = "ERROR"
            )
        )
    }

    private fun resolveTargetLog(
        targetLogId: String?,
        fallbackName: String?,
        todayLogs: List<MealLogEntity>
    ): MealLogEntity? {
        if (!targetLogId.isNullOrBlank()) {
            todayLogs.firstOrNull { it.id == targetLogId }?.let { return it }
        }
        if (!fallbackName.isNullOrBlank()) {
            val norm = MacroCalculator.normalizeText(fallbackName)
            todayLogs.asReversed().firstOrNull {
                val logNorm = MacroCalculator.normalizeText(it.foodName)
                logNorm == norm || logNorm.startsWith("$norm ") || norm.startsWith("$logNorm ")
            }?.let { return it }
        }
        return todayLogs.lastOrNull()
    }
}
