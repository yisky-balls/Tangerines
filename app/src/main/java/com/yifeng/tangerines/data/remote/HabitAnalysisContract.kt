package com.yifeng.tangerines.data.remote

import com.yifeng.tangerines.data.local.HabitReportEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LlmMacroInsight(
    val area: String = "",
    val status: String = "GOOD", // GOOD | WATCH | LOW
    val detail: String = ""
)

@Serializable
data class LlmHabitImprovement(
    val title: String = "",
    val action: String = "",
    val priority: String = "MEDIUM" // HIGH | MEDIUM | LOW
)

@Serializable
data class LlmMicronutrientSignal(
    val nutrient: String = "",
    val status: String = "WATCH", // GOOD | WATCH | LOW
    val reason: String = "",
    @SerialName("food_suggestion")
    val foodSuggestion: String = ""
)

@Serializable
data class LlmSecondaryInsight(
    val title: String = "",
    val detail: String = "",
    val tag: String = "Pattern"
)

@Serializable
data class LlmMemoryUpsert(
    val id: String? = null,
    val category: String = "Pattern",
    val fact: String = "",
    val confidence: String = "MEDIUM" // HIGH | MEDIUM
)

@Serializable
data class LlmHabitAnalysisResponse(
    @SerialName("habit_score")
    val habitScore: Int = 70,
    val headline: String = "",
    val summary: String = "",
    @SerialName("macro_insights")
    val macroInsights: List<LlmMacroInsight> = emptyList(),
    val improvements: List<LlmHabitImprovement> = emptyList(),
    val micronutrients: List<LlmMicronutrientSignal> = emptyList(),
    @SerialName("secondary_insights")
    val secondaryInsights: List<LlmSecondaryInsight> = emptyList(),
    @SerialName("memory_upserts")
    val memoryUpserts: List<LlmMemoryUpsert> = emptyList(),
    @SerialName("memory_prune_ids")
    val memoryPruneIds: List<String> = emptyList()
)

data class HabitReportUi(
    val dateIso: String,
    val generatedAt: Long,
    val modelUsed: String,
    val analyzedDaysCount: Int,
    val habitScore: Int,
    val headline: String,
    val summary: String,
    val macroInsights: List<LlmMacroInsight>,
    val improvements: List<LlmHabitImprovement>,
    val micronutrients: List<LlmMicronutrientSignal>,
    val secondaryInsights: List<LlmSecondaryInsight>
) {
    companion object {
        fun fromEntity(entity: HabitReportEntity): HabitReportUi {
            return HabitReportUi(
                dateIso = entity.dateIso,
                generatedAt = entity.generatedAt,
                modelUsed = entity.modelUsed,
                analyzedDaysCount = entity.analyzedDaysCount,
                habitScore = entity.habitScore.coerceIn(0, 100),
                headline = entity.headline,
                summary = entity.summary,
                macroInsights = runCatching {
                    TangerinesJson.decodeFromString<List<LlmMacroInsight>>(entity.macroDeepDiveJson)
                }.getOrDefault(emptyList()),
                improvements = runCatching {
                    TangerinesJson.decodeFromString<List<LlmHabitImprovement>>(entity.improvementsJson)
                }.getOrDefault(emptyList()),
                micronutrients = runCatching {
                    TangerinesJson.decodeFromString<List<LlmMicronutrientSignal>>(entity.micronutrientsJson)
                }.getOrDefault(emptyList()),
                secondaryInsights = runCatching {
                    TangerinesJson.decodeFromString<List<LlmSecondaryInsight>>(entity.secondaryInsightsJson)
                }.getOrDefault(emptyList())
            )
        }
    }
}
