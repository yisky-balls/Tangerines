package com.yifeng.tangerines.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class DailyTotalsRow(
    val kcal: Double?,
    val protein: Double?,
    val carbs: Double?,
    val fat: Double?,
    val itemCount: Int
)

data class DailySummaryPointRow(
    val dateIso: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val itemCount: Int
)

data class FoodPeriodAggregateRow(
    val foodName: String,
    val totalKcal: Double,
    val totalProtein: Double,
    val totalGrams: Double,
    val occurrences: Int
)

@Dao
interface FoodItemDao {
    @Query("SELECT * FROM food_items ORDER BY usageCount DESC, name ASC")
    fun observeAll(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items ORDER BY usageCount DESC, name ASC")
    suspend fun getAll(): List<FoodItemEntity>

    @Query("SELECT * FROM food_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FoodItemEntity?

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FoodItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<FoodItemEntity>)

    @Query("DELETE FROM food_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE food_items SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun incrementUsage(id: String)
}

@Dao
interface MealLogDao {
    @Query("SELECT * FROM meal_logs WHERE dateIso = :dateIso AND isDeleted = 0 ORDER BY timestamp ASC")
    fun observeActiveForDate(dateIso: String): Flow<List<MealLogEntity>>

    @Query("SELECT * FROM meal_logs WHERE dateIso = :dateIso AND isDeleted = 0 ORDER BY timestamp ASC")
    suspend fun getActiveForDate(dateIso: String): List<MealLogEntity>

    @Query(
        """
        SELECT SUM(kcal) AS kcal,
               SUM(protein) AS protein,
               SUM(carbs) AS carbs,
               SUM(fat) AS fat,
               COUNT(*) AS itemCount
        FROM meal_logs
        WHERE dateIso = :dateIso AND isDeleted = 0
        """
    )
    fun observeTotalsForDate(dateIso: String): Flow<DailyTotalsRow>

    @Query(
        """
        SELECT SUM(kcal) AS kcal,
               SUM(protein) AS protein,
               SUM(carbs) AS carbs,
               SUM(fat) AS fat,
               COUNT(*) AS itemCount
        FROM meal_logs
        WHERE dateIso = :dateIso AND isDeleted = 0
        """
    )
    suspend fun getTotalsForDate(dateIso: String): DailyTotalsRow

    @Query("SELECT * FROM meal_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MealLogEntity?

    @Query("SELECT * FROM meal_logs WHERE dateIso = :dateIso AND chatMessageId = :chatMessageId AND isDeleted = 0 LIMIT 1")
    suspend fun getByDateAndMessage(dateIso: String, chatMessageId: String): MealLogEntity?

    @Query("SELECT * FROM meal_logs WHERE chatMessageId = :chatMessageId AND isDeleted = 0 ORDER BY timestamp ASC")
    suspend fun getActiveByMessageId(chatMessageId: String): List<MealLogEntity>

    @Query("SELECT * FROM meal_logs WHERE syncStatus != 'SYNCED' ORDER BY updatedAt ASC")
    suspend fun getUnsynced(): List<MealLogEntity>

    @Query("SELECT COUNT(*) FROM meal_logs WHERE syncStatus != 'SYNCED'")
    fun observePendingSyncCount(): Flow<Int>

    @Query(
        """
        SELECT dateIso,
               SUM(kcal) AS kcal,
               SUM(protein) AS protein,
               SUM(carbs) AS carbs,
               SUM(fat) AS fat,
               COUNT(*) AS itemCount
        FROM meal_logs
        WHERE isDeleted = 0
        GROUP BY dateIso
        ORDER BY dateIso ASC
        """
    )
    fun observeDailySummariesAsc(): Flow<List<DailySummaryPointRow>>

    @Query(
        """
        SELECT foodName,
               SUM(kcal) AS totalKcal,
               SUM(protein) AS totalProtein,
               SUM(grams) AS totalGrams,
               COUNT(*) AS occurrences
        FROM meal_logs
        WHERE isDeleted = 0 AND dateIso >= :cutoffIso
        GROUP BY foodName
        ORDER BY totalKcal DESC
        """
    )
    fun observeFoodTotalsSince(cutoffIso: String): Flow<List<FoodPeriodAggregateRow>>

    @Query(
        """
        SELECT foodName,
               SUM(kcal) AS totalKcal,
               SUM(protein) AS totalProtein,
               SUM(grams) AS totalGrams,
               COUNT(*) AS occurrences
        FROM meal_logs
        WHERE isDeleted = 0
        GROUP BY foodName
        ORDER BY totalKcal DESC
        """
    )
    fun observeAllFoodTotals(): Flow<List<FoodPeriodAggregateRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: MealLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<MealLogEntity>)

    /**
     * Aggiorna lo stato di sync solo se la riga non è stata modificata nuovamente mentre la HTTP POST era in volo.
     */
    @Query("UPDATE meal_logs SET syncStatus = :status WHERE id = :id AND updatedAt = :expectedUpdatedAt")
    suspend fun updateSyncStatusIfUnchanged(id: String, expectedUpdatedAt: Long, status: String)

    @Query("DELETE FROM meal_logs WHERE isDeleted = 1 AND syncStatus = 'SYNCED'")
    suspend fun purgeSyncedDeleted()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE dateIso = :dateIso ORDER BY timestamp ASC")
    fun observeForDate(dateIso: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE dateIso = :dateIso ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentForDate(dateIso: String, limit: Int): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE id = :messageId LIMIT 1")
    suspend fun getById(messageId: String): ChatMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity)

    @Query("UPDATE chat_messages SET proposedFoodSaved = 1 WHERE id = :messageId")
    suspend fun markProposedFoodSaved(messageId: String)

    @Query("UPDATE chat_messages SET text = :text, timestamp = :timestamp WHERE id = :messageId")
    suspend fun updateMessageText(messageId: String, text: String, timestamp: Long)

    @Query("UPDATE chat_messages SET text = :text WHERE id = :messageId")
    suspend fun updateMessageTextKeepTimestamp(messageId: String, text: String)
}

@Dao
interface WeightEntryDao {
    @Query("SELECT * FROM weight_entries ORDER BY dateIso ASC")
    fun observeAllAsc(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries ORDER BY dateIso ASC")
    suspend fun getAllAsc(): List<WeightEntryEntity>

    @Query("SELECT * FROM weight_entries WHERE dateIso = :dateIso LIMIT 1")
    fun observeForDate(dateIso: String): Flow<WeightEntryEntity?>

    @Query("SELECT * FROM weight_entries WHERE syncStatus != 'SYNCED' ORDER BY dateIso ASC")
    suspend fun getUnsynced(): List<WeightEntryEntity>

    @Query("SELECT COUNT(*) FROM weight_entries WHERE syncStatus != 'SYNCED'")
    fun observePendingSyncCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WeightEntryEntity)

    @Query("DELETE FROM weight_entries WHERE dateIso = :dateIso")
    suspend fun deleteByDate(dateIso: String)

    @Query("UPDATE weight_entries SET syncStatus = :status WHERE dateIso = :dateIso AND updatedAt = :expectedUpdatedAt")
    suspend fun updateSyncStatusIfUnchanged(dateIso: String, expectedUpdatedAt: Long, status: String)
}
