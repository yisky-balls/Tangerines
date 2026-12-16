package com.yifeng.tangerines

import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.FoodSource
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.TangerinesDatabase
import com.yifeng.tangerines.data.remote.LlmFoodItem
import com.yifeng.tangerines.domain.MacroCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MacroCalculatorTest {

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
        ),
        FoodItemEntity(
            id = "seed-latte",
            name = "Latte PS",
            aliases = "latte, latte parzialmente scremato",
            kcalPer100g = 46.0,
            proteinPer100g = 3.3,
            carbsPer100g = 4.9,
            fatPer100g = 1.5,
            unitWeightGrams = 200.0,
            unitLabel = "bicchiere"
        ),
        FoodItemEntity(
            id = "seed-pasta",
            name = "Pasta cotta",
            aliases = "pasta, rigatoni",
            kcalPer100g = 158.0,
            proteinPer100g = 5.8,
            carbsPer100g = 30.9,
            fatPer100g = 0.9
        )
    )

    @Test
    fun hybridResolutionOverridesLlmMacrosForDatabaseFoods() {
        val llmItem = LlmFoodItem(
            name = "pollo",
            grams = 200.0,
            kcal = 310.0,
            protein = 50.0,
            carbs = 2.0,
            fat = 9.0,
            source = "estimated"
        )

        val calc = MacroCalculator.resolveHybridItem(llmItem, foods)

        assertEquals(FoodSource.DATABASE, calc.source)
        assertEquals("Petto di pollo", calc.resolvedName)
        assertEquals("seed-pollo", calc.foodItemId)
        assertEquals(200.0, calc.grams, 0.01)
        assertEquals(220.0, calc.kcal, 0.01)
        assertEquals(46.2, calc.protein, 0.01)
        assertEquals(0.0, calc.carbs, 0.01)
        assertEquals(2.4, calc.fat, 0.01)
    }

    @Test
    fun hybridResolutionKeepsEstimateForUnknownFood() {
        val llmItem = LlmFoodItem(
            name = "Tiramisu della nonna",
            grams = 120.0,
            kcal = 340.0,
            protein = 6.2,
            carbs = 38.0,
            fat = 18.5,
            source = "estimated"
        )

        val calc = MacroCalculator.resolveHybridItem(llmItem, foods)

        assertEquals(FoodSource.ESTIMATED, calc.source)
        assertNull(calc.foodItemId)
        assertEquals("Tiramisu della nonna", calc.resolvedName)
        assertEquals(340.0, calc.kcal, 0.01)
        assertEquals(18.5, calc.fat, 0.01)
    }

    @Test
    fun tonnoConOlioNeverResolvesToOlioEvoEvenIfMarkedDatabase() {
        val estimatedTuna = LlmFoodItem(
            name = "Tonno sott'olio",
            grams = 37.0,
            kcal = 74.0,
            protein = 9.3,
            carbs = 0.0,
            fat = 4.1,
            source = "estimated"
        )
        val calcEst = MacroCalculator.resolveHybridItem(estimatedTuna, foods)
        assertEquals(FoodSource.ESTIMATED, calcEst.source)
        assertNull(calcEst.foodItemId)
        assertEquals("Tonno sott'olio", calcEst.resolvedName)
        assertEquals(74.0, calcEst.kcal, 0.01)

        // Anche se il modello sbagliasse impostando source="database" e dbFoodName="Olio EVO"
        val mislabeledTuna = LlmFoodItem(
            name = "Tonno con olio",
            grams = 37.0,
            kcal = 74.0,
            protein = 9.3,
            carbs = 0.0,
            fat = 4.1,
            source = "database",
            dbFoodName = "Olio EVO"
        )
        val calcMislabeled = MacroCalculator.resolveHybridItem(mislabeledTuna, foods)
        assertEquals(FoodSource.ESTIMATED, calcMislabeled.source)
        assertNull(calcMislabeled.foodItemId)
        assertEquals(74.0, calcMislabeled.kcal, 0.01)
    }

    @Test
    fun unitLabelsAndDerivativeModifiersDoNotHijackDifferentFoods() {
        assertNull(MacroCalculator.findMatchingFood("noci", foods))
        assertNull(MacroCalculator.findMatchingFood("cucchiaio di miele", foods))
        assertNull(MacroCalculator.findMatchingFood("bicchiere di succo", foods))
        assertNull(MacroCalculator.findMatchingFood("vasetto di budino", foods))
        assertNull(MacroCalculator.findMatchingFood("burro d'arachidi", foods))
        assertNull(MacroCalculator.findMatchingFood("latte di cocco", foods))
        assertNull(MacroCalculator.findMatchingFood("pasta col tonno", foods))
        assertNull(MacroCalculator.findMatchingFood("yogurt alla fragola", foods))
        assertNull(MacroCalculator.findMatchingFood("tonno sott'olio", foods))
    }

    @Test
    fun validHeadNounAndCookingVariantsStillMatchDatabase() {
        assertEquals("seed-pollo", MacroCalculator.findMatchingFood("petto di pollo", foods)?.id)
        assertEquals("seed-pollo", MacroCalculator.findMatchingFood("pollo alla piastra", foods)?.id)
        assertEquals("seed-olio-evo", MacroCalculator.findMatchingFood("olio d'oliva", foods)?.id)
        assertEquals("seed-mandarino", MacroCalculator.findMatchingFood("mandarini freschi", foods)?.id)
    }

    @Test
    fun recalculateForNewGramsUsesExactDbValuesWhenLinked() {
        val pollo = foods.first { it.id == "seed-pollo" }
        val log = MealLogEntity(
            id = "log-1",
            dateIso = "2026-11-24",
            foodName = pollo.name,
            foodItemId = pollo.id,
            grams = 150.0,
            kcal = 165.0,
            protein = 34.7,
            carbs = 0.0,
            fat = 1.8,
            source = FoodSource.DATABASE
        )

        val updated = MacroCalculator.recalculateForNewGrams(log, pollo, 250.0)

        assertEquals(250.0, updated.grams, 0.01)
        assertEquals(275.0, updated.kcal, 0.01)
        assertEquals(57.8, updated.protein, 0.01)
        assertEquals(3.0, updated.fat, 0.01)
    }

    @Test
    fun recalculateForNewGramsScalesProportionallyForEstimatedFood() {
        val log = MealLogEntity(
            id = "log-est",
            dateIso = "2026-11-24",
            foodName = "Pizza margherita",
            foodItemId = null,
            grams = 200.0,
            kcal = 520.0,
            protein = 22.0,
            carbs = 66.0,
            fat = 18.0,
            source = FoodSource.ESTIMATED
        )

        val updated = MacroCalculator.recalculateForNewGrams(log, null, 100.0)

        assertEquals(100.0, updated.grams, 0.01)
        assertEquals(260.0, updated.kcal, 0.01)
        assertEquals(11.0, updated.protein, 0.01)
        assertEquals(33.0, updated.carbs, 0.01)
        assertEquals(9.0, updated.fat, 0.01)
    }
}
