package com.yifeng.tangerines.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

object FoodSource {
    const val DATABASE = "database"
    const val ESTIMATED = "estimated"
}

object SyncStatus {
    const val PENDING = "PENDING"
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"
}

object ChatRole {
    const val USER = "USER"
    const val ASSISTANT = "ASSISTANT"
}

@Entity(
    tableName = "food_items",
    indices = [Index(value = ["name"])]
)
data class FoodItemEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val aliases: String = "",
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val unitWeightGrams: Double? = null,
    val unitLabel: String? = null,
    val usageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meal_logs",
    indices = [
        Index(value = ["dateIso"]),
        Index(value = ["chatMessageId"]),
        Index(value = ["syncStatus"])
    ]
)
data class MealLogEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String,
    val timestamp: Long = System.currentTimeMillis(),
    val foodName: String,
    val foodItemId: String? = null,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val source: String = FoodSource.ESTIMATED,
    val chatMessageId: String? = null,
    val syncStatus: String = SyncStatus.PENDING,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    indices = [Index(value = ["dateIso"])]
)
data class ChatMessageEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String,
    val timestamp: Long = System.currentTimeMillis(),
    val role: String,
    val text: String,
    val actionType: String? = null,
    val imagePath: String? = null,
    val proposedFoodJson: String? = null,
    val proposedFoodSaved: Boolean = false
)

@Entity(
    tableName = "weight_entries",
    indices = [Index(value = ["syncStatus"])]
)
data class WeightEntryEntity(
    @PrimaryKey
    val dateIso: String,
    val weightKg: Double,
    val note: String = "",
    val syncStatus: String = SyncStatus.PENDING,
    val updatedAt: Long = System.currentTimeMillis()
)
