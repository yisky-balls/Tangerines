package com.yifeng.tangerines

import com.yifeng.tangerines.data.local.FoodSource
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.TangerinesDatabase
import com.yifeng.tangerines.data.remote.GeminiApiClient
import com.yifeng.tangerines.data.remote.GeminiApiException
import com.yifeng.tangerines.data.remote.SheetsSyncClient
import com.yifeng.tangerines.data.remote.SheetsSyncOperation
import com.yifeng.tangerines.data.remote.SheetsSyncRequest
import com.yifeng.tangerines.data.remote.TrackerAction
import com.yifeng.tangerines.domain.CsvFoodCodec
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CsvAndContractTest {

    @Test
    fun csvRoundTripPreservesFoodsAndUnitWeights() {
        val original = TangerinesDatabase.STARTER_FOODS
        val exported = CsvFoodCodec.exportToCsv(original)
        val reimported = CsvFoodCodec.importFromCsv(exported)

        assertEquals(original.size, reimported.size)
        val mandarino = reimported.first { it.name == "Mandarino" }
        assertEquals(53.0, mandarino.kcalPer100g, 0.01)
        assertEquals(80.0, mandarino.unitWeightGrams ?: 0.0, 0.01)
        assertEquals("mandarino", mandarino.unitLabel)
    }

    @Test
    fun csvImportHandlesItalianSemicolonAndDecimalComma() {
        val italianCsv = """
            nome;alias;kcal;proteine;carboidrati;grassi;peso_unita;unita
            Fette biscottate;fetta, fette;412;11,5;73,2;6,4;8,5;fetta
        """.trimIndent()

        val imported = CsvFoodCodec.importFromCsv(italianCsv)
        assertEquals(1, imported.size)
        assertEquals("Fette biscottate", imported[0].name)
        assertEquals(11.5, imported[0].proteinPer100g, 0.01)
        assertEquals(8.5, imported[0].unitWeightGrams ?: 0.0, 0.01)
        assertEquals("fetta", imported[0].unitLabel)
    }

    @Test
    fun geminiResponseExtractionParsesStructuredContractAndProposeDbItem() {
        val client = GeminiApiClient()
        val rawApiJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"action\":\"PROPOSE_DB_ITEM\",\"target_log_id\":null,\"items\":[{\"name\":\"Barretta Proteica\",\"grams\":50,\"kcal\":185,\"protein\":17.5,\"carbs\":14,\"fat\":6,\"source\":\"estimated\"}],\"reply\":\"Ho estratto i valori per 100g e registrato 50g.\",\"proposed_db_item\":{\"name\":\"Barretta Proteica\",\"aliases\":\"barretta\",\"kcal_per_100g\":370,\"protein_per_100g\":35,\"carbs_per_100g\":28,\"fat_per_100g\":12,\"unit_weight_grams\":50,\"unit_label\":\"barretta\"}}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = client.extractAndParseResponse(rawApiJson)

        assertEquals(TrackerAction.PROPOSE_DB_ITEM, parsed.action)
        assertEquals(1, parsed.items.size)
        assertNotNull(parsed.proposedDbItem)
        assertEquals(370.0, parsed.proposedDbItem!!.kcalPer100g, 0.01)
        assertEquals(50.0, parsed.proposedDbItem!!.unitWeightGrams ?: 0.0, 0.01)
    }

    @Test
    fun geminiContractSupportsReplaceAndLogWeightAndCommittedStatePrompt() {
        val client = GeminiApiClient()

        val replaceRaw = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"action\":\"REPLACE\",\"target_log_id\":\"log-42\",\"weight_kg\":null,\"items\":[{\"name\":\"Tonno in scatola sgocciolato\",\"grams\":37,\"kcal\":74,\"protein\":9.3,\"carbs\":0,\"fat\":4.1,\"source\":\"estimated\",\"db_food_name\":null}],\"reply\":\"Sostituito con tonno.\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsedReplace = client.extractAndParseResponse(replaceRaw)
        assertEquals(TrackerAction.REPLACE, parsedReplace.action)
        assertEquals("log-42", parsedReplace.targetLogId)
        assertNull(parsedReplace.items.first().dbFoodName)
        assertEquals(74.0, parsedReplace.items.first().kcal, 0.01)

        val weightRaw = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"action\":\"LOG_WEIGHT\",\"target_log_id\":null,\"weight_kg\":64.4,\"items\":[],\"reply\":\"Peso registrato.\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsedWeight = client.extractAndParseResponse(weightRaw)
        assertEquals(TrackerAction.LOG_WEIGHT, parsedWeight.action)
        assertEquals(64.4, parsedWeight.weightKg ?: 0.0, 0.01)

        val prompt = client.buildUserContextPrompt(
            userText = "no hai usato olio EVO questo è tonno in scatola",
            hasImage = false,
            foodDatabase = TangerinesDatabase.STARTER_FOODS,
            todayLogs = listOf(
                MealLogEntity(
                    id = "log-42",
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
            ),
            recentMessages = emptyList()
        )
        assertTrue(prompt.contains("STATO REALE SALVATO NEL DATABASE OGGI"))
        assertTrue(prompt.contains("id=log-42"))
        assertTrue(prompt.contains("nome_salvato=\"Olio EVO\""))
    }

    @Test
    fun sheetsSyncPayloadSerializesUpsertAndDelete() {
        val client = SheetsSyncClient()
        val json = client.serializeRequest(
            SheetsSyncRequest(
                token = "secret123",
                operations = listOf(
                    SheetsSyncOperation(
                        op = "UPSERT",
                        logId = "uuid-1",
                        date = "2026-11-24",
                        time = "13:05",
                        name = "Petto di pollo",
                        grams = 200.0,
                        kcal = 220.0,
                        protein = 46.2,
                        carbs = 0.0,
                        fat = 2.4,
                        source = "database",
                        updatedAt = 1732450000000L
                    )
                )
            )
        )

        assertTrue(json.contains("\"op\":\"UPSERT\""))
        assertTrue(json.contains("\"log_id\":\"uuid-1\""))
        assertTrue(json.contains("\"token\":\"secret123\""))
    }

    @Test
    fun geminiRequestDoesNotCapMaxOutputTokensForThinkingModels() {
        val client = GeminiApiClient()
        val body = client.buildRequestBodyJson(
            systemInstruction = "test",
            promptText = "200g pasta",
            imageBase64Jpeg = null
        )
        val genConfig = body["generationConfig"]?.jsonObject
        assertNotNull(genConfig)
        assertFalse(
            "maxOutputTokens must not be capped low for Gemini thinking models",
            genConfig!!.containsKey("maxOutputTokens")
        )
    }

    @Test
    fun geminiResponseExtractionSkipsThoughtPartsAndCoercesNullDefaults() {
        val client = GeminiApiClient()
        val rawWithThoughts = """
            {
              "candidates": [
                {
                  "finishReason": "STOP",
                  "content": {
                    "parts": [
                      {
                        "thought": true,
                        "text": "Thinking about 200g passata con tonno and 200g pollo..."
                      },
                      {
                        "text": "{\"action\":\"ADD\",\"target_log_id\":null,\"items\":[{\"name\":\"Petto di pollo\",\"grams\":200,\"kcal\":220,\"protein\":46.2,\"carbs\":0,\"fat\":2.4,\"source\":\"database\",\"db_food_name\":\"Petto di pollo\"}],\"reply\":null}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = client.extractAndParseResponse(rawWithThoughts)
        assertEquals(TrackerAction.ADD, parsed.action)
        assertEquals(1, parsed.items.size)
        assertEquals("Petto di pollo", parsed.items.first().name)
        assertEquals("", parsed.reply)
    }

    @Test
    fun geminiResponseExtractionFlagsMaxTokensTruncationAsRetryable() {
        val client = GeminiApiClient()
        val truncatedRaw = """
            {
              "candidates": [
                {
                  "finishReason": "MAX_TOKENS",
                  "content": {
                    "parts": [
                      {
                        "text": "{\"action\":\"PROPOSE_DB_ITEM\",\"items\":[],\"proposed_db_item\":{\"name\":\"Pasta\",\"unit_weight_grams\":80},\"target_log_id\":"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        try {
            client.extractAndParseResponse(truncatedRaw)
            fail("Expected GeminiApiException on truncated JSON")
        } catch (e: GeminiApiException) {
            assertTrue(e.isRetryableParseError)
            assertTrue(e.message.orEmpty().contains("MAX_TOKENS"))
        }
    }
}
