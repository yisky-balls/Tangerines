package com.yifeng.tangerines.domain

import com.yifeng.tangerines.data.local.DailySummaryPointRow
import com.yifeng.tangerines.data.local.FoodPeriodAggregateRow
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.WeightGoalMode
import com.yifeng.tangerines.domain.model.DateUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

enum class PaceStatus {
    OPTIMAL,
    FAST,
    SLOW_OR_FLAT,
    WRONG_DIRECTION,
    INSUFFICIENT_DATA
}

data class ConsistencyDayDot(
    val dateIso: String,
    val dayOfMonth: Int,
    val kcal: Double,
    val tone: EvaluationTone
)

data class TopFoodStat(
    val foodName: String,
    val totalKcal: Double,
    val totalProtein: Double,
    val totalGrams: Double,
    val occurrences: Int,
    val sharePct: Float
)

data class ProgressInsightsSummary(
    val weeklyWeightRateKg: Double? = null,
    val paceStatus: PaceStatus = PaceStatus.INSUFFICIENT_DATA,
    val paceLabel: String = "Servono più pesate",
    val estimatedTdeeKcal: Int? = null,
    val avg7DeltaKg: Double? = null,
    val minWeightKg: Double? = null,
    val maxWeightKg: Double? = null,
    val avgProteinPerKg: Double? = null,
    val avgDailyTargetDeltaKcal: Int? = null,
    val periodTotalTargetDeltaKcal: Int? = null,
    val currentStreakDays: Int = 0,
    val daysTrackedLast28: Int = 0,
    val daysOnTargetInPeriod: Int = 0,
    val periodDaysCount: Int = 0,
    val consistencyGrid28: List<ConsistencyDayDot> = emptyList(),
    val topFoodsByKcal: List<TopFoodStat> = emptyList(),
    val topFoodsByProtein: List<TopFoodStat> = emptyList(),
    val topFoodsByGrams: List<TopFoodStat> = emptyList()
)

object ProgressAnalyticsEngine {

    private val isoFmt = DateTimeFormatter.ISO_LOCAL_DATE

