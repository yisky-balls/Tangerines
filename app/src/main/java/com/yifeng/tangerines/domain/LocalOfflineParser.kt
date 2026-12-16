package com.yifeng.tangerines.domain

import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.remote.LlmFoodItem
import com.yifeng.tangerines.data.remote.LlmTrackerResponse
import com.yifeng.tangerines.data.remote.TrackerAction
import kotlin.math.roundToInt

sealed interface OfflineParseOutcome {
    data class Matched(val response: LlmTrackerResponse) : OfflineParseOutcome
    data class Unmatched(val reason: String) : OfflineParseOutcome
}

/**
 * Parser locale deterministico per funzionare offline (o senza API key)
 * con gli alimenti presenti nel FoodDatabase locale.
 */
object LocalOfflineParser {

    private val numberWords = mapOf(
        "mezzo" to 0.5,
        "mezza" to 0.5,
        "un" to 1.0,
        "uno" to 1.0,
        "una" to 1.0,
        "due" to 2.0,
        "tre" to 3.0,
        "quattro" to 4.0,
        "cinque" to 5.0,
        "sei" to 6.0,
        "sette" to 7.0,
        "otto" to 8.0,
        "nove" to 9.0,
        "dieci" to 10.0
    )

    private val portionUnitWords = setOf(
        "pz", "pezzi", "pezzo",
        "vasetto", "vasetti",
        "cucchiaio", "cucchiai",
        "cucchiaino", "cucchiaini",
        "bicchiere", "bicchieri",
        "fetta", "fette",
        "tazza", "tazze",
        "porzione", "porzioni",
        "scatoletta", "scatolette",
        "barattolo", "barattoli",
        "noce", "noci",
        "spicchio", "spicchi",
        "barretta", "barrette"
    )

    private val deleteVerbs = listOf("togli", "elimina", "rimuovi", "cancella", "leva")
    private val updateHints = listOf(
        " era ", " erano ", "correggi", "modifica", "cambia", "aggiorna",
        "sostituisci", "in realta", "no erano", "no era"
    )

    /**
     * Nota: "con", "senza", "sott", "sotto", "di", "d", "in", "al", "alla" NON vengono rimossi
     * indiscriminatamente se legano un alimento secondario (es. "tonno con olio", "burro d'arachidi"),
     * così il matcher non confonde mai un piatto composito con il singolo condimento.
     */
    private val leadingFillerWords = setOf(
        "ho", "mangiato", "preso", "aggiungi", "segna", "registra", "metti",
        "il", "lo", "la", "i", "gli", "le", "un", "uno", "una",
        "di", "d", "del", "dello", "della", "dei", "degli", "delle", "a", "ad", "da",
        "per", "colazione", "pranzo", "cena", "spuntino", "merenda", "oggi",
        "era", "erano", "sono", "stati", "state", "circa", "sui", "sulle",
        "togli", "elimina", "rimuovi", "cancella", "leva",
        "correggi", "modifica", "cambia", "aggiorna", "sostituisci", "in", "realta", "no"
    )

    private val trailingMealTimePhrases = listOf(
        listOf("a", "colazione"),
        listOf("a", "pranzo"),
        listOf("a", "cena"),
        listOf("per", "colazione"),
        listOf("per", "pranzo"),
        listOf("per", "cena"),
        listOf("per", "spuntino"),
        listOf("per", "merenda"),
        listOf("oggi")
    )

    private val fastPathBypassWords = setOf(
        "togli", "elimina", "rimuovi", "cancella", "leva",
        "era", "erano", "correggi", "modifica", "cambia", "aggiorna", "sostituisci",
        "riprova", "realta", "no", "non", "invece", "anziche", "sbagliato", "sbagliata",
        "peso", "pesata", "pesato", "pesata", "bilancia", "kg", "chili", "chilo",
        "salva", "database", "etichetta", "quante", "quanto", "quanti", "come", "perche"
    )

