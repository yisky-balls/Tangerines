package com.yifeng.tangerines.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val TangerinesJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
    explicitNulls = false
    coerceInputValues = true
}

object TrackerAction {
    const val ADD = "ADD"
    const val UPDATE = "UPDATE"
    const val REPLACE = "REPLACE"
    const val DELETE = "DELETE"
    const val PROPOSE_DB_ITEM = "PROPOSE_DB_ITEM"
    const val LOG_WEIGHT = "LOG_WEIGHT"
    const val SAVE_NOTE = "SAVE_NOTE"
    const val NO_OP = "NO_OP"
}

@Serializable
data class LlmPersonalNote(
    val title: String = "",
    val body: String = "",
    val category: String = "Appunto",
    val tags: List<String> = emptyList()
)

@Serializable
data class LlmTrackerResponse(
    val action: String,
    @SerialName("target_log_id")
    val targetLogId: String? = null,
    val items: List<LlmFoodItem> = emptyList(),
    @SerialName("weight_kg")
    val weightKg: Double? = null,
    val transcript: String? = null,
    val note: LlmPersonalNote? = null,
    val reply: String = "",
    @SerialName("proposed_db_item")
    val proposedDbItem: LlmProposedDbItem? = null
)

@Serializable
data class LlmFoodItem(
    val name: String,
    val grams: Double = 0.0,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val source: String = "estimated",
    @SerialName("db_food_name")
    val dbFoodName: String? = null
)

@Serializable
data class LlmProposedDbItem(
    val name: String,
    val aliases: String = "",
    @SerialName("kcal_per_100g")
    val kcalPer100g: Double = 0.0,
    @SerialName("protein_per_100g")
    val proteinPer100g: Double = 0.0,
    @SerialName("carbs_per_100g")
    val carbsPer100g: Double = 0.0,
    @SerialName("fat_per_100g")
    val fatPer100g: Double = 0.0,
    @SerialName("unit_weight_grams")
    val unitWeightGrams: Double? = null,
    @SerialName("unit_label")
    val unitLabel: String? = null
)
