package com.yifeng.tangerines.ui.fooddb

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.HabitMemoryEntity
import com.yifeng.tangerines.data.prefs.SettingsRepository
import com.yifeng.tangerines.data.remote.HabitReportUi
import com.yifeng.tangerines.data.repository.HabitAnalysisOutcome
import com.yifeng.tangerines.data.repository.HabitAnalysisRepository
import com.yifeng.tangerines.data.repository.TrackerRepository
import com.yifeng.tangerines.domain.HabitAnalyticsEngine
import com.yifeng.tangerines.domain.HabitPeriod
import com.yifeng.tangerines.domain.LocalHabitMetrics
import com.yifeng.tangerines.domain.TopFoodsSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FoodDatabaseUiState(
    // Sezione Abitudini (primaria)
    val reports: List<HabitReportUi> = emptyList(),
    val activeReport: HabitReportUi? = null,
    val memories: List<HabitMemoryEntity> = emptyList(),
    val selectedPeriod: HabitPeriod = HabitPeriod.DAYS_30,
    val topFoodsSort: TopFoodsSort = TopFoodsSort.FREQUENCY,
    val localMetrics: LocalHabitMetrics = LocalHabitMetrics(),
    val isAnalyzing: Boolean = false,
    val analysisError: String? = null,
    val hasGeminiKey: Boolean = false,
    val geminiModel: String = "",
    // Sezione Database (secondaria)
    val query: String = "",
    val foods: List<FoodItemEntity> = emptyList(),
    val totalCount: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class FoodDatabaseViewModel(
    private val trackerRepository: TrackerRepository,
    private val habitAnalysisRepository: HabitAnalysisRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedPeriod = MutableStateFlow(HabitPeriod.DAYS_30)
    private val topFoodsSort = MutableStateFlow(TopFoodsSort.FREQUENCY)
    private val selectedReportDateIso = MutableStateFlow<String?>(null)
    private val isAnalyzing = MutableStateFlow(false)
    private val analysisError = MutableStateFlow<String?>(null)

    private val periodLogsFlow = selectedPeriod.flatMapLatest { period ->
        habitAnalysisRepository.observeLogsForPeriod(period)
    }

    private val localMetricsFlow = combine(
        periodLogsFlow,
        topFoodsSort
    ) { logs, sort ->
        HabitAnalyticsEngine.compute(logs = logs, sort = sort)
    }.flowOn(Dispatchers.Default)

    private val databasePartFlow = combine(
        searchQuery,
        trackerRepository.observeAllFoods()
    ) { query, allFoods ->
        val trimmed = query.trim().lowercase()
        val filtered = if (trimmed.isBlank()) {
            allFoods
        } else {
            allFoods.filter {
                it.name.lowercase().contains(trimmed) ||
                    it.aliases.lowercase().contains(trimmed) ||
                    (it.unitLabel?.lowercase()?.contains(trimmed) == true)
            }
        }
        Triple(query, filtered, allFoods.size)
    }

    private val analysisPartFlow = combine(
        habitAnalysisRepository.observeRecentReports(30),
        habitAnalysisRepository.observeMemories(),
        selectedReportDateIso,
        isAnalyzing,
        analysisError
    ) { reports, memories, selectedIso, analyzing, error ->
        val active = selectedIso?.let { iso -> reports.firstOrNull { it.dateIso == iso } }
            ?: reports.firstOrNull()
        AnalysisPart(
            reports = reports,
            activeReport = active,
            memories = memories,
            isAnalyzing = analyzing,
            analysisError = error
        )
    }

    val uiState: StateFlow<FoodDatabaseUiState> = combine(
        analysisPartFlow,
        localMetricsFlow,
        selectedPeriod,
        topFoodsSort,
        settingsRepository.settingsFlow,
        databasePartFlow
    ) { values ->
        val analysis = values[0] as AnalysisPart
        val metrics = values[1] as LocalHabitMetrics
        val period = values[2] as HabitPeriod
        val sort = values[3] as TopFoodsSort
        val settings = values[4] as com.yifeng.tangerines.data.prefs.AppSettings
        @Suppress("UNCHECKED_CAST")
        val dbPart = values[5] as Triple<String, List<FoodItemEntity>, Int>

        FoodDatabaseUiState(
            reports = analysis.reports,
            activeReport = analysis.activeReport,
            memories = analysis.memories,
            selectedPeriod = period,
            topFoodsSort = sort,
            localMetrics = metrics,
            isAnalyzing = analysis.isAnalyzing,
            analysisError = analysis.analysisError,
            hasGeminiKey = settings.hasGeminiKey,
            geminiModel = settings.geminiModel,
            query = dbPart.first,
            foods = dbPart.second,
            totalCount = dbPart.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FoodDatabaseUiState()
    )

    private data class AnalysisPart(
        val reports: List<HabitReportUi>,
        val activeReport: HabitReportUi?,
        val memories: List<HabitMemoryEntity>,
        val isAnalyzing: Boolean,
        val analysisError: String?
    )

    private var lastStaleCheckAtMs: Long = 0L

    fun refreshIfStale() {
        val now = System.currentTimeMillis()
        if (isAnalyzing.value || (now - lastStaleCheckAtMs) < 5L * 60L * 1000L) return
        lastStaleCheckAtMs = now
        viewModelScope.launch {
            if (!habitAnalysisRepository.isAnalysisStale()) return@launch
            isAnalyzing.value = true
            analysisError.value = null
            try {
                val outcome = habitAnalysisRepository.runHabitAnalysis(force = false)
                if (outcome is HabitAnalysisOutcome.Success) {
                    selectedReportDateIso.value = outcome.report.dateIso
                    analysisError.value = null
                }
            } finally {
                isAnalyzing.value = false
            }
        }
    }

    fun triggerManualAnalysis(onFeedback: (String) -> Unit = {}) {
        if (isAnalyzing.value) return
        viewModelScope.launch {
            isAnalyzing.value = true
            analysisError.value = null
            when (val outcome = habitAnalysisRepository.runHabitAnalysis(force = true)) {
                is HabitAnalysisOutcome.Success -> {
                    selectedReportDateIso.value = outcome.report.dateIso
                    onFeedback("Analisi abitudini aggiornata!")
                }
                is HabitAnalysisOutcome.Skipped -> {
                    analysisError.value = outcome.reason
                    onFeedback(outcome.reason)
                }
                is HabitAnalysisOutcome.Failure -> {
                    analysisError.value = outcome.message
                    onFeedback(outcome.message)
                }
            }
            isAnalyzing.value = false
        }
    }

    fun selectReport(dateIso: String) {
        selectedReportDateIso.value = dateIso
    }

    fun selectPeriod(period: HabitPeriod) {
        selectedPeriod.value = period
    }

    fun selectTopFoodsSort(sort: TopFoodsSort) {
        topFoodsSort.value = sort
    }

    fun updateQuery(query: String) {
        searchQuery.value = query
    }

    fun upsertFood(item: FoodItemEntity) {
        viewModelScope.launch {
            trackerRepository.upsertFood(item)
        }
    }

    fun deleteFood(id: String) {
        viewModelScope.launch {
            trackerRepository.deleteFood(id)
        }
    }

    fun quickLogFood(item: FoodItemEntity, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val grams = item.unitWeightGrams ?: 100.0
            trackerRepository.quickLogFood(item.id, grams)
            onDone("${item.name} (${grams.toInt()}g) registrato oggi!")
        }
    }

    fun importCsv(csvContent: String, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val imported = trackerRepository.importFoodsCsv(csvContent)
            onDone(imported)
        }
    }

    suspend fun exportCsv(): String = trackerRepository.exportFoodsCsv()

    class Factory(
        private val trackerRepository: TrackerRepository,
        private val habitAnalysisRepository: HabitAnalysisRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FoodDatabaseViewModel(
                trackerRepository = trackerRepository,
                habitAnalysisRepository = habitAnalysisRepository,
                settingsRepository = settingsRepository
            ) as T
        }
    }
}
