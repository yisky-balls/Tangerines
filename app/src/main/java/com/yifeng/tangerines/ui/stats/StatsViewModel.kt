package com.yifeng.tangerines.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yifeng.tangerines.data.local.DailySummaryPointRow
import com.yifeng.tangerines.data.local.FoodPeriodAggregateRow
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.SettingsRepository
import com.yifeng.tangerines.data.prefs.WeightGoalMode
import com.yifeng.tangerines.data.repository.TrackerRepository
import com.yifeng.tangerines.domain.DayEvaluation
import com.yifeng.tangerines.domain.DayEvaluationEngine
import com.yifeng.tangerines.domain.ProgressAnalyticsEngine
import com.yifeng.tangerines.domain.ProgressInsightsSummary
import com.yifeng.tangerines.domain.WeightChartPoint
import com.yifeng.tangerines.domain.WeightSummary
import com.yifeng.tangerines.domain.model.DateUtils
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class StatsRange(val label: String, val days: Long?) {
    DAYS_7("7g", 7),
    DAYS_14("14g", 14),
    DAYS_30("30g", 30),
    ALL("Tutto", null)
}

data class CaloriePeriodStats(
    val points: List<DailySummaryPointRow> = emptyList(),
    val avgKcal: Double = 0.0,
    val avgProtein: Double = 0.0,
    val avgCarbs: Double = 0.0,
    val avgFat: Double = 0.0,
    val daysCount: Int = 0
)

data class StatsUiState(
    val selectedRange: StatsRange = StatsRange.DAYS_30,
    val weightSummary: WeightSummary = WeightSummary(),
    val filteredWeightPoints: List<WeightChartPoint> = emptyList(),
    val calorieStats: CaloriePeriodStats = CaloriePeriodStats(),
    val progressInsights: ProgressInsightsSummary = ProgressInsightsSummary(),
    val selectedDayIso: String = DateUtils.todayIso(),
    val dayEvaluation: DayEvaluation = DayEvaluationEngine.evaluate(
        dateIso = DateUtils.todayIso(),
        day = null,
        settings = AppSettings(),
        latestWeightKg = null
    ),
    val settings: AppSettings = AppSettings()
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(
    private val repository: TrackerRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val selectedRange = MutableStateFlow(StatsRange.DAYS_30)
    // Null finché l'utente non sceglie una giornata: seleziona automaticamente l'ultima giornata con pasti (o Oggi)
    private val explicitSelectedDayIso = MutableStateFlow<String?>(null)

    private val foodTotalsFlow = selectedRange.flatMapLatest { range ->
        val cutoffIso = range.days?.let { d ->
            LocalDate.now().minusDays(d - 1).format(DateTimeFormatter.ISO_LOCAL_DATE)
        }
        repository.observeFoodTotalsSince(cutoffIso)
    }

    val uiState: StateFlow<StatsUiState> = combine(
        selectedRange,
        repository.observeWeightSummary(),
        repository.observeDailyCalorieSummaries(),
        foodTotalsFlow,
        settingsRepository.settingsFlow,
        explicitSelectedDayIso
    ) { values ->
        val range = values[0] as StatsRange
        val weightSummary = values[1] as WeightSummary
        @Suppress("UNCHECKED_CAST")
        val allCalorieDays = values[2] as List<DailySummaryPointRow>
        @Suppress("UNCHECKED_CAST")
        val foodAggregates = values[3] as List<FoodPeriodAggregateRow>
        val settings = values[4] as AppSettings
        val explicitDay = values[5] as String?

        val cutoffIso = range.days?.let { d ->
            LocalDate.now().minusDays(d - 1).format(DateTimeFormatter.ISO_LOCAL_DATE)
        }

        val filteredWeights = if (cutoffIso == null) {
            weightSummary.points
        } else {
            weightSummary.points.filter { it.dateIso >= cutoffIso }
        }

        val filteredCalories = if (cutoffIso == null) {
            allCalorieDays
        } else {
            allCalorieDays.filter { it.dateIso >= cutoffIso }
        }

        val calorieStats = if (filteredCalories.isEmpty()) {
            CaloriePeriodStats()
        } else {
            CaloriePeriodStats(
                points = filteredCalories,
                avgKcal = filteredCalories.map { it.kcal }.average(),
                avgProtein = filteredCalories.map { it.protein }.average(),
                avgCarbs = filteredCalories.map { it.carbs }.average(),
                avgFat = filteredCalories.map { it.fat }.average(),
                daysCount = filteredCalories.size
            )
        }

        val todayIso = DateUtils.todayIso()
        val resolvedDayIso = explicitDay
            ?: allCalorieDays.lastOrNull { it.dateIso == todayIso }?.dateIso
            ?: allCalorieDays.lastOrNull()?.dateIso
            ?: todayIso

        val dayRow = allCalorieDays.firstOrNull { it.dateIso == resolvedDayIso }
        val dayEval = DayEvaluationEngine.evaluate(
            dateIso = resolvedDayIso,
            day = dayRow,
            settings = settings,
            latestWeightKg = weightSummary.latestKg
        )

        val insights = ProgressAnalyticsEngine.compute(
            allWeightPoints = weightSummary.points,
            periodWeightPoints = filteredWeights,
            allCalorieDays = allCalorieDays,
            periodCalorieDays = filteredCalories,
            foodAggregates = foodAggregates,
            settings = settings,
            todayIso = todayIso
        )

        StatsUiState(
            selectedRange = range,
            weightSummary = weightSummary,
            filteredWeightPoints = filteredWeights,
            calorieStats = calorieStats,
            progressInsights = insights,
            selectedDayIso = resolvedDayIso,
            dayEvaluation = dayEval,
            settings = settings
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState()
    )

    fun selectRange(range: StatsRange) {
        selectedRange.value = range
    }

    fun selectAnalysisDay(dateIso: String) {
        explicitSelectedDayIso.value = dateIso
    }

    fun shiftAnalysisDay(days: Long) {
        val current = uiState.value.selectedDayIso
        val next = DateUtils.shiftDate(current, days)
        if (next <= DateUtils.todayIso()) {
            explicitSelectedDayIso.value = next
        }
    }

    fun saveWeight(dateIso: String, weightKg: Double, note: String = "") {
        viewModelScope.launch {
            repository.upsertWeight(dateIso = dateIso, weightKg = weightKg, note = note)
        }
    }

    fun deleteWeight(dateIso: String) {
        viewModelScope.launch {
            repository.deleteWeight(dateIso)
        }
    }

    fun setWeightGoalMode(mode: WeightGoalMode) {
        viewModelScope.launch {
            settingsRepository.setWeightGoalMode(mode)
        }
    }

    class Factory(
        private val repository: TrackerRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatsViewModel(repository, settingsRepository) as T
        }
    }
}
