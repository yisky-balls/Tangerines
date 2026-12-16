package com.yifeng.tangerines.domain

import com.yifeng.tangerines.data.local.WeightEntryEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.round

data class WeightChartPoint(
    val dateIso: String,
    val weightKg: Double,
    val sevenDayAvgKg: Double,
    val deltaPrevKg: Double?,
    val note: String
)

data class WeightSummary(
    val latestKg: Double? = null,
    val latestDateIso: String? = null,
    val sevenDayAvgKg: Double? = null,
    val deltaFromStartKg: Double? = null,
    val deltaLast7DaysKg: Double? = null,
    val entryCount: Int = 0,
    val points: List<WeightChartPoint> = emptyList()
)

object WeightAnalytics {

    private val isoFmt = DateTimeFormatter.ISO_LOCAL_DATE

    fun round2(value: Double): Double = round(value * 100.0) / 100.0

    fun computeSummary(entriesAsc: List<WeightEntryEntity>): WeightSummary {
        if (entriesAsc.isEmpty()) return WeightSummary()
        val parsed = entriesAsc.mapNotNull { entry ->
            val date = runCatching { LocalDate.parse(entry.dateIso, isoFmt) }.getOrNull()
                ?: return@mapNotNull null
            entry to date
        }.sortedBy { it.second }

        if (parsed.isEmpty()) return WeightSummary()

        val points = parsed.mapIndexed { idx, (entry, date) ->
            val windowStart = date.minusDays(6)
            val windowValues = parsed
                .filter { (_, d) -> !d.isBefore(windowStart) && !d.isAfter(date) }
                .map { (e, _) -> e.weightKg }
            val avg7 = round2(windowValues.average())
            val prevDelta = if (idx > 0) round2(entry.weightKg - parsed[idx - 1].first.weightKg) else null

            WeightChartPoint(
                dateIso = entry.dateIso,
                weightKg = round2(entry.weightKg),
                sevenDayAvgKg = avg7,
                deltaPrevKg = prevDelta,
                note = entry.note
            )
        }

        val first = points.first()
        val latest = points.last()
        val latestDate = parsed.last().second
        val ref7Date = latestDate.minusDays(7)
        val ref7Point = parsed.lastOrNull { (_, d) -> !d.isAfter(ref7Date) }?.first

        return WeightSummary(
            latestKg = latest.weightKg,
            latestDateIso = latest.dateIso,
            sevenDayAvgKg = latest.sevenDayAvgKg,
            deltaFromStartKg = round2(latest.weightKg - first.weightKg),
            deltaLast7DaysKg = ref7Point?.let { round2(latest.weightKg - it.weightKg) },
            entryCount = points.size,
            points = points
        )
    }
}

/**
 * Riconosce input rapidi di peso corporeo in chat o da dettatura vocale sul widget
 * sia con parola chiave prima del numero ("peso 62.8", "oggi peso 63,05 kg", "mi sono pesato 62.9")
 * sia con parola chiave dopo il numero ("64,4 peso", "64,4 di peso", "64,4 kg peso", "62,8 kg"),
 * evitando qualsiasi falso positivo con alimenti (range umano 30..250 kg e nessun alimento aggiunto).
 */
object WeightInputParser {

    private const val TIME_PREFIX = "(?:(?:oggi|stamattina|stasera|adesso|ora)\\s+)?"
    private const val NUM_GROUP = "(\\d{2,3}(?:[.,]\\d{1,2})?)"
    private const val OPT_UNIT = "(?:\\s*(?:kg|chili|chilo))?"

    // Es: "peso 64,4", "peso: 64.4 kg", "oggi peso corporeo 64,4", "stamattina mi sono pesato 64,4", "bilancia 64,4"
    private val prefixKeywordWeightRegex = Regex(
        pattern = "^$TIME_PREFIX(?:mi\\s+sono\\s+pesat[oa]|peso(?:\\s+corporeo)?(?:\\s+di|\\s+oggi|\\s+stamattina)?|pesata|sulla\\s+bilancia|bilancia)\\s*[:=]?\\s*(?:a\\s+|era\\s+|sono\\s+)?$NUM_GROUP$OPT_UNIT\\s*$",
        option = RegexOption.IGNORE_CASE
    )

    // Es: "64,4 peso", "64,4 di peso", "64,4 kg di peso", "oggi 64,4 peso", "64,4 sulla bilancia"
    private val suffixKeywordWeightRegex = Regex(
        pattern = "^$TIME_PREFIX$NUM_GROUP$OPT_UNIT\\s+(?:di\\s+)?(?:peso(?:\\s+corporeo)?|pesata|sulla\\s+bilancia|bilancia)\\s*$",
        option = RegexOption.IGNORE_CASE
    )

    // Es: "64,4 kg", "oggi 64,4 kg", "stamattina 64.4 chili"
    private val bareKgRegex = Regex(
        pattern = "^$TIME_PREFIX$NUM_GROUP\\s*(?:kg|chili|chilo)\\s*$",
        option = RegexOption.IGNORE_CASE
    )

    fun parseWeightKg(rawInput: String): Double? {
        val cleaned = rawInput.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return null

        val match = prefixKeywordWeightRegex.matchEntire(cleaned)
            ?: suffixKeywordWeightRegex.matchEntire(cleaned)
            ?: bareKgRegex.matchEntire(cleaned)
            ?: return null

        val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        return if (value in 30.0..250.0) WeightAnalytics.round2(value) else null
    }
}
