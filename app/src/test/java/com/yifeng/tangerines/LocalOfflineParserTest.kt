package com.yifeng.tangerines

import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.FoodSource
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.TangerinesDatabase
import com.yifeng.tangerines.data.remote.TrackerAction
import com.yifeng.tangerines.domain.LocalOfflineParser
import com.yifeng.tangerines.domain.OfflineParseOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalOfflineParserTest {

    private val foods = TangerinesDatabase.STARTER_FOODS + listOf(
        FoodItemEntity(
            id = "seed-burro",
            name = "Burro",
            aliases = "butter",
            kcalPer100g = 717.0,
            proteinPer100g = 0.8,
            carbsPer100g = 0.1,
            fatPer100g = 81.1,
            unitWeightGrams = 10.0,
            unitLabel = "noce"
        )
    )

    @Test
    fun parsesMultiItemCompoundSentenceWithGramsAndUnits() {
        val outcome = LocalOfflineParser.parse(
            rawInput = "200g pollo e 2 mandarini",
            foods = foods,
            todayLogs = emptyList()
        )

        assertTrue(outcome is OfflineParseOutcome.Matched)
        val res = (outcome as OfflineParseOutcome.Matched).response
        assertEquals(TrackerAction.ADD, res.action)
        assertEquals(2, res.items.size)

        assertEquals("Petto di pollo", res.items[0].name)
        assertEquals(200.0, res.items[0].grams, 0.01)
        assertEquals(220.0, res.items[0].kcal, 0.01)

        assertEquals("Mandarino", res.items[1].name)
        assertEquals(160.0, res.items[1].grams, 0.01) // 2 x 80g
        assertEquals(84.8, res.items[1].kcal, 0.01)
    }

    @Test
    fun parsesItalianDecimalAndHalfUnitQuantities() {
        val outcome = LocalOfflineParser.parse(
            rawInput = "1,5 mandarini",
            foods = foods,
            todayLogs = emptyList()
        )

        assertTrue(outcome is OfflineParseOutcome.Matched)
        val item = (outcome as OfflineParseOutcome.Matched).response.items.first()
        assertEquals("Mandarino", item.name)
        assertEquals(120.0, item.grams, 0.01)
    }

    @Test
    fun parsesPortionUnitsAndRejectsCompositeCondimentFalsePositives() {
        val yogurtOutcome = LocalOfflineParser.parse("1 vasetto yogurt greco", foods, emptyList())
        assertTrue(yogurtOutcome is OfflineParseOutcome.Matched)
        assertEquals(150.0, (yogurtOutcome as OfflineParseOutcome.Matched).response.items.first().grams, 0.01)

        val oilOutcome = LocalOfflineParser.parse("2 cucchiai d'olio", foods, emptyList())
        assertTrue(oilOutcome is OfflineParseOutcome.Matched)
        assertEquals("Olio EVO", (oilOutcome as OfflineParseOutcome.Matched).response.items.first().name)
        assertEquals(20.0, oilOutcome.response.items.first().grams, 0.01)

        // Non deve MAI trasformare "37g tonno con olio" in Olio EVO né "30g noci" in Burro!
        val tunaOutcome = LocalOfflineParser.parse("37g tonno con olio", foods, emptyList())
        assertTrue(tunaOutcome is OfflineParseOutcome.Unmatched)

        val walnutsOutcome = LocalOfflineParser.parse("30g noci", foods, emptyList())
        assertTrue(walnutsOutcome is OfflineParseOutcome.Unmatched)
    }

    @Test
    fun replacesWrongLoggedFoodOffline() {
        val wrongOilLog = MealLogEntity(
            id = "log-olio",
            dateIso = "2026-11-26",
            foodName = "Olio EVO",
            foodItemId = "seed-olio-evo",
            grams = 37.0,
            kcal = 327.1,
            protein = 0.0,
            carbs = 0.0,
            fat = 37.0,
            source = FoodSource.DATABASE
        )

        val outcome = LocalOfflineParser.parse(
            rawInput = "sostituisci olio con 2 mandarini",
            foods = foods,
            todayLogs = listOf(wrongOilLog)
        )

        assertTrue(outcome is OfflineParseOutcome.Matched)
        val res = (outcome as OfflineParseOutcome.Matched).response
        assertEquals(TrackerAction.REPLACE, res.action)
        assertEquals("log-olio", res.targetLogId)
        assertEquals("Mandarino", res.items.first().name)
        assertEquals(160.0, res.items.first().grams, 0.01)
    }

    @Test
    fun subtractsSingleMandarinoFromTwoLoggedMandarini() {
        val existingLog = MealLogEntity(
            id = "log-mandarini",
            dateIso = "2026-11-24",
            foodName = "Mandarino",
            foodItemId = "seed-mandarino",
            grams = 160.0,
            kcal = 84.8,
            protein = 1.3,
            carbs = 21.3,
            fat = 0.5,
            source = FoodSource.DATABASE
        )

        val outcome = LocalOfflineParser.parse(
            rawInput = "togli un mandarino",
            foods = foods,
            todayLogs = listOf(existingLog)
        )

        assertTrue(outcome is OfflineParseOutcome.Matched)
        val res = (outcome as OfflineParseOutcome.Matched).response
        assertEquals(TrackerAction.UPDATE, res.action)
        assertEquals("log-mandarini", res.targetLogId)
        assertEquals(80.0, res.items.first().grams, 0.01)
        assertEquals(42.4, res.items.first().kcal, 0.01)
    }

    @Test
    fun deletesLogWhenRemovingFullQuantity() {
        val existingLog = MealLogEntity(
            id = "log-mandarino-1",
            dateIso = "2026-11-24",
            foodName = "Mandarino",
            foodItemId = "seed-mandarino",
            grams = 80.0,
            kcal = 42.4,
            protein = 0.6,
            carbs = 10.6,
            fat = 0.2,
            source = FoodSource.DATABASE
        )

        val outcome = LocalOfflineParser.parse(
            rawInput = "togli un mandarino",
            foods = foods,
            todayLogs = listOf(existingLog)
        )

        assertTrue(outcome is OfflineParseOutcome.Matched)
        val res = (outcome as OfflineParseOutcome.Matched).response
        assertEquals(TrackerAction.DELETE, res.action)
        assertEquals("log-mandarino-1", res.targetLogId)
    }

    @Test
    fun updatesExistingLogGramsDeterministically() {
        val existingLog = MealLogEntity(
            id = "log-pollo",
            dateIso = "2026-11-24",
            foodName = "Petto di pollo",
            foodItemId = "seed-pollo",
            grams = 150.0,
            kcal = 165.0,
            protein = 34.7,
            carbs = 0.0,
            fat = 1.8,
            source = FoodSource.DATABASE
        )

        val outcome = LocalOfflineParser.parse(
            rawInput = "il pollo era 200g",
            foods = foods,
            todayLogs = listOf(existingLog)
        )

        assertTrue(outcome is OfflineParseOutcome.Matched)
        val res = (outcome as OfflineParseOutcome.Matched).response
        assertEquals(TrackerAction.UPDATE, res.action)
        assertEquals("log-pollo", res.targetLogId)
        assertEquals(200.0, res.items.first().grams, 0.01)
        assertEquals(220.0, res.items.first().kcal, 0.01)
    }

    @Test
    fun returnsUnmatchedForUnknownFoodOffline() {
        val outcome = LocalOfflineParser.parse(
            rawInput = "150g carbonara al ristorante",
            foods = foods,
            todayLogs = emptyList()
        )
        assertTrue(outcome is OfflineParseOutcome.Unmatched)
    }
}