    fun compute(
        allWeightPoints: List<WeightChartPoint>,
        periodWeightPoints: List<WeightChartPoint>,
        allCalorieDays: List<DailySummaryPointRow>,
        periodCalorieDays: List<DailySummaryPointRow>,
        foodAggregates: List<FoodPeriodAggregateRow>,
        settings: AppSettings,
        todayIso: String = DateUtils.todayIso()
    ): ProgressInsightsSummary {
        val isBulk = settings.weightGoalMode == WeightGoalMode.BULK

        // 1. Regressione lineare sul peso nel periodo (kg/settimana) + media 7gg delta + min/max
        val weeklyRate = computeWeeklyLinearRateKg(periodWeightPoints)
        val (paceStatus, paceLabel) = classifyPace(weeklyRate, isBulk)

        val avg7Delta = if (periodWeightPoints.size >= 2) {
            WeightAnalytics.round2(
                periodWeightPoints.last().sevenDayAvgKg - periodWeightPoints.first().sevenDayAvgKg
            )
        } else {
            null
        }
        val minWeight = periodWeightPoints.minOfOrNull { it.weightKg }
        val maxWeight = periodWeightPoints.maxOfOrNull { it.weightKg }

        // 2. TDEE adattivo stimato dai giorni reali (calorie medie - variazione peso media 7gg * 7700 / giorni)
        val estimatedTdee = computeEstimatedTdee(periodWeightPoints, periodCalorieDays)

        // 3. Proteine g/kg e delta giornaliero rispetto al target
        val latestWeightKg = allWeightPoints.lastOrNull()?.weightKg
        val avgProteinPerKg = if (latestWeightKg != null && latestWeightKg > 30.0 && periodCalorieDays.isNotEmpty()) {
            round1(periodCalorieDays.map { it.protein }.average() / latestWeightKg)
        } else {
            null
        }

        val targetKcal = settings.targetKcal?.takeIf { it > 0 }
        val avgDailyDelta = if (targetKcal != null && periodCalorieDays.isNotEmpty()) {
            (periodCalorieDays.map { it.kcal }.average() - targetKcal).roundToInt()
        } else {
            null
        }
        val totalPeriodDelta = if (targetKcal != null && periodCalorieDays.isNotEmpty()) {
            periodCalorieDays.sumOf { it.kcal - targetKcal }.roundToInt()
        } else {
            null
        }

        // 4. Streak, aderenza target e griglia dot-matrix ultimi 28 giorni
        val calByDate = allCalorieDays.associateBy { it.dateIso }
        val streak = computeCurrentStreak(calByDate.keys, todayIso)

        val todayDate = runCatching { LocalDate.parse(todayIso, isoFmt) }.getOrElse { LocalDate.now() }
        val grid28 = (27 downTo 0).map { offset ->
            val d = todayDate.minusDays(offset.toLong())
            val iso = d.format(isoFmt)
            val row = calByDate[iso]
            val eval = DayEvaluationEngine.evaluate(
                dateIso = iso,
                day = row,
                settings = settings,
                latestWeightKg = latestWeightKg
            )
            ConsistencyDayDot(
                dateIso = iso,
                dayOfMonth = d.dayOfMonth,
                kcal = row?.kcal ?: 0.0,
                tone = eval.tone
            )
        }
        val trackedLast28 = grid28.count { it.tone != EvaluationTone.EMPTY }

        val daysOnTarget = periodCalorieDays.count { row ->
            val eval = DayEvaluationEngine.evaluate(
                dateIso = row.dateIso,
                day = row,
                settings = settings,
                latestWeightKg = latestWeightKg
            )
            eval.tone == EvaluationTone.EXCELLENT || eval.tone == EvaluationTone.GOOD
        }

        // 5. Top 5 Alimenti per Kcal / Proteine / Grammi
        val sumKcal = foodAggregates.sumOf { it.totalKcal }.coerceAtLeast(1.0)
        val sumProt = foodAggregates.sumOf { it.totalProtein }.coerceAtLeast(1.0)
        val sumGrams = foodAggregates.sumOf { it.totalGrams }.coerceAtLeast(1.0)

        val topByKcal = foodAggregates
            .sortedByDescending { it.totalKcal }
            .take(5)
            .map {
                TopFoodStat(
                    foodName = it.foodName,
                    totalKcal = it.totalKcal,
                    totalProtein = it.totalProtein,
                    totalGrams = it.totalGrams,
                    occurrences = it.occurrences,
                    sharePct = (it.totalKcal / sumKcal).toFloat().coerceIn(0f, 1f)
                )
            }

        val topByProtein = foodAggregates
            .sortedByDescending { it.totalProtein }
            .take(5)
            .map {
                TopFoodStat(
                    foodName = it.foodName,
                    totalKcal = it.totalKcal,
                    totalProtein = it.totalProtein,
                    totalGrams = it.totalGrams,
                    occurrences = it.occurrences,
                    sharePct = (it.totalProtein / sumProt).toFloat().coerceIn(0f, 1f)
                )
            }

        val topByGrams = foodAggregates
            .sortedByDescending { it.totalGrams }
            .take(5)
            .map {
                TopFoodStat(
                    foodName = it.foodName,
                    totalKcal = it.totalKcal,
                    totalProtein = it.totalProtein,
                    totalGrams = it.totalGrams,
                    occurrences = it.occurrences,
                    sharePct = (it.totalGrams / sumGrams).toFloat().coerceIn(0f, 1f)
                )
            }

        return ProgressInsightsSummary(
            weeklyWeightRateKg = weeklyRate,
            paceStatus = paceStatus,
            paceLabel = paceLabel,
            estimatedTdeeKcal = estimatedTdee,
            avg7DeltaKg = avg7Delta,
            minWeightKg = minWeight,
            maxWeightKg = maxWeight,
            avgProteinPerKg = avgProteinPerKg,
            avgDailyTargetDeltaKcal = avgDailyDelta,
            periodTotalTargetDeltaKcal = totalPeriodDelta,
            currentStreakDays = streak,
            daysTrackedLast28 = trackedLast28,
            daysOnTargetInPeriod = daysOnTarget,
            periodDaysCount = periodCalorieDays.size,
            consistencyGrid28 = grid28,
            topFoodsByKcal = topByKcal,
            topFoodsByProtein = topByProtein,
            topFoodsByGrams = topByGrams
        )
    }

