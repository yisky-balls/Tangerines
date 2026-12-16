package com.yifeng.tangerines.domain

import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.FoodSource
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.SyncStatus
import com.yifeng.tangerines.data.remote.LlmFoodItem
import java.text.Normalizer
import java.util.Locale
import kotlin.math.round

data class CalculatedMacros(
    val resolvedName: String,
    val foodItemId: String?,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val source: String
)

object MacroCalculator {

    private val leadingArticles = setOf(
        "il", "lo", "la", "i", "gli", "le", "l",
        "un", "uno", "una",
        "del", "dello", "della", "dei", "degli", "delle"
    )

    private val benignCutPrefixes = listOf(
        listOf("petto", "di"),
        listOf("filetto", "di"),
        listOf("fesa", "di"),
        listOf("trancio", "di")
    )

    /**
     * Aggettivi descrittivi o di cottura a secco che non trasformano l'identità
     * dell'alimento né ne stravolgono l'idratazione (niente "cotto"/"crudo" cieco su cereali,
     * e nessuna preposizione di ingrediente secondario come "con", "sott", "di arachidi").
     */
    private val benignTrailingDescriptors = setOf(
        "fresco", "fresca", "freschi", "fresche",
        "naturale", "al", "alla", "ai", "alle",
        "piastra", "grigliato", "grigliata", "grigliati", "grigliate",
        "vapore", "forno", "arrostito", "arrostita",
        "lesso", "lessa", "bollito", "bollita",
        "magro", "magra", "scremato", "intero", "intera", "interi", "intere",
        "medio", "media", "medi", "medie", "grande", "grandi", "piccolo", "piccola"
    )

    /**
     * Preposizioni/modificatori che introducono un ingrediente diverso o derivato
     * (es. "tonno CON olio", "tonno SOTT'olio", "burro D'arachidi", "latte DI cocco", "yogurt ALLA fragola").
     */
    private val disqualifyingModifierTokens = setOf(
        "con", "col", "coi", "sott", "sotto", "senza",
        "di", "d", "in", "ripieno", "ripiena", "gusto", "sapore"
    )

    fun round1(value: Double): Double = round(value * 10.0) / 10.0

    fun calculateFromDatabase(food: FoodItemEntity, grams: Double): CalculatedMacros {
        val safeGrams = grams.coerceAtLeast(0.0)
        val factor = safeGrams / 100.0
        return CalculatedMacros(
            resolvedName = food.name,
            foodItemId = food.id,
            grams = round1(safeGrams),
            kcal = round1(food.kcalPer100g * factor),
            protein = round1(food.proteinPer100g * factor),
            carbs = round1(food.carbsPer100g * factor),
            fat = round1(food.fatPer100g * factor),
            source = FoodSource.DATABASE
        )
    }

    /**
     * Logica ibrida deterministica sicura:
     * - Se Gemini indica esplicitamente `source="database"` (o `dbFoodName`), cerca una corrispondenza
     *   ancorata al sostantivo principale (head-noun) nel FoodDatabase, rifiutando falsi positivi
     *   su condimenti/modificatori (es. "tonno con olio" NON diventa mai "Olio EVO").
     * - Se Gemini indica `source="estimated"`, promuove a DATABASE SOLO se l'intero nome coincide
     *   esattamente con un nome/alias del FoodDatabase (es. "pollo" -> "Petto di pollo").
     */
    fun resolveHybridItem(
        item: LlmFoodItem,
        foodDatabase: List<FoodItemEntity>
    ): CalculatedMacros {
        val safeGrams = item.grams.coerceAtLeast(0.0)
        val explicitDbQuery = item.dbFoodName?.trim()?.takeIf { it.isNotBlank() }
        val isMarkedDatabase = item.source.equals(FoodSource.DATABASE, ignoreCase = true) || explicitDbQuery != null

        val matched = if (safeGrams > 0.0) {
            if (isMarkedDatabase) {
                // Verifica comunque che il nome dell'alimento sia coerente col DB e non un match sul condimento
                val byExplicit = explicitDbQuery?.let { dbName ->
                    val candidateFood = findMatchingFood(dbName, foodDatabase, allowHeadAdjectives = false)
                    // Accetta dbFoodName solo se condivide il sostantivo principale con item.name o coincide
                    if (candidateFood != null && sharesPrimaryIdentity(item.name, candidateFood)) {
                        candidateFood
                    } else {
                        null
                    }
                }
                byExplicit ?: findMatchingFood(item.name, foodDatabase, allowHeadAdjectives = true)
            } else {
                findMatchingFood(item.name, foodDatabase, allowHeadAdjectives = false)
            }
        } else {
            null
        }

        if (matched != null && safeGrams > 0.0) {
            return calculateFromDatabase(matched, safeGrams)
        }
        return CalculatedMacros(
            resolvedName = item.name.trim(),
            foodItemId = null,
            grams = round1(safeGrams),
            kcal = round1(item.kcal.coerceAtLeast(0.0)),
            protein = round1(item.protein.coerceAtLeast(0.0)),
            carbs = round1(item.carbs.coerceAtLeast(0.0)),
            fat = round1(item.fat.coerceAtLeast(0.0)),
            source = FoodSource.ESTIMATED
        )
    }

