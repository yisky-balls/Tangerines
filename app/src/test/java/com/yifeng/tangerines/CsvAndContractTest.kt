package com.yifeng.tangerines

import com.yifeng.tangerines.data.local.DailySummaryPointRow
import com.yifeng.tangerines.data.local.FoodSource
import com.yifeng.tangerines.data.local.HabitMemoryEntity
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.PersonalNoteEntity
import com.yifeng.tangerines.data.local.TangerinesDatabase
import com.yifeng.tangerines.data.local.WeightEntryEntity
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.remote.GeminiApiClient
import com.yifeng.tangerines.data.remote.GeminiApiException
import com.yifeng.tangerines.data.remote.SheetsSyncClient
import com.yifeng.tangerines.data.remote.SheetsSyncOperation
import com.yifeng.tangerines.data.remote.SheetsSyncRequest
import com.yifeng.tangerines.data.remote.TrackerAction
import com.yifeng.tangerines.domain.CsvFoodCodec
import com.yifeng.tangerines.domain.HabitAnalyticsEngine
import com.yifeng.tangerines.domain.TopFoodsSort
import com.yifeng.tangerines.essential.EssentialDeviceSupport
import com.yifeng.tangerines.essential.InputEventParser
import com.yifeng.tangerines.sync.HabitAnalysisScheduler
import java.time.ZoneId
import java.time.ZonedDateTime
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

    @Test
    fun geminiRequestAttachesInlineAudioAndParsesMixedFoodAndPersonalNote() {
        val client = GeminiApiClient()
        val requestJson = client.buildRequestBodyJson(
            systemInstruction = "sys",
            promptText = "prompt",
            imageBase64Jpeg = null,
            audioBase64 = "AAAAIGZ0eXBtcDQy",
            audioMimeType = "audio/mp4"
        ).toString()
        assertTrue(requestJson.contains("\"mime_type\":\"audio/mp4\""))
        assertTrue(requestJson.contains("\"data\":\"AAAAIGZ0eXBtcDQy\""))

        val mixedRaw = """
            {
              "candidates": [
                {
                  "finishReason": "STOP",
                  "content": {
                    "parts": [
                      {
                        "text": "{\"action\":\"ADD\",\"target_log_id\":null,\"weight_kg\":null,\"transcript\":\"Ho mangiato 200g di pollo e ricordami di comprare la creatina domani\",\"items\":[{\"name\":\"Petto di pollo\",\"grams\":200,\"kcal\":220,\"protein\":46.2,\"carbs\":0,\"fat\":2.4,\"source\":\"database\",\"db_food_name\":\"Petto di pollo\"}],\"note\":{\"title\":\"Comprare creatina\",\"body\":\"• Comprare la creatina domani\",\"category\":\"Spesa\",\"tags\":[\"integratori\",\"spesa\"]},\"reply\":\"Registrato pollo e salvato promemoria spesa.\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsedMixed = client.extractAndParseResponse(mixedRaw)
        assertEquals(TrackerAction.ADD, parsedMixed.action)
        assertEquals(1, parsedMixed.items.size)
        assertEquals(
            "Ho mangiato 200g di pollo e ricordami di comprare la creatina domani",
            parsedMixed.transcript
        )
        assertNotNull(parsedMixed.note)
        assertEquals("Comprare creatina", parsedMixed.note!!.title)
        assertEquals("Spesa", parsedMixed.note!!.category)
        assertEquals(listOf("integratori", "spesa"), parsedMixed.note!!.tags)

        val noteOnlyRaw = """
            {
              "candidates": [
                {
                  "finishReason": "STOP",
                  "content": {
                    "parts": [
                      {
                        "text": "{\"action\":\"SAVE_NOTE\",\"target_log_id\":null,\"weight_kg\":null,\"transcript\":\"Oggi allenamento schiena andato bene, aumentare carico trazioni\",\"items\":[],\"note\":{\"title\":\"Allenamento schiena\",\"body\":\"• Sessione positiva\n• Aumentare carico trazioni la prossima volta\",\"category\":\"Allenamento\",\"tags\":[\"palestra\",\"schiena\"]},\"reply\":\"Appunto di allenamento salvato.\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsedNote = client.extractAndParseResponse(noteOnlyRaw)
        assertEquals(TrackerAction.SAVE_NOTE, parsedNote.action)
        assertTrue(parsedNote.items.isEmpty())
        assertEquals("Allenamento", parsedNote.note?.category)
    }

    @Test
    fun essentialKeySupportMatchesOnlyNothingFamilyDevices() {
        assertTrue(EssentialDeviceSupport.isNothingFamily("Nothing", "Nothing", "A069"))
        assertTrue(EssentialDeviceSupport.isNothingFamily("Nothing", "CMF", "A015"))
        assertTrue(EssentialDeviceSupport.isNothingFamily("NOTHING", "nothing", "Phone (3a)"))
        assertFalse(EssentialDeviceSupport.isNothingFamily("Google", "google", "Pixel 9"))
        assertFalse(EssentialDeviceSupport.isNothingFamily("samsung", "samsung", "SM-S928B"))
        assertFalse(EssentialDeviceSupport.isNothingFamily("OnePlus", "OnePlus", "CPH2581"))
    }

    @Test
    fun geminiWebSearchToolAndHeliumPresetAreConfigured() {
        val client = GeminiApiClient()
        val withSearch = client.buildRequestBodyJson(
            systemInstruction = "sys",
            promptText = "quante kcal ha una barretta Kinder Bueno?",
            imageBase64Jpeg = null,
            enableWebSearch = true
        ).toString()
        assertTrue(withSearch.contains("\"tools\":[{\"google_search\":{}}]"))

        val withoutSearch = client.buildRequestBodyJson(
            systemInstruction = "sys",
            promptText = "200g pasta",
            imageBase64Jpeg = null,
            enableWebSearch = false
        ).toString()
        assertFalse(withoutSearch.contains("\"google_search\""))
        assertFalse(withoutSearch.contains("\"tools\""))

        assertTrue(AppSettings.MODEL_PRESETS.contains("gemini-helium"))
    }

    @Test
    fun inputEventParserSelectsNothingGpioKeysAndDecodesRawEvdevFrames() {
        val sampleGetevent = """
            add device 1: /dev/input/event6
              name:     "volcano-qrd-wsa883x-snd-card Button Jack"
              events:
                KEY (0001): 00e2  0100
            add device 3: /dev/input/event4
              name:     "gpio-keys"
              events:
                KEY (0001): 0073  00fa
              input props:
                <none>
            add device 7: /dev/input/event0
              name:     "pmic_pwrkey"
              events:
                KEY (0001): 0074
        """.trimIndent()

        val devices = InputEventParser.parseGeteventDevices(sampleGetevent)
        assertEquals(3, devices.size)

        val selected = InputEventParser.selectEssentialKeyDevice(devices, targetScanCode = 250)
        assertNotNull(selected)
        assertEquals("/dev/input/event4", selected!!.path)
        assertEquals("gpio-keys", selected.name)
        assertTrue(250 in selected.keyCodes)

        // 64-bit struct input_event (24 byte): EV_KEY (0x0001), code 0x00fa (250), value 1 (DOWN)
        val frame64Down = ByteArray(24)
        frame64Down[16] = 0x01
        frame64Down[17] = 0x00
        frame64Down[18] = 0xFA.toByte()
        frame64Down[19] = 0x00
        frame64Down[20] = 0x01
        val evDown = InputEventParser.decodeInputEvent(frame64Down, is64Bit = true)
        assertNotNull(evDown)
        assertEquals(InputEventParser.EV_KEY, evDown!!.type)
        assertEquals(250, evDown.code)
        assertEquals(InputEventParser.VALUE_DOWN, evDown.value)

        // 32-bit struct input_event (16 byte): EV_KEY (0x0001), code 0x00fa (250), value 0 (UP)
        val frame32Up = ByteArray(16)
        frame32Up[8] = 0x01
        frame32Up[10] = 0xFA.toByte()
        frame32Up[12] = 0x00
        val evUp = InputEventParser.decodeInputEvent(frame32Up, is64Bit = false)
        assertNotNull(evUp)
        assertEquals(InputEventParser.EV_KEY, evUp!!.type)
        assertEquals(250, evUp.code)
        assertEquals(InputEventParser.VALUE_UP, evUp.value)
    }

    @Test
    fun habitAnalyticsEngineComputesTopFoodsVarietyAndTimingBuckets() {
        val zone = ZoneId.of("Europe/Rome")
        val lunchTs = ZonedDateTime.of(2026, 12, 22, 13, 0, 0, 0, zone).toInstant().toEpochMilli()
        val dinnerTs = ZonedDateTime.of(2026, 12, 22, 20, 30, 0, 0, zone).toInstant().toEpochMilli()
        val lunchDay2Ts = ZonedDateTime.of(2026, 12, 23, 12, 45, 0, 0, zone).toInstant().toEpochMilli()

        val logs = listOf(
            MealLogEntity(
                dateIso = "2026-12-22",
                timestamp = lunchTs,
                foodName = "Petto di pollo",
                grams = 200.0,
                kcal = 220.0,
                protein = 46.0,
                carbs = 0.0,
                fat = 2.4,
                source = FoodSource.DATABASE
            ),
            MealLogEntity(
                dateIso = "2026-12-22",
                timestamp = dinnerTs,
                foodName = "Riso basmati",
                grams = 150.0,
                kcal = 534.0,
                protein = 12.0,
                carbs = 117.0,
                fat = 0.9,
                source = FoodSource.DATABASE
            ),
            MealLogEntity(
                dateIso = "2026-12-23",
                timestamp = lunchDay2Ts,
                foodName = "Petto di pollo",
                grams = 180.0,
                kcal = 198.0,
                protein = 41.5,
                carbs = 0.0,
                fat = 2.1,
                source = FoodSource.DATABASE
            )
        )

        val byFreq = HabitAnalyticsEngine.compute(logs, TopFoodsSort.FREQUENCY, zone)
        assertEquals(2, byFreq.trackedDays)
        assertEquals(2, byFreq.uniqueFoodsCount)
        assertEquals("Petto di pollo", byFreq.topFoods.first().foodName)
        assertEquals(2, byFreq.topFoods.first().occurrences)
        assertEquals(2, byFreq.topFoods.first().distinctDays)

        val byKcal = HabitAnalyticsEngine.compute(logs, TopFoodsSort.KCAL, zone)
        assertEquals("Riso basmati", byKcal.topFoods.first().foodName)

        val lunchBucket = byFreq.timingBuckets.first { it.id == "lunch" }
        val eveningBucket = byFreq.timingBuckets.first { it.id == "evening" }
        assertEquals(2, lunchBucket.logsCount)
        assertEquals(1, eveningBucket.logsCount)
        assertTrue(eveningBucket.kcalSharePercent > 50.0)
    }

    @Test
    fun geminiHabitAnalysisContractBuildsCuratedPromptAndParsesResponse() {
        val client = GeminiApiClient()
        val prompt = client.buildHabitAnalysisPrompt(
            settings = AppSettings(targetKcal = 2750, targetProtein = 160),
            dailySummaries30d = listOf(
                DailySummaryPointRow("2026-12-23", 2680.0, 158.0, 340.0, 62.0, 6)
            ),
            recentLogs7d = listOf(
                MealLogEntity(
                    dateIso = "2026-12-23",
                    foodName = "Petto di pollo",
                    grams = 200.0,
                    kcal = 220.0,
                    protein = 46.2,
                    carbs = 0.0,
                    fat = 2.4
                )
            ),
            topFoods30d = emptyList(),
            recentWeights30d = listOf(WeightEntryEntity("2026-12-23", 64.2)),
            relevantNotes14d = listOf(
                PersonalNoteEntity(
                    dateIso = "2026-12-23",
                    title = "Allenamento gambe",
                    body = "Buona energia ma crampi la sera",
                    category = "Allenamento"
                )
            ),
            existingMemories = listOf(
                HabitMemoryEntity(
                    id = "mem-1",
                    category = "Carenza",
                    fact = "Pochi acidi grassi omega-3 nella settimana",
                    confidence = "HIGH"
                )
            )
        )

        assertTrue(prompt.contains("MEMORIA STORICA PERTINENTE"))
        assertTrue(prompt.contains("id=mem-1"))
        assertTrue(prompt.contains("Allenamento gambe"))
        assertTrue(prompt.contains("2750"))

        val reqJson = client.buildHabitAnalysisRequestJson(prompt, enableWebSearch = true).toString()
        assertTrue(reqJson.contains("\"google_search\""))
        assertTrue(reqJson.contains("\"habit_score\""))
        assertTrue(reqJson.contains("\"micronutrients\""))
        assertTrue(reqJson.contains("\"memory_upserts\""))

        val rawResponse = """
            {
              "candidates": [
                {
                  "finishReason": "STOP",
                  "content": {
                    "parts": [
                      { "thought": true, "text": "Analyzing 30d habits..." },
                      {
                        "text": "{\"habit_score\":82,\"headline\":\"Ottime proteine, spingi su fibre e omega-3\",\"summary\":\"Media proteica centrata sul target bulk, ma prevalgono pollo e riso con poche fonti di grassi essenziali.\",\"macro_insights\":[{\"area\":\"Proteine\",\"status\":\"GOOD\",\"detail\":\"Costanti intorno a 158g/giorno.\"}],\"improvements\":[{\"title\":\"Integra omega-3\",\"action\":\"Aggiungi 2 porzioni di salmone o 15g di noci a settimana.\",\"priority\":\"HIGH\"}],\"micronutrients\":[{\"nutrient\":\"Magnesio\",\"status\":\"WATCH\",\"reason\":\"Crampi post gambe e pochi semi/verdure verdi.\",\"food_suggestion\":\"Spinaci, mandorle, semi di zucca\"}],\"secondary_insights\":[{\"title\":\"Concentrazione serale\",\"detail\":\"Oltre il 45% delle kcal arriva dopo le 19.\",\"tag\":\"Timing\"}],\"memory_upserts\":[{\"id\":\"mem-1\",\"category\":\"Carenza\",\"fact\":\"Omega-3 e magnesio ricorrentemente bassi\",\"confidence\":\"HIGH\"}],\"memory_prune_ids\":[]}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = client.extractAndParseHabitResponse(rawResponse)
        assertEquals(82, parsed.habitScore)
        assertEquals(1, parsed.macroInsights.size)
        assertEquals(1, parsed.improvements.size)
        assertEquals("Magnesio", parsed.micronutrients.first().nutrient)
        assertEquals("mem-1", parsed.memoryUpserts.first().id)

        val zone = ZoneId.of("Europe/Rome")
        val delayBefore = HabitAnalysisScheduler.computeInitialDelayMinutesToEvening(
            ZonedDateTime.of(2026, 12, 23, 20, 0, 0, 0, zone)
        )
        assertEquals(150L, delayBefore)
        val delayAfter = HabitAnalysisScheduler.computeInitialDelayMinutesToEvening(
            ZonedDateTime.of(2026, 12, 23, 23, 0, 0, 0, zone)
        )
        assertEquals(23L * 60L + 30L, delayAfter)
    }
}
