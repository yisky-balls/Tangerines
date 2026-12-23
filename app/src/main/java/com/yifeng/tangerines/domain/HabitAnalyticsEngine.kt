package com.yifeng.tangerines.domain

import com.yifeng.tangerines.data.local.FoodSource
import com.yifeng.tangerines.data.local.MealLogEntity
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

enum class HabitPeriod(val label: String, val days: Long?) {
    DAYS_7("7g", 7),
    DAYS_30("30g", 30),
    ALL("Tutto", null)
}

enum class TopFoodsSort(val label: String) {
    FREQUENCY("Frequenza"),
    KCAL("Calorie"),
    PROTEIN("Proteine"),
    GRAMS("Grammi")
}

data class HabitTopFoodStat(
    val foodName: String,
    val occurrences: Int,
    val distinctDays: Int,
    val totalKcal: Double,
    val totalProtein: Double,
    val totalCarbs: Double,
    val totalFat: Double,
    val totalGrams: Double,
    val avgGramsPerLog: Double,
    val kcalSharePercent: Double
)

data class MealTimingBucket(
    val id: String,
    val label: String,
    val rangeLabel: String,
    val totalKcal: Double,
    val totalProtein: Double,
    val logsCount: Int,
    val kcalSharePercent: Double
)

data class LocalHabitMetrics(
    val totalLogs: Int = 0,
    val trackedDays: Int = 0,
    val uniqueFoodsCount: Int = 0,
    val avgMealsPerDay: Double = 0.0,
    val avgDailyKcal: Double = 0.0,
    val avgDailyProtein: Double = 0.0,
    val top3KcalConcentrationPct: Int = 0,
    val dbPrecisionPct: Int = 0,
    val topFoods: List<HabitTopFoodStat> = emptyList(),
    val timingBuckets: List<MealTimingBucket> = emptyList()
)

object HabitAnalyticsEngine {

    fun compute(
        logs: List<MealLogEntity>,
        sort: TopFoodsSort = TopFoodsSort.FREQUENCY,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LocalHabitMetrics {
        if (logs.isEmpty()) return LocalHabitMetrics()

        val totalKcalAll = logs.sumOf { it.kcal }.coerceAtLeast(1.0)
        val totalProteinAll = logs.sumOf { it.protein }
        val distinctDates = logs.map { it.dateIso }.toSet()
        val trackedDays = distinctDates.size.coerceAtLeast(1)

        // Raggruppamento case-insensitive mantenendo il nome più frequente/leggibile
        val groupedByFood = logs.groupBy { normalizeName(it.foodName) }
        val rawStats = groupedByFood.values.map { group ->
            val displayName = group
                .groupingBy { it.foodName.trim() }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
                ?: group.first().foodName
            val kcalSum = group.sumOf { it.kcal }
            val proteinSum = group.sumOf { it.protein }
            val carbsSum = group.sumOf { it.carbs }
            val fatSum = group.sumOf { it.fat }
            val gramsSum = group.sumOf { it.grams }
            val count = group.size
            val days = group.map { it.dateIso }.toSet().size
            HabitTopFoodStat(
                foodName = displayName,
                occurrences = count,
                distinctDays = days,
                totalKcal = kcalSum,
                totalProtein = proteinSum,
                totalCarbs = carbsSum,
                totalFat = fatSum,
                totalGrams = gramsSum,
                avgGramsPerLog = if (count > 0) gramsSum / count else 0.0,
                kcalSharePercent = (kcalSum / totalKcalAll) * 100.0
            )
        }

        val sortedFoods = when (sort) {
            TopFoodsSort.FREQUENCY -> rawStats.sortedWith(
                compareByDescending<HabitTopFoodStat> { it.occurrences }
                    .thenByDescending { it.distinctDays }
                    .thenByDescending { it.totalKcal }
            )
            TopFoodsSort.KCAL -> rawStats.sortedByDescending { it.totalKcal }
            TopFoodsSort.PROTEIN -> rawStats.sortedByDescending { it.totalProtein }
            TopFoodsSort.GRAMS -> rawStats.sortedByDescending { it.totalGrams }
        }

        val top3KcalShare = rawStats
            .sortedByDescending { it.totalKcal }
            .take(3)
            .sumOf { it.kcalSharePercent }
            .roundToInt()
            .coerceIn(0, 100)

        val dbCount = logs.count { it.source.equals(FoodSource.DATABASE, ignoreCase = true) }
        val dbPct = ((dbCount.toDouble() / logs.size.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)

        // Distribuzione fasce orarie
        val morning = mutableListOf<MealLogEntity>()
        val lunch = mutableListOf<MealLogEntity>()
        val afternoon = mutableListOf<MealLogEntity>()
        val evening = mutableListOf<MealLogEntity>()

        logs.forEach { log ->
            val hour = Instant.ofEpochMilli(log.timestamp).atZone(zoneId).hour
            when (hour) {
                in 5..10 -> morning += log
                in 11..14 -> lunch += log
                in 15..18 -> afternoon += log
                else -> evening += log
            }
        }

        val timingBuckets = listOf(
            buildBucket("morning", "Mattina", "05–11", morning, totalKcalAll),
            buildBucket("lunch", "Pranzo", "11–15", lunch, totalKcalAll),
            buildBucket("afternoon", "Pomeriggio", "15–19", afternoon, totalKcalAll),
            buildBucket("evening", "Sera", "19–05", evening, totalKcalAll)
        )

        return LocalHabitMetrics(
            totalLogs = logs.size,
            trackedDays = trackedDays,
            uniqueFoodsCount = rawStats.size,
            avgMealsPerDay = logs.size.toDouble() / trackedDays.toDouble(),
            avgDailyKcal = logs.sumOf { it.kcal } / trackedDays.toDouble(),
            avgDailyProtein = totalProteinAll / trackedDays.toDouble(),
            top3KcalConcentrationPct = top3KcalShare,
            dbPrecisionPct = dbPct,
            topFoods = sortedFoods,
            timingBuckets = timingBuckets
        )
    }

    private fun buildBucket(
        id: String,
        label: String,
        rangeLabel: String,
        items: List<MealLogEntity>,
        totalKcalAll: Double
    ): MealTimingBucket {
        val kcal = items.sumOf { it.kcal }
        val protein = items.sumOf { it.protein }
        return MealTimingBucket(
            id = id,
            label = label,
            rangeLabel = rangeLabel,
            totalKcal = kcal,
            totalProtein = protein,
            logsCount = items.size,
            kcalSharePercent = (kcal / totalKcalAll) * 100.0
        )
    }

    private val WHITESPACE_REGEX = Regex("\\s+")

    private fun normalizeName(raw: String): String =
        raw.trim().lowercase().replace(WHITESPACE_REGEX, " ")
}