    fun recalculateForNewGrams(
        existing: MealLogEntity,
        linkedFood: FoodItemEntity?,
        newGrams: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): MealLogEntity {
        val safeGrams = newGrams.coerceAtLeast(1.0)
        return if (linkedFood != null) {
            val calc = calculateFromDatabase(linkedFood, safeGrams)
            existing.copy(
                foodName = calc.resolvedName,
                foodItemId = linkedFood.id,
                grams = calc.grams,
                kcal = calc.kcal,
                protein = calc.protein,
                carbs = calc.carbs,
                fat = calc.fat,
                source = FoodSource.DATABASE,
                syncStatus = SyncStatus.PENDING,
                updatedAt = nowMillis
            )
        } else {
            val ratio = if (existing.grams > 0.0) safeGrams / existing.grams else 1.0
            existing.copy(
                grams = round1(safeGrams),
                kcal = round1(existing.kcal * ratio),
                protein = round1(existing.protein * ratio),
                carbs = round1(existing.carbs * ratio),
                fat = round1(existing.fat * ratio),
                syncStatus = SyncStatus.PENDING,
                updatedAt = nowMillis
            )
        }
    }

    fun findMatchingFood(
        query: String,
        foods: List<FoodItemEntity>,
        allowHeadAdjectives: Boolean = true
    ): FoodItemEntity? {
        val rawNorm = normalizeText(query)
        if (rawNorm.isBlank()) return null

        val queryTokens = stripLeadingArticles(rawNorm.split(" ").filter { it.isNotBlank() })
        if (queryTokens.isEmpty()) return null

        val queryForms = buildQueryPhraseForms(queryTokens)

        // 1. Tier 1: Match esatto su nome o alias (mai su unitLabel!), con varianti singolare/plurale
        var bestExact: Pair<FoodItemEntity, Int>? = null
        for (food in foods) {
            val candidates = foodCandidates(food)
            val normFoodName = collapseOptionalParticles(normalizeText(food.name))
            for (cand in candidates) {
                val collapsedCand = collapseOptionalParticles(cand)
                val isExact = queryForms.any { qf ->
                    qf == cand || collapseOptionalParticles(qf) == collapsedCand ||
                        tokensMatchWithVariants(qf.split(" "), cand.split(" ")) ||
                        tokensMatchWithVariants(
                            collapseOptionalParticles(qf).split(" "),
                            collapsedCand.split(" ")
                        )
                }
                if (isExact) {
                    val bonus = if (collapsedCand == normFoodName) 20 else 0
                    val score = collapsedCand.length * 10 + bonus + food.usageCount.coerceAtMost(9)
                    if (bestExact == null || score > bestExact.second) {
                        bestExact = food to score
                    }
                }
            }
        }
        if (bestExact != null) return bestExact.first
        if (!allowHeadAdjectives) return null

        // 2. Tier 2: Match ancorato al sostantivo iniziale (head-noun) + soli aggettivi benigni in coda.
        // Impedisce categoricamente che "tonno con olio" / "tonno sott'olio" matchi "Olio EVO"
        // o che "burro d'arachidi" / "latte di cocco" matchi "Burro" / "Latte PS".
        var bestHeadMatch: Pair<FoodItemEntity, Int>? = null
        val effectiveTokenLists = buildList {
            add(queryTokens)
            for (prefix in benignCutPrefixes) {
                if (queryTokens.size > prefix.size && queryTokens.subList(0, prefix.size) == prefix) {
                    add(queryTokens.subList(prefix.size, queryTokens.size))
                }
            }
        }

        for (food in foods) {
            val candidates = foodCandidates(food)
            val normFoodName = normalizeText(food.name)
            for (cand in candidates) {
                if (cand.length < 3) continue
                val candTokens = cand.split(" ").filter { it.isNotBlank() }
                if (candTokens.isEmpty()) continue

                for (qTokens in effectiveTokenLists) {
                    val consumedLen = matchHeadPrefixLength(qTokens, candTokens) ?: continue
                    val tailTokens = qTokens.subList(consumedLen, qTokens.size)
                    if (tailTokens.isEmpty() || isSafeDescriptorTail(tailTokens)) {
                        val score = candTokens.size * 100 + cand.length * 10 +
                            (if (cand == normFoodName) 15 else 0)
                        if (bestHeadMatch == null || score > bestHeadMatch.second) {
                            bestHeadMatch = food to score
                        }
                    }
                }
            }
        }
        return bestHeadMatch?.first
    }

    private fun sharesPrimaryIdentity(itemName: String, food: FoodItemEntity): Boolean {
        val matched = findMatchingFood(itemName, listOf(food), allowHeadAdjectives = true)
        if (matched != null) return true
        val qTokens = stripLeadingArticles(normalizeText(itemName).split(" ").filter { it.isNotBlank() })
        val headToken = qTokens.firstOrNull() ?: return false
        val headVariants = italianVariants(headToken)
        return foodCandidates(food).any { cand ->
            val firstCandTok = cand.split(" ").firstOrNull().orEmpty()
            firstCandTok in headVariants
        }
    }