    /**
     * Fast Path deterministico (~5 ms, zero attesa Gemini):
     * restituisce una risposta `ADD` immediata SOLO quando l'input è chiaramente una semplice
     * aggiunta di alimenti presenti nel FoodDatabase (nessuna domanda, nessuna negazione/edit,
     * nessun peso corporeo e 100% dei segmenti risolti con certezza nel DB locale).
     */
    fun tryInstantDatabaseAdd(
        rawInput: String,
        foods: List<FoodItemEntity>
    ): LlmTrackerResponse? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank() || trimmed.contains('?') || foods.isEmpty()) return null
        val normalized = MacroCalculator.normalizeText(trimmed)
        if (normalized.isBlank()) return null

        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        if (tokens.any { it in fastPathBypassWords }) return null

        val outcome = parse(rawInput = trimmed, foods = foods, todayLogs = emptyList())
        return if (outcome is OfflineParseOutcome.Matched &&
            outcome.response.action == TrackerAction.ADD &&
            outcome.response.items.isNotEmpty()
        ) {
            outcome.response
        } else {
            null
        }
    }

    fun parse(
        rawInput: String,
        foods: List<FoodItemEntity>,
        todayLogs: List<MealLogEntity>
    ): OfflineParseOutcome {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            return OfflineParseOutcome.Unmatched("Messaggio vuoto.")
        }
        val normalized = MacroCalculator.normalizeText(trimmed)

        // 1. DELETE / sottrazione ("togli un mandarino", "elimina pollo")
        if (deleteVerbs.any { normalized.startsWith("$it ") || normalized.contains(" $it ") }) {
            return handleDelete(normalized, foods, todayLogs)
        }

        // 2. UPDATE ("il pollo era 200g", "correggi riso a 120g")
        if (updateHints.any { normalized.contains(it) || normalized.startsWith(it.trim() + " ") }) {
            val updateOutcome = handleUpdate(normalized, foods, todayLogs)
            if (updateOutcome is OfflineParseOutcome.Matched) {
                return updateOutcome
            }
        }

        // 3. ADD multi-item ("200g pollo e 2 mandarini", "yogurt greco 150g, 1 banana")
        val segments = trimmed
            .split(Regex("((?<!\\d),(?!\\d)|;|\\+|\\n|\\be\\b|\\bed\\b)", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val resolvedItems = mutableListOf<LlmFoodItem>()
        val unmatchedSegments = mutableListOf<String>()

        for (segment in segments) {
            val parsed = parseAddSegment(segment, foods)
            if (parsed != null) {
                resolvedItems.add(parsed)
            } else {
                unmatchedSegments.add(segment)
            }
        }

        if (resolvedItems.isNotEmpty() && unmatchedSegments.isEmpty()) {
            val totalKcal = resolvedItems.sumOf { it.kcal }.roundToInt()
            val names = resolvedItems.joinToString(", ") { "${it.name} (${it.grams.roundToInt()}g)" }
            return OfflineParseOutcome.Matched(
                LlmTrackerResponse(
                    action = TrackerAction.ADD,
                    targetLogId = null,
                    items = resolvedItems,
                    reply = "Registrato offline dal tuo database: $names ($totalKcal kcal)."
                )
            )
        }

        val reason = if (unmatchedSegments.isNotEmpty()) {
            "Non riconosciuto nel FoodDatabase locale: ${unmatchedSegments.joinToString(", ")}."
        } else {
            "Nessun alimento del FoodDatabase locale riconosciuto."
        }
        return OfflineParseOutcome.Unmatched(reason)
    }

    private fun handleDelete(
        normalized: String,
        foods: List<FoodItemEntity>,
        todayLogs: List<MealLogEntity>
    ): OfflineParseOutcome {
        if (todayLogs.isEmpty()) {
            return OfflineParseOutcome.Unmatched("Non ci sono alimenti registrati oggi da rimuovere.")
        }
        val cleaned = removeVerbs(normalized, deleteVerbs)
        val (qty, unitType, foodText) = extractQuantityAndName(cleaned)
        val matchedFood = MacroCalculator.findMatchingFood(foodText, foods)
        val targetLog = findMatchingLog(foodText, matchedFood, todayLogs)
            ?: return OfflineParseOutcome.Unmatched("Non trovo \"$foodText\" nei log di oggi.")

        // Se ha specificato una quantità da sottrarre (es. "togli un mandarino" da 2 mandarini)
        val removeGrams = computeGrams(qty, unitType, matchedFood)
        if (removeGrams != null && removeGrams > 0.0 && removeGrams < targetLog.grams - 1.0) {
            val remainingGrams = (targetLog.grams - removeGrams).coerceAtLeast(1.0)
            val updated = MacroCalculator.recalculateForNewGrams(targetLog, matchedFood, remainingGrams)
            return OfflineParseOutcome.Matched(
                LlmTrackerResponse(
                    action = TrackerAction.UPDATE,
                    targetLogId = targetLog.id,
                    items = listOf(
                        LlmFoodItem(
                            name = updated.foodName,
                            grams = updated.grams,
                            kcal = updated.kcal,
                            protein = updated.protein,
                            carbs = updated.carbs,
                            fat = updated.fat,
                            source = updated.source
                        )
                    ),
                    reply = "Aggiornato ${updated.foodName} a ${updated.grams.roundToInt()}g (${updated.kcal.roundToInt()} kcal)."
                )
            )
        }

        return OfflineParseOutcome.Matched(
            LlmTrackerResponse(
                action = TrackerAction.DELETE,
                targetLogId = targetLog.id,
                items = emptyList(),
                reply = "Rimosso ${targetLog.foodName} (${targetLog.grams.roundToInt()}g) dai log di oggi."
            )
        )
    }

    private fun handleUpdate(
        normalized: String,
        foods: List<FoodItemEntity>,
        todayLogs: List<MealLogEntity>
    ): OfflineParseOutcome {
        if (todayLogs.isEmpty()) {
            return OfflineParseOutcome.Unmatched("Nessun log di oggi da correggere.")
        }

        // Gestione sostituzione offline es. "sostituisci olio con 2 mandarini" / "cambia olio con 150g pollo"
        val replaceMatch = Regex("^(?:sostituisci|cambia)\\s+(.+?)\\s+con\\s+(.+)$").matchEntire(normalized)
        if (replaceMatch != null) {
            val oldText = cleanFoodPhraseTokens(replaceMatch.groupValues[1].split(" "))
            val newSegment = replaceMatch.groupValues[2]
            val oldMatchedFood = MacroCalculator.findMatchingFood(oldText, foods)
            val targetLog = findMatchingLog(oldText, oldMatchedFood, todayLogs)
            val replacementItem = parseAddSegment(newSegment, foods)
            if (targetLog != null && replacementItem != null) {
                return OfflineParseOutcome.Matched(
                    LlmTrackerResponse(
                        action = TrackerAction.REPLACE,
                        targetLogId = targetLog.id,
                        items = listOf(replacementItem),
                        reply = "Sostituito ${targetLog.foodName} con ${replacementItem.name} (${replacementItem.grams.roundToInt()}g · ${replacementItem.kcal.roundToInt()} kcal)."
                    )
                )
            }
        }

        val (qty, unitType, foodText) = extractQuantityAndName(normalized)
        if (qty == null || qty <= 0.0) {
            return OfflineParseOutcome.Unmatched("Specifica la nuova quantità per aggiornare.")
        }
        val matchedFood = MacroCalculator.findMatchingFood(foodText, foods)
        val targetLog = findMatchingLog(foodText, matchedFood, todayLogs)
            ?: return OfflineParseOutcome.Unmatched("Non trovo \"$foodText\" nei log di oggi.")

        val newGrams = computeGrams(qty, unitType, matchedFood)
            ?: return OfflineParseOutcome.Unmatched("Quantità non valida.")

        val linkedForCalc = if (targetLog.foodItemId != null && matchedFood?.id == targetLog.foodItemId) {
            matchedFood
        } else if (targetLog.foodItemId == null) {
            null
        } else {
            matchedFood
        }

        val updated = MacroCalculator.recalculateForNewGrams(targetLog, linkedForCalc, newGrams)
        return OfflineParseOutcome.Matched(
            LlmTrackerResponse(
                action = TrackerAction.UPDATE,
                targetLogId = targetLog.id,
                items = listOf(
                    LlmFoodItem(
                        name = updated.foodName,
                        grams = updated.grams,
                        kcal = updated.kcal,
                        protein = updated.protein,
                        carbs = updated.carbs,
                        fat = updated.fat,
                        source = updated.source
                    )
                ),
                reply = "Corretto ${updated.foodName} a ${updated.grams.roundToInt()}g (${updated.kcal.roundToInt()} kcal)."
            )
        )
    }

    private fun parseAddSegment(segment: String, foods: List<FoodItemEntity>): LlmFoodItem? {
        val normalized = MacroCalculator.normalizeText(segment)
        if (normalized.isBlank()) return null

        val (qty, unitType, foodText) = extractQuantityAndName(normalized)
        val food = MacroCalculator.findMatchingFood(foodText, foods) ?: return null

        val grams = computeGrams(qty, unitType, food) ?: return null
        if (grams <= 0.0) return null

        val calc = MacroCalculator.calculateFromDatabase(food, grams)
        return LlmFoodItem(
            name = calc.resolvedName,
            grams = calc.grams,
            kcal = calc.kcal,
            protein = calc.protein,
            carbs = calc.carbs,
            fat = calc.fat,
            source = calc.source,
            dbFoodName = food.name
        )
    }

    private enum class UnitKind { GRAMS, KG, UNIT_OR_IMPLICIT, NONE }

    private fun extractQuantityAndName(normalized: String): Triple<Double?, UnitKind, String> {
        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return Triple(null, UnitKind.NONE, "")

        var quantity: Double? = null
        var unitKind = UnitKind.NONE
        val consumedIndices = mutableSetOf<Int>()

        // 1. Cerca pattern compatto es. "200g", "150gr", "0.5kg", "200ml"
        val compactRegex = Regex("^(\\d+(?:\\.\\d+)?)(g|gr|grammi|grammo|kg|ml|pz|pezzi|pezzo)$")
        for (i in tokens.indices) {
            val match = compactRegex.matchEntire(tokens[i])
            if (match != null) {
                quantity = match.groupValues[1].toDoubleOrNull()
                unitKind = when (match.groupValues[2]) {
                    "kg" -> UnitKind.KG
                    "pz", "pezzi", "pezzo" -> UnitKind.UNIT_OR_IMPLICIT
                    else -> UnitKind.GRAMS
                }
                consumedIndices.add(i)
                break
            }
        }

        // 2. Altrimenti cerca numero separato o numero in parole ("200 g", "2 mandarini", "1 vasetto yogurt greco")
        if (quantity == null) {
            for (i in tokens.indices) {
                val tok = tokens[i]
                val numVal = tok.toDoubleOrNull() ?: numberWords[tok]
                if (numVal != null) {
                    quantity = numVal
                    consumedIndices.add(i)
                    val next = tokens.getOrNull(i + 1)
                    when {
                        next in setOf("g", "gr", "grammi", "grammo", "ml") -> {
                            unitKind = UnitKind.GRAMS
                            consumedIndices.add(i + 1)
                        }
                        next == "kg" -> {
                            unitKind = UnitKind.KG
                            consumedIndices.add(i + 1)
                        }
                        next != null && next in portionUnitWords -> {
                            unitKind = UnitKind.UNIT_OR_IMPLICIT
                            // Consuma la parola unità (es. "vasetto", "cucchiaio", "noce") SOLO se
                            // dopo di essa segue un vero nome alimento (es. "1 vasetto yogurt greco", "1 noce di burro").
                            val remainingAfterUnit = tokens.subList(i + 2, tokens.size)
                                .filter { it !in leadingFillerWords }
                            if (remainingAfterUnit.isNotEmpty() || next in setOf("pz", "pezzi", "pezzo")) {
                                consumedIndices.add(i + 1)
                            }
                        }
                        else -> unitKind = UnitKind.UNIT_OR_IMPLICIT
                    }
                    break
                }
            }
        }

        val remainingTokens = tokens.filterIndexed { idx, _ -> idx !in consumedIndices }
        val cleanedPhrase = cleanFoodPhraseTokens(remainingTokens)
        return Triple(quantity, unitKind, cleanedPhrase)
    }

    /**
     * Rimuove parole riempitive solo in testa/coda (verbi, articoli, "di" iniziale dopo la quantità,
     * complementi di tempo come "a pranzo"), preservando intatte le preposizioni INTERNE
     * tra due sostantivi ("tonno CON olio", "burro D arachidi", "latte DI cocco", "pasta AL pesto").
     */
    private fun cleanFoodPhraseTokens(rawTokens: List<String>): String {
        if (rawTokens.isEmpty()) return ""
        val list = rawTokens.toMutableList()

        // Rimuovi parole riempitive iniziali (es. "ho mangiato di ...", "il ...", "era ...")
        while (list.isNotEmpty() && list.first() in leadingFillerWords) {
            list.removeAt(0)
        }

        // Rimuovi complementi di pasto/tempo finali (es. "... a pranzo", "... oggi")
        var strippedTail = true
        while (strippedTail && list.isNotEmpty()) {
            strippedTail = false
            for (phrase in trailingMealTimePhrases) {
                if (list.size > phrase.size && list.subList(list.size - phrase.size, list.size) == phrase) {
                    repeat(phrase.size) { list.removeAt(list.lastIndex) }
                    strippedTail = true
                    break
                }
            }
            if (!strippedTail && list.isNotEmpty() && list.last() in setOf("era", "erano", "a", "di", "da")) {
                list.removeAt(list.lastIndex)
                strippedTail = true
            }
        }

        return list.joinToString(" ").trim()
    }

    private fun computeGrams(
        qty: Double?,
        unitKind: UnitKind,
        food: FoodItemEntity?
    ): Double? {
        return when (unitKind) {
            UnitKind.GRAMS -> qty
            UnitKind.KG -> qty?.let { it * 1000.0 }
            UnitKind.UNIT_OR_IMPLICIT -> {
                if (qty == null) return null
                val unitW = food?.unitWeightGrams
                if (unitW != null && unitW > 0.0 && qty <= 25.0) {
                    qty * unitW
                } else {
                    // Se manca l'unità ma il numero è grande (es. "pollo 200"), interpreta come grammi
                    if (qty > 15.0) qty else null
                }
            }
            UnitKind.NONE -> food?.unitWeightGrams
        }
    }

    private fun findMatchingLog(
        foodText: String,
        matchedFood: FoodItemEntity?,
        todayLogs: List<MealLogEntity>
    ): MealLogEntity? {
        val reversed = todayLogs.asReversed()
        if (matchedFood != null) {
            reversed.firstOrNull { it.foodItemId == matchedFood.id }?.let { return it }
        }
        val normQuery = MacroCalculator.normalizeText(foodText)
        if (normQuery.isBlank()) return reversed.firstOrNull()
        val variants = MacroCalculator.italianVariants(normQuery)
        return reversed.firstOrNull { log ->
            val logNorm = MacroCalculator.normalizeText(log.foodName)
            variants.any { v -> logNorm == v || logNorm.startsWith("$v ") || v.startsWith("$logNorm ") }
        }
    }

    private fun removeVerbs(normalized: String, verbs: List<String>): String {
        var text = normalized
        verbs.forEach { v ->
            text = text.replace(Regex("\\b$v\\b"), " ")
        }
        return text.replace(Regex("\\s+"), " ").trim()
    }
}
