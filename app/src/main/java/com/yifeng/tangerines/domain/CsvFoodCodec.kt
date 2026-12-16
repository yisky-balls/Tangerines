package com.yifeng.tangerines.domain

import com.yifeng.tangerines.data.local.FoodItemEntity
import java.util.Locale

object CsvFoodCodec {

    private const val HEADER =
        "name,aliases,kcal_per_100g,protein_per_100g,carbs_per_100g,fat_per_100g,unit_weight_grams,unit_label"

    fun exportToCsv(items: List<FoodItemEntity>): String {
        val sb = StringBuilder()
        sb.appendLine(HEADER)
        items.forEach { item ->
            val fields = listOf(
                escapeCsv(item.name),
                escapeCsv(item.aliases),
                formatNum(item.kcalPer100g),
                formatNum(item.proteinPer100g),
                formatNum(item.carbsPer100g),
                formatNum(item.fatPer100g),
                item.unitWeightGrams?.let(::formatNum).orEmpty(),
                escapeCsv(item.unitLabel.orEmpty())
            )
            sb.appendLine(fields.joinToString(","))
        }
        return sb.toString()
    }

    fun importFromCsv(rawCsv: String): List<FoodItemEntity> {
        val cleaned = rawCsv.removePrefix("\uFEFF")
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        val firstLine = lines.first()
        val delimiter = if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','
        val firstCells = parseCsvLine(firstLine, delimiter).map { it.lowercase(Locale.ROOT).trim() }

        val hasHeader = firstCells.any {
            it.contains("name") || it.contains("nome") || it.contains("kcal")
        }

        val dataLines = if (hasHeader) lines.drop(1) else lines
        val colMap = if (hasHeader) detectColumns(firstCells) else defaultColumnMap()

        return dataLines.mapNotNull { line ->
            val cells = parseCsvLine(line, delimiter)
            val name = cells.getOrNull(colMap.name)?.trim().orEmpty()
            if (name.isBlank()) return@mapNotNull null

            val kcal = parseDouble(cells.getOrNull(colMap.kcal), delimiter == ';') ?: return@mapNotNull null
            val protein = parseDouble(cells.getOrNull(colMap.protein), delimiter == ';') ?: 0.0
            val carbs = parseDouble(cells.getOrNull(colMap.carbs), delimiter == ';') ?: 0.0
            val fat = parseDouble(cells.getOrNull(colMap.fat), delimiter == ';') ?: 0.0
            val aliases = colMap.aliases?.let { cells.getOrNull(it)?.trim() }.orEmpty()
            val unitWeight = colMap.unitWeight?.let {
                parseDouble(cells.getOrNull(it), delimiter == ';')?.takeIf { w -> w > 0.0 }
            }
            val unitLabel = colMap.unitLabel?.let { cells.getOrNull(it)?.trim()?.takeIf(String::isNotBlank) }

            FoodItemEntity(
                name = name,
                aliases = aliases,
                kcalPer100g = kcal.coerceAtLeast(0.0),
                proteinPer100g = protein.coerceAtLeast(0.0),
                carbsPer100g = carbs.coerceAtLeast(0.0),
                fatPer100g = fat.coerceAtLeast(0.0),
                unitWeightGrams = unitWeight,
                unitLabel = unitLabel
            )
        }
    }

    private data class ColumnMap(
        val name: Int,
        val aliases: Int?,
        val kcal: Int,
        val protein: Int,
        val carbs: Int,
        val fat: Int,
        val unitWeight: Int?,
        val unitLabel: Int?
    )

    private fun defaultColumnMap() = ColumnMap(
        name = 0,
        aliases = 1,
        kcal = 2,
        protein = 3,
        carbs = 4,
        fat = 5,
        unitWeight = 6,
        unitLabel = 7
    )

    private fun detectColumns(headers: List<String>): ColumnMap {
        fun find(vararg keys: String): Int? {
            val exact = headers.indexOfFirst { h -> keys.any { k -> h == k } }
            if (exact >= 0) return exact
            return headers.indexOfFirst { h -> keys.any { k -> h.contains(k) } }.takeIf { it >= 0 }
        }

        return ColumnMap(
            name = find("name", "nome", "alimento", "food") ?: 0,
            aliases = find("alias", "sinonim"),
            kcal = find("kcal", "calor") ?: 2,
            protein = find("protein", "prot") ?: 3,
            carbs = find("carb", "cho") ?: 4,
            fat = find("fat", "grass", "lipid") ?: 5,
            unitWeight = find("unit_weight", "peso_unita", "grammi_pezzo", "weight"),
            unitLabel = find("unit_label", "unita", "pezzo", "label")
        )
    }

    internal fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private fun parseDouble(raw: String?, allowCommaDecimal: Boolean): Double? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val normalized = if (allowCommaDecimal) trimmed.replace(',', '.') else trimmed
        return normalized.toDoubleOrNull()
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun formatNum(value: Double): String {
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.US, "%.1f", rounded)
    }
}