    private fun matchHeadPrefixLength(queryTokens: List<String>, candTokens: List<String>): Int? {
        var qi = 0
        var ci = 0
        while (ci < candTokens.size) {
            if (qi >= queryTokens.size) return null
            val qTok = queryTokens[qi]
            val cTok = candTokens[ci]
            if (qTok in italianVariants(cTok) || cTok in italianVariants(qTok)) {
                qi++
                ci++
            } else if ((qTok == "di" || qTok == "d") && ci > 0) {
                // Gestisce es. query "olio d oliva" contro alias "olio oliva"
                qi++
            } else if ((cTok == "di" || cTok == "d") && ci > 0) {
                ci++
            } else {
                return null
            }
        }
        return qi
    }

    private fun isSafeDescriptorTail(tailTokens: List<String>): Boolean {
        if (tailTokens.any { it in disqualifyingModifierTokens }) return false
        return tailTokens.all { it in benignTrailingDescriptors }
    }

    private fun stripLeadingArticles(tokens: List<String>): List<String> {
        var idx = 0
        while (idx < tokens.size && tokens[idx] in leadingArticles) {
            idx++
        }
        return tokens.subList(idx, tokens.size)
    }

    private fun buildQueryPhraseForms(queryTokens: List<String>): Set<String> {
        val out = LinkedHashSet<String>()
        val base = queryTokens.joinToString(" ")
        out.addAll(italianVariants(base))
        for (prefix in benignCutPrefixes) {
            if (queryTokens.size > prefix.size && queryTokens.subList(0, prefix.size) == prefix) {
                val stripped = queryTokens.subList(prefix.size, queryTokens.size).joinToString(" ")
                out.addAll(italianVariants(stripped))
            }
        }
        return out
    }

    private fun collapseOptionalParticles(phrase: String): String {
        val particles = setOf("di", "d", "del", "dello", "della", "dei", "degli", "delle")
        val toks = phrase.split(" ").filter { it.isNotBlank() }
        if (toks.size <= 1) return phrase
        return buildList {
            toks.forEachIndexed { idx, tok ->
                if (idx == 0 || tok !in particles) add(tok)
            }
        }.joinToString(" ")
    }

    private fun tokensMatchWithVariants(a: List<String>, b: List<String>): Boolean {
        if (a.size != b.size || a.isEmpty()) return false
        return a.indices.all { i ->
            a[i] == b[i] || a[i] in italianVariants(b[i]) || b[i] in italianVariants(a[i])
        }
    }

    internal fun normalizeText(raw: String): String {
        val withDecimals = raw.replace(Regex("(\\d),(\\d)"), "$1.$2")
        val decomposed = Normalizer.normalize(withDecimals.lowercase(Locale.ITALIAN), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9.%\\s]"), " ")
            .replace(Regex("(?<!\\d)\\.(?!\\d)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Genera i candidati testuali SOLO da `name` e `aliases` (MAI da `unitLabel`,
     * che rappresenta l'unità di misura come "cucchiaio", "vasetto", "bicchiere", "noce").
     */
    internal fun foodCandidates(food: FoodItemEntity): Set<String> {
        val rawTerms = buildList {
            add(food.name)
            food.aliases.split(",", ";", "|").forEach { if (it.isNotBlank()) add(it) }
        }
        val out = LinkedHashSet<String>()
        rawTerms.forEach { term ->
            val norm = normalizeText(term)
            if (norm.isNotBlank()) {
                out.addAll(italianVariants(norm))
            }
        }
        return out
    }

    internal fun italianVariants(term: String): Set<String> {
        val variants = LinkedHashSet<String>()
        variants.add(term)
        val irregulars = mapOf(
            "uova" to "uovo",
            "uovo" to "uova",
            "cucchiai" to "cucchiaio",
            "cucchiaio" to "cucchiai",
            "mandarini" to "mandarino",
            "mandarino" to "mandarini",
            "vasetti" to "vasetto",
            "vasetto" to "vasetti",
            "fette" to "fetta",
            "fetta" to "fette",
            "banane" to "banana",
            "banana" to "banane",
            "noci" to "noce",
            "noce" to "noci",
            "mele" to "mela",
            "mela" to "mele"
        )
        irregulars[term]?.let { variants.add(it) }

        if (term.length > 3 && !term.contains(' ')) {
            when {
                term.endsWith("i") -> {
                    variants.add(term.dropLast(1) + "o")
                    variants.add(term.dropLast(1) + "e")
                }
                term.endsWith("e") -> {
                    variants.add(term.dropLast(1) + "a")
                    variants.add(term.dropLast(1) + "i")
                }
                term.endsWith("o") -> variants.add(term.dropLast(1) + "i")
                term.endsWith("a") -> variants.add(term.dropLast(1) + "e")
            }
        }
        return variants
    }
}
