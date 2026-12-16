package com.yifeng.tangerines

import com.yifeng.tangerines.data.local.DailySummaryPointRow
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.WeightGoalMode
import com.yifeng.tangerines.domain.DayEvaluationEngine
import com.yifeng.tangerines.domain.EvaluationTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DayEvaluationEngineTest {

    @Test
    fun evaluatesBalancedDayWithTargetsAsExcellent() {
        val day = DailySummaryPointRow(
            dateIso = "2026-11-24",
            kcal = 2500.0,
            protein = 155.0,
            carbs = 330.0,
            fat = 62.0,
            itemCount = 12
        )
        val settings = AppSettings(targetKcal = 2500, targetProtein = 150)

        val eval = DayEvaluationEngine.evaluate("2026-11-24", day, settings, latestWeightKg = 63.7)

        assertEquals(100, eval.score)
        assertEquals("OTTIMA", eval.grade)
        assertEquals(EvaluationTone.EXCELLENT, eval.tone)
        assertEquals(1.0f, eval.distribution.proteinPct + eval.distribution.carbsPct + eval.distribution.fatPct, 0.01f)
    }

    @Test
    fun differentiatesBulkVsCutOnCalorieSurplusAndDeficit() {
        val surplusDay = DailySummaryPointRow(
            dateIso = "2026-11-24",
            kcal = 2750.0, // +10% su target 2500
            protein = 155.0,
            carbs = 380.0,
            fat = 66.0,
            itemCount = 10
        )
        val bulkEval = DayEvaluationEngine.evaluate(
            dateIso = "2026-11-24",
            day = surplusDay,
            settings = AppSettings(targetKcal = 2500, targetProtein = 150, weightGoalMode = WeightGoalMode.BULK),
            latestWeightKg = 63.7
        )
        val cutEval = DayEvaluationEngine.evaluate(
            dateIso = "2026-11-24",
            day = surplusDay,
            settings = AppSettings(targetKcal = 2500, targetProtein = 150, weightGoalMode = WeightGoalMode.CUT),
            latestWeightKg = 63.7
        )

        assertEquals(100, bulkEval.score)
        assertTrue(bulkEval.score > cutEval.score)
    }

    @Test
    fun penalizesLowProteinAndHighSurplus() {
        val day = DailySummaryPointRow(
            dateIso = "2026-11-23",
            kcal = 3500.0,
            protein = 60.0,
            carbs = 360.0,
            fat = 195.0,
            itemCount = 6
        )
        val settings = AppSettings(targetKcal = 2500, targetProtein = 150)

        val eval = DayEvaluationEngine.evaluate("2026-11-23", day, settings, latestWeightKg = 63.0)

        assertTrue(eval.score < 50)
        assertEquals("DA RIVEDERE", eval.grade)
        assertEquals(EvaluationTone.ALERT, eval.tone)
    }

    @Test
    fun handlesEmptyDayCleanly() {
        val eval = DayEvaluationEngine.evaluate("2026-11-26", null, AppSettings(), latestWeightKg = 63.0)

        assertEquals(0, eval.score)
        assertEquals("VUOTA", eval.grade)
        assertEquals(EvaluationTone.EMPTY, eval.tone)
    }
}
