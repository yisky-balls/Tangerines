package com.yifeng.tangerines.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FoodItemEntity::class,
        MealLogEntity::class,
        ChatMessageEntity::class,
        WeightEntryEntity::class,
        PersonalNoteEntity::class,
        HabitReportEntity::class,
        HabitMemoryEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class TangerinesDatabase : RoomDatabase() {
    abstract fun foodItemDao(): FoodItemDao
    abstract fun mealLogDao(): MealLogDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun weightEntryDao(): WeightEntryDao
    abstract fun personalNoteDao(): PersonalNoteDao
    abstract fun habitReportDao(): HabitReportDao
    abstract fun habitMemoryDao(): HabitMemoryDao

    companion object {
        @Volatile
        private var INSTANCE: TangerinesDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weight_entries` (
                        `dateIso` TEXT NOT NULL,
                        `weightKg` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`dateIso`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_weight_entries_syncStatus` ON `weight_entries` (`syncStatus`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `audioPath` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `audioDurationMs` INTEGER DEFAULT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `personal_notes` (
                        `id` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `audioPath` TEXT,
                        `audioDurationMs` INTEGER,
                        `chatMessageId` TEXT,
                        `isPinned` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_personal_notes_dateIso` ON `personal_notes` (`dateIso`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_personal_notes_chatMessageId` ON `personal_notes` (`chatMessageId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_personal_notes_isPinned` ON `personal_notes` (`isPinned`)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `habit_reports` (
                        `dateIso` TEXT NOT NULL,
                        `generatedAt` INTEGER NOT NULL,
                        `modelUsed` TEXT NOT NULL,
                        `analyzedDaysCount` INTEGER NOT NULL,
                        `habitScore` INTEGER NOT NULL,
                        `headline` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `macroDeepDiveJson` TEXT NOT NULL,
                        `improvementsJson` TEXT NOT NULL,
                        `micronutrientsJson` TEXT NOT NULL,
                        `secondaryInsightsJson` TEXT NOT NULL,
                        PRIMARY KEY(`dateIso`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_habit_reports_generatedAt` ON `habit_reports` (`generatedAt`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `habit_memories` (
                        `id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `fact` TEXT NOT NULL,
                        `confidence` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_habit_memories_updatedAt` ON `habit_memories` (`updatedAt`)"
                )
            }
        }

        fun getInstance(context: Context): TangerinesDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TangerinesDatabase::class.java,
                    "tangerines.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        val STARTER_FOODS: List<FoodItemEntity> = listOf(
            FoodItemEntity(
                id = "seed-mandarino",
                name = "Mandarino",
                aliases = "mandarini, clementina, clementine",
                kcalPer100g = 53.0,
                proteinPer100g = 0.8,
                carbsPer100g = 13.3,
                fatPer100g = 0.3,
                unitWeightGrams = 80.0,
                unitLabel = "mandarino",
                usageCount = 5
            ),
            FoodItemEntity(
                id = "seed-pollo",
                name = "Petto di pollo",
                aliases = "pollo, pollo grigliato, pollo piastra",
                kcalPer100g = 110.0,
                proteinPer100g = 23.1,
                carbsPer100g = 0.0,
                fatPer100g = 1.2,
                unitWeightGrams = null,
                unitLabel = null,
                usageCount = 4
            ),
            FoodItemEntity(
                id = "seed-riso-basmati",
                name = "Riso basmati",
                aliases = "riso, basmati",
                kcalPer100g = 356.0,
                proteinPer100g = 8.0,
                carbsPer100g = 78.0,
                fatPer100g = 0.6,
                unitWeightGrams = null,
                unitLabel = null,
                usageCount = 3
            ),
            FoodItemEntity(
                id = "seed-yogurt-greco",
                name = "Yogurt greco 0%",
                aliases = "yogurt greco, yogurt, fage",
                kcalPer100g = 54.0,
                proteinPer100g = 10.3,
                carbsPer100g = 3.0,
                fatPer100g = 0.0,
                unitWeightGrams = 150.0,
                unitLabel = "vasetto",
                usageCount = 3
            ),
            FoodItemEntity(
                id = "seed-uovo",
                name = "Uovo intero",
                aliases = "uovo, uova",
                kcalPer100g = 143.0,
                proteinPer100g = 12.6,
                carbsPer100g = 0.7,
                fatPer100g = 9.5,
                unitWeightGrams = 60.0,
                unitLabel = "uovo",
                usageCount = 2
            ),
            FoodItemEntity(
                id = "seed-olio-evo",
                name = "Olio EVO",
                aliases = "olio, olio oliva, olio extravergine",
                kcalPer100g = 884.0,
                proteinPer100g = 0.0,
                carbsPer100g = 0.0,
                fatPer100g = 100.0,
                unitWeightGrams = 10.0,
                unitLabel = "cucchiaio",
                usageCount = 2
            ),
            FoodItemEntity(
                id = "seed-banana",
                name = "Banana",
                aliases = "banane",
                kcalPer100g = 89.0,
                proteinPer100g = 1.1,
                carbsPer100g = 22.8,
                fatPer100g = 0.3,
                unitWeightGrams = 120.0,
                unitLabel = "banana",
                usageCount = 1
            ),
            FoodItemEntity(
                id = "seed-avena",
                name = "Fiocchi d'avena",
                aliases = "avena, porridge",
                kcalPer100g = 379.0,
                proteinPer100g = 13.2,
                carbsPer100g = 67.7,
                fatPer100g = 6.5,
                unitWeightGrams = null,
                unitLabel = null,
                usageCount = 1
            )
        )
    }
}
