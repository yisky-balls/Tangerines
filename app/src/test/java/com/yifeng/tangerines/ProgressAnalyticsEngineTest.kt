package com.yifeng.tangerines

import com.yifeng.tangerines.data.local.DailySummaryPointRow
import com.yifeng.tangerines.data.local.FoodPeriodAggregateRow
import com.yifeng.tangerines.data.local.WeightEntryEntity
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.WeightGoalMode
import com.yifeng.tangerines.domain.EvaluationTone
import com.yifeng.tangerines.domain.PaceStatus
import com.yifeng.tangerines.domain.ProgressAnalyticsEngine
import com.yifeng.tangerines.domain.WeightAnalytics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressAnalyticsEngineTest {

    @Test
    fun computesBulkWeeklyRateAdaptiveTdeeStreakAndTopFoods() {
        // 14 giorni di lean bulk: +0.50 kg in 14 giorni (~+0.25 kg/settimana = ~+275 kcal/g surplus)
        // Media kcal ~2800 -> TDEE stimato ~2525 kcal
        val weightEntries = listOf(
            WeightEntryEntity(dateIso = "2026-11-10", weightKg = 63.00),
            WeightEntryEntity(dateIso = "2026-11-14", weightKg = 63.15),
            WeightEntryEntity(dateIso = "2026-11-17", weightKg = 63.25),
            WeightEntryEntity(dateIso = "2026-11-21", weightKg = 63.40),
            WeightEntryEntity(dateIso = "2026-11-24", weightKg = 63.50)
        )
        val weightSummary = WeightAnalytics.computeSummary(weightEntries)

        val calDays = (18..24).map { day ->
            DailySummaryPointRow(
                dateIso = "2026-11-$day",
                kcal = 2800.0,
                protein = 152.0,
                carbs = 380.0,
                fat = 72.0,
                itemCount = 10
            )
        }
        val foods = listOf(
            FoodPeriodAggregateRow("Pasta cotta", totalKcal = 6000.0, totalProtein = 220.0, totalGrams = 3800.0, occurrences = 12),
            FoodPeriodAggregateRow("Petto di pollo", totalKcal = 2200.0, totalProtein = 462.0, totalGrams = 2000.0, occurrences = 10),
            FoodPeriodAggregateRow("Mandarino", totalKcal = 1800.0, totalProtein = 27.0, totalGrams = 3400.0, occurrences = 20)
        )
        val settings = AppSettings(
            targetKcal = 2700,
            targetProtein = 150,
            weightGoalMode = WeightGoalMode.BULK
        )

        val insights = ProgressAnalyticsEngine.compute(
            allWeightPoints = weightSummary.points,
            periodWeightPoints = weightSummary.points,
            allCalorieDays = calDays,
            periodCalorieDays = calDays,
            foodAggregates = foods,
            settings = settings,
            todayIso = "2026-11-24"
        )

        assertNotNull(insights.weeklyWeightRateKg)
        assertEquals(0.25, insights.weeklyWeightRateKg!!, 0.03)
        assertEquals(PaceStatus.OPTIMAL, insights.paceStatus)
        assertNotNull(insights.estimatedTdeeKcal)
        assertTrue(insights.estimatedTdeeKcal!! in 2400..2680)
        assertEquals(7, insights.currentStreakDays)
        assertEquals(28, insights.consistencyGrid28.size)
        assertEquals(7, insights.daysTrackedLast28)
        assertEquals(EvaluationTone.EXCELLENT, insights.consistencyGrid28.last().tone)
        assertEquals(2.4, insights.avgProteinPerKg ?: 0.0, 0.1)
        assertEquals(100, insights.avgDailyTargetDeltaKcal)

        // Ranking differenziato per metrica
        assertEquals("Pasta cotta", insights.topFoodsByKcal.first().foodName)
        assertEquals("Petto di pollo", insights.topFoodsByProtein.first().foodName)
        assertEquals("Pasta cotta", insights.topFoodsByGrams.first().foodName)
    }

    @Test
    fun flagsWeightLossDuringBulkAndHandlesInsufficientTdeeData() {
        val entries = listOf(
            WeightEntryEntity(dateIso = "2026-11-20", weightKg = 64.0),
            WeightEntryEntity(dateIso = "2026-11-24", weightKg = 63.6)
        )
        val summary = WeightAnalytics.computeSummary(entries)

        val insights = ProgressAnalyticsEngine.compute(
            allWeightPoints = summary.points,
            periodWeightPoints = summary.points,
            allCalorieDays = emptyList(),
            periodCalorieDays = emptyList(),
            foodAggregates = emptyList(),
            settings = AppSettings(weightGoalMode = WeightGoalMode.BULK),
            todayIso = "2026-11-24"
        )

        assertEquals(PaceStatus.WRONG_DIRECTION, insights.paceStatus)
        assertNull(insights.estimatedTdeeKcal)
        assertEquals(0, insights.currentStreakDays)
    }
}