    internal fun computeWeeklyLinearRateKg(points: List<WeightChartPoint>): Double? {
        if (points.size < 2) return null
        val parsed = points.mapNotNull { pt ->
            val day = runCatching { LocalDate.parse(pt.dateIso, isoFmt).toEpochDay() }.getOrNull()
                ?: return@mapNotNull null
            day.toDouble() to pt.weightKg
        }
        if (parsed.size < 2) return null
        val spanDays = parsed.last().first - parsed.first().first
        if (spanDays < 3.0) return null

        val meanX = parsed.map { it.first }.average()
        val meanY = parsed.map { it.second }.average()
        var num = 0.0
        var den = 0.0
        for ((x, y) in parsed) {
            val dx = x - meanX
            num += dx * (y - meanY)
            den += dx * dx
        }
        if (abs(den) < 1e-9) return null
        val slopePerDay = num / den
        return WeightAnalytics.round2(slopePerDay * 7.0)
    }

    private fun computeEstimatedTdee(
        periodWeights: List<WeightChartPoint>,
        periodCalories: List<DailySummaryPointRow>
    ): Int? {
        if (periodWeights.size < 2 || periodCalories.size < 5) return null
        val firstDay = runCatching { LocalDate.parse(periodWeights.first().dateIso, isoFmt).toEpochDay() }.getOrNull()
            ?: return null
        val lastDay = runCatching { LocalDate.parse(periodWeights.last().dateIso, isoFmt).toEpochDay() }.getOrNull()
            ?: return null
        val spanDays = (lastDay - firstDay).toDouble()
        if (spanDays < 6.0) return null

        val avgKcal = periodCalories.map { it.kcal }.average()
        val deltaAvg7Kg = periodWeights.last().sevenDayAvgKg - periodWeights.first().sevenDayAvgKg
        val dailyEnergyBalance = (deltaAvg7Kg * 7700.0) / spanDays
        val tdee = (avgKcal - dailyEnergyBalance).roundToInt()
        return tdee.takeIf { it in 1100..5500 }
    }

    private fun classifyPace(weeklyRate: Double?, isBulk: Boolean): Pair<PaceStatus, String> {
        if (weeklyRate == null) return PaceStatus.INSUFFICIENT_DATA to "Servono almeno 3gg di pesate"
        return if (isBulk) {
            when {
                weeklyRate in 0.12..0.40 -> PaceStatus.OPTIMAL to "Ritmo lean bulk ottimale"
                weeklyRate > 0.40 -> PaceStatus.FAST to "Surplus rapido"
                weeklyRate >= 0.0 -> PaceStatus.SLOW_OR_FLAT to "Peso stabile · surplus lieve"
                else -> PaceStatus.WRONG_DIRECTION to "In calo durante il bulk"
            }
        } else {
            when {
                weeklyRate in -0.60..-0.18 -> PaceStatus.OPTIMAL to "Ritmo cut ottimale"
                weeklyRate < -0.60 -> PaceStatus.FAST to "Deficit aggressivo"
                weeklyRate <= 0.0 -> PaceStatus.SLOW_OR_FLAT to "Calo lento / mantenimento"
                else -> PaceStatus.WRONG_DIRECTION to "In salita durante il cut"
            }
        }
    }

    private fun computeCurrentStreak(trackedDates: Set<String>, todayIso: String): Int {
        if (trackedDates.isEmpty()) return 0
        val today = runCatching { LocalDate.parse(todayIso, isoFmt) }.getOrElse { LocalDate.now() }
        var cursor = if (todayIso in trackedDates) {
            today
        } else {
            val yesterday = today.minusDays(1)
            if (yesterday.format(isoFmt) in trackedDates) yesterday else return 0
        }
        var streak = 0
        while (cursor.format(isoFmt) in trackedDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    private fun round1(value: Double): Double = round(value * 10.0) / 10.0
}
