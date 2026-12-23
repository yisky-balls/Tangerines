package com.yifeng.tangerines.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.yifeng.tangerines.data.local.HabitMemoryEntity
import com.yifeng.tangerines.data.local.HabitReportEntity
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.TangerinesDatabase
import com.yifeng.tangerines.data.prefs.SettingsRepository
import com.yifeng.tangerines.data.remote.GeminiApiClient
import com.yifeng.tangerines.data.remote.HabitReportUi
import com.yifeng.tangerines.data.remote.TangerinesJson
import com.yifeng.tangerines.domain.HabitAnalyticsEngine
import com.yifeng.tangerines.domain.HabitPeriod
import com.yifeng.tangerines.domain.TopFoodsSort
import com.yifeng.tangerines.domain.model.DateUtils
import com.yifeng.tangerines.util.ImageLabelHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

sealed interface HabitAnalysisOutcome {
    data class Success(val report: HabitReportUi) : HabitAnalysisOutcome
    data class Skipped(val reason: String) : HabitAnalysisOutcome
    data class Failure(val message: String) : HabitAnalysisOutcome
}

class HabitAnalysisRepository(
    private val context: Context,
    private val database: TangerinesDatabase,
    private val settingsRepository: SettingsRepository,
    private val geminiApiClient: GeminiApiClient
) {
    private val mealLogDao = database.mealLogDao()
    private val weightDao = database.weightEntryDao()
    private val noteDao = database.personalNoteDao()
    private val reportDao = database.habitReportDao()
    private val memoryDao = database.habitMemoryDao()

    private val runMutex = Mutex()

    fun observeRecentReports(limit: Int = 30): Flow<List<HabitReportUi>> =
        reportDao.observeRecent(limit).map { list -> list.map(HabitReportUi::fromEntity) }

    fun observeMemories(): Flow<List<HabitMemoryEntity>> = memoryDao.observeAll()

    fun observeLogsForPeriod(period: HabitPeriod): Flow<List<MealLogEntity>> {
        val cutoff = period.days?.let { days ->
            LocalDate.now().minusDays(days - 1).format(DateTimeFormatter.ISO_LOCAL_DATE)
        }
        return if (cutoff == null) {
            mealLogDao.observeAllActiveLogs()
        } else {
            mealLogDao.observeActiveLogsSince(cutoff)
        }
    }

    suspend fun isAnalysisStale(): Boolean {
        val settings = settingsRepository.getSettings()
        if (!settings.hasGeminiKey || !ImageLabelHelper.isNetworkAvailable(context)) return false
        val latest = reportDao.getLatest()
        val lastRun = maxOf(latest?.generatedAt ?: 0L, settings.lastHabitAnalysisAt ?: 0L)
        return lastRun == 0L || (System.currentTimeMillis() - lastRun) >= AUTO_INTERVAL_MS
    }

    suspend fun runHabitAnalysis(force: Boolean): HabitAnalysisOutcome = runMutex.withLock {
        val settings = settingsRepository.getSettings()
        if (!settings.hasGeminiKey) {
            return HabitAnalysisOutcome.Failure("Configura la Gemini API key nelle Impostazioni per avviare l'analisi abitudini.")
        }
        if (!ImageLabelHelper.isNetworkAvailable(context)) {
            return HabitAnalysisOutcome.Failure("Sei offline: l'analisi Gemini richiede connessione.")
        }

        val now = System.currentTimeMillis()
        if (!force) {
            val latest = reportDao.getLatest()
            val lastRun = maxOf(latest?.generatedAt ?: 0L, settings.lastHabitAnalysisAt ?: 0L)
            if (lastRun > 0L && (now - lastRun) < AUTO_INTERVAL_MS) {
                return HabitAnalysisOutcome.Skipped("Analisi già aggiornata nelle ultime 24 ore.")
            }
        }

        val today = LocalDate.now()
        val cutoff30d = today.minusDays(29).format(DateTimeFormatter.ISO_LOCAL_DATE)
        val cutoff14d = today.minusDays(13).format(DateTimeFormatter.ISO_LOCAL_DATE)
        val cutoff7d = today.minusDays(6).format(DateTimeFormatter.ISO_LOCAL_DATE)

        val logs30d = mealLogDao.getActiveLogsSince(cutoff30d)
        if (logs30d.isEmpty()) {
            return HabitAnalysisOutcome.Skipped("Registra almeno un pasto per generare la tua prima analisi abitudini.")
        }

        val summaries30d = mealLogDao.getDailySummariesSince(cutoff30d)
        val logs7d = logs30d.filter { it.dateIso >= cutoff7d }
        val metrics30d = HabitAnalyticsEngine.compute(logs30d, sort = TopFoodsSort.FREQUENCY)
        val weights30d = weightDao.getAllAsc().filter { it.dateIso >= cutoff30d }
        val relevantNotes14d = noteDao.getRecentActiveSince(cutoff14d, limit = 20)
            .filter { note ->
                note.category.equals("Salute", ignoreCase = true) ||
                    note.category.equals("Allenamento", ignoreCase = true) ||
                    note.category.equals("Spesa", ignoreCase = true) ||
                    note.category.equals("Appunto", ignoreCase = true)
            }
            .take(10)
        val existingMemories = memoryDao.getAll()

        return try {
            val response = geminiApiClient.analyzeHabits(
                apiKey = settings.geminiApiKey,
                model = settings.geminiModel,
                settings = settings,
                dailySummaries30d = summaries30d,
                recentLogs7d = logs7d,
                topFoods30d = metrics30d.topFoods,
                recentWeights30d = weights30d,
                relevantNotes14d = relevantNotes14d,
                existingMemories = existingMemories,
                enableWebSearch = settings.geminiWebSearchEnabled
            )

            val todayIso = DateUtils.todayIso()
            val generatedAt = System.currentTimeMillis()
            val reportEntity = HabitReportEntity(
                dateIso = todayIso,
                generatedAt = generatedAt,
                modelUsed = settings.geminiModel,
                analyzedDaysCount = summaries30d.size,
                habitScore = response.habitScore.coerceIn(0, 100),
                headline = response.headline.trim().ifBlank { "Analisi abitudini alimentari" },
                summary = response.summary.trim(),
                macroDeepDiveJson = TangerinesJson.encodeToString(response.macroInsights),
                improvementsJson = TangerinesJson.encodeToString(response.improvements),
                micronutrientsJson = TangerinesJson.encodeToString(response.micronutrients),
                secondaryInsightsJson = TangerinesJson.encodeToString(response.secondaryInsights)
            )

            val existingById = existingMemories.associateBy { it.id }
            val existingByNormFact = existingMemories.associateBy { normalizeFact(it.fact) }

            val upsertedMemories = response.memoryUpserts
                .mapNotNull { m ->
                    val cleanFact = m.fact.trim()
                    if (cleanFact.isBlank()) return@mapNotNull null
                    val targetId = m.id?.takeIf { it.isNotBlank() && existingById.containsKey(it) }
                        ?: existingByNormFact[normalizeFact(cleanFact)]?.id
                        ?: UUID.randomUUID().toString()
                    HabitMemoryEntity(
                        id = targetId,
                        category = m.category.trim().ifBlank { "Pattern" },
                        fact = cleanFact.take(220),
                        confidence = if (m.confidence.equals("HIGH", ignoreCase = true)) "HIGH" else "MEDIUM",
                        updatedAt = generatedAt
                    )
                }

            val pruneIds = response.memoryPruneIds
                .map { it.trim() }
                .filter { it.isNotBlank() }

            database.withTransaction {
                reportDao.upsert(reportEntity)
                reportDao.pruneOlderThan(keepCount = MAX_STORED_REPORTS)
                if (pruneIds.isNotEmpty()) {
                    memoryDao.deleteByIds(pruneIds)
                }
                if (upsertedMemories.isNotEmpty()) {
                    memoryDao.upsertAll(upsertedMemories)
                }
                memoryDao.pruneToMax(maxCount = MAX_CURATED_MEMORIES)
            }

            settingsRepository.recordHabitAnalysisAt(generatedAt)
            HabitAnalysisOutcome.Success(HabitReportUi.fromEntity(reportEntity))
        } catch (e: Exception) {
            HabitAnalysisOutcome.Failure(e.message ?: "Errore durante l'analisi abitudini con Gemini.")
        }
    }

    private fun normalizeFact(raw: String): String =
        raw.trim().lowercase().replace(WHITESPACE_REGEX, " ")

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
        const val AUTO_INTERVAL_MS = 24L * 60L * 60L * 1000L
        const val MAX_CURATED_MEMORIES = 30
        const val MAX_STORED_REPORTS = 60
    }
}
