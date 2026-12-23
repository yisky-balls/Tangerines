package com.yifeng.tangerines.domain.model

import com.yifeng.tangerines.data.local.ChatMessageEntity
import com.yifeng.tangerines.data.local.DailyTotalsRow
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.PersonalNoteEntity
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class DailyTotals(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val itemCount: Int = 0
) {
    val kcalInt: Int get() = kcal.roundToInt()
    val proteinInt: Int get() = protein.roundToInt()
    val carbsInt: Int get() = carbs.roundToInt()
    val fatInt: Int get() = fat.roundToInt()

    companion object {
        fun fromRow(row: DailyTotalsRow?): DailyTotals {
            if (row == null) return DailyTotals()
            return DailyTotals(
                kcal = row.kcal ?: 0.0,
                protein = row.protein ?: 0.0,
                carbs = row.carbs ?: 0.0,
                fat = row.fat ?: 0.0,
                itemCount = row.itemCount
            )
        }
    }
}

@Serializable
data class ProposedFoodItem(
    val name: String,
    val aliases: String = "",
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val unitWeightGrams: Double? = null,
    val unitLabel: String? = null
)

data class ChatEntryUi(
    val message: ChatMessageEntity,
    val items: List<MealLogEntity> = emptyList(),
    val notes: List<PersonalNoteEntity> = emptyList(),
    val proposedFood: ProposedFoodItem? = null
) {
    val mealKcal: Double get() = items.sumOf { it.kcal }
    val mealProtein: Double get() = items.sumOf { it.protein }
    val mealCarbs: Double get() = items.sumOf { it.carbs }
    val mealFat: Double get() = items.sumOf { it.fat }
}

object DateUtils {
    private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val italianDayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEE d MMM", Locale.ITALIAN)
    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.ITALIAN)

    fun todayIso(): String = LocalDate.now().format(isoFormatter)

    fun shiftDate(dateIso: String, days: Long): String {
        val date = runCatching { LocalDate.parse(dateIso, isoFormatter) }.getOrDefault(LocalDate.now())
        return date.plusDays(days).format(isoFormatter)
    }

    fun isToday(dateIso: String): Boolean = dateIso == todayIso()

    fun formatDateLabel(dateIso: String): String {
        val today = LocalDate.now()
        val date = runCatching { LocalDate.parse(dateIso, isoFormatter) }.getOrDefault(today)
        return when (date) {
            today -> "Oggi"
            today.minusDays(1) -> "Ieri"
            today.plusDays(1) -> "Domani"
            else -> date.format(italianDayFormatter).replaceFirstChar { it.uppercase(Locale.ITALIAN) }
        }
    }

    fun formatTime(timestampMillis: Long): String {
        return Instant.ofEpochMilli(timestampMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(timeFormatter)
    }
}
