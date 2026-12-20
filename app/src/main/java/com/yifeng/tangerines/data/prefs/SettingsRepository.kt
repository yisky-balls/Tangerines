package com.yifeng.tangerines.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tangerines_settings"
)

enum class WeightGoalMode(val label: String) {
    BULK("Bulk"),
    CUT("Cut");

    companion object {
        fun fromStored(raw: String?): WeightGoalMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BULK
    }
}

enum class LiquidGlassStyle(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    DEEP_OBSIDIAN(
        label = "Deep Obsidian",
        shortLabel = "Obsidian",
        description = "Vetro scuro profondo e discreto, riflesso sul bordo ultra-sottile."
    ),
    IOS_REGULAR(
        label = "iOS 26 Regular",
        shortLabel = "Regular",
        description = "Bilanciato tra trasparenza fumé e leggibilità su sfondo OLED."
    ),
    IOS_CLEAR(
        label = "iOS 26 Clear",
        shortLabel = "Clear",
        description = "Più trasparente e ottico, lascia trasparire bene il contenuto dietro."
    );

    companion object {
        fun fromStored(raw: String?): LiquidGlassStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEEP_OBSIDIAN
    }
}

data class AppSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val sheetsEndpointUrl: String = "",
    val sheetsSecretToken: String = "",
    val targetKcal: Int? = null,
    val targetProtein: Int? = null,
    val targetCarbs: Int? = null,
    val targetFat: Int? = null,
    val lastSyncAt: Long? = null,
    val lastSyncError: String? = null,
    val widgetBannerDismissed: Boolean = false,
    val starterSeeded: Boolean = false,
    val quickCounterFoodId: String? = null,
    val weightGoalMode: WeightGoalMode = WeightGoalMode.BULK,
    val liquidGlassStyle: LiquidGlassStyle = LiquidGlassStyle.DEEP_OBSIDIAN
) {
    val hasGeminiKey: Boolean get() = geminiApiKey.isNotBlank()
    val hasSheetsEndpoint: Boolean get() = sheetsEndpointUrl.isNotBlank()

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-4-hydrogen"
        val MODEL_PRESETS = listOf(
            "gemini-4-hydrogen",
            "gemini-3.8-flash",
            "gemini-3.5-flash-lite",
            "gemini-2.5-flash"
        )
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val SHEETS_ENDPOINT_URL = stringPreferencesKey("sheets_endpoint_url")
        val SHEETS_SECRET_TOKEN = stringPreferencesKey("sheets_secret_token")
        val TARGET_KCAL = intPreferencesKey("target_kcal")
        val TARGET_PROTEIN = intPreferencesKey("target_protein")
        val TARGET_CARBS = intPreferencesKey("target_carbs")
        val TARGET_FAT = intPreferencesKey("target_fat")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
        val WIDGET_BANNER_DISMISSED = booleanPreferencesKey("widget_banner_dismissed")
        val STARTER_SEEDED = booleanPreferencesKey("starter_seeded")
        val QUICK_COUNTER_FOOD_ID = stringPreferencesKey("quick_counter_food_id")
        val WEIGHT_GOAL_MODE = stringPreferencesKey("weight_goal_mode")
        val LIQUID_GLASS_STYLE = stringPreferencesKey("liquid_glass_style")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            geminiApiKey = prefs[Keys.GEMINI_API_KEY].orEmpty(),
            geminiModel = prefs[Keys.GEMINI_MODEL]?.takeIf { it.isNotBlank() }
                ?: AppSettings.DEFAULT_GEMINI_MODEL,
            sheetsEndpointUrl = prefs[Keys.SHEETS_ENDPOINT_URL].orEmpty(),
            sheetsSecretToken = prefs[Keys.SHEETS_SECRET_TOKEN].orEmpty(),
            targetKcal = prefs[Keys.TARGET_KCAL]?.takeIf { it > 0 },
            targetProtein = prefs[Keys.TARGET_PROTEIN]?.takeIf { it > 0 },
            targetCarbs = prefs[Keys.TARGET_CARBS]?.takeIf { it > 0 },
            targetFat = prefs[Keys.TARGET_FAT]?.takeIf { it > 0 },
            lastSyncAt = prefs[Keys.LAST_SYNC_AT],
            lastSyncError = prefs[Keys.LAST_SYNC_ERROR]?.takeIf { it.isNotBlank() },
            widgetBannerDismissed = prefs[Keys.WIDGET_BANNER_DISMISSED] ?: false,
            starterSeeded = prefs[Keys.STARTER_SEEDED] ?: false,
            quickCounterFoodId = prefs[Keys.QUICK_COUNTER_FOOD_ID]?.takeIf { it.isNotBlank() },
            weightGoalMode = WeightGoalMode.fromStored(prefs[Keys.WEIGHT_GOAL_MODE]),
            liquidGlassStyle = LiquidGlassStyle.fromStored(prefs[Keys.LIQUID_GLASS_STYLE])
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun saveConfig(
        geminiApiKey: String,
        geminiModel: String,
        sheetsEndpointUrl: String,
        sheetsSecretToken: String,
        targetKcal: Int?,
        targetProtein: Int?,
        targetCarbs: Int?,
        targetFat: Int?
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.GEMINI_API_KEY] = geminiApiKey.trim()
            prefs[Keys.GEMINI_MODEL] = geminiModel.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
            prefs[Keys.SHEETS_ENDPOINT_URL] = sheetsEndpointUrl.trim()
            prefs[Keys.SHEETS_SECRET_TOKEN] = sheetsSecretToken.trim()

            setOrRemovePositiveInt(prefs, Keys.TARGET_KCAL, targetKcal)
            setOrRemovePositiveInt(prefs, Keys.TARGET_PROTEIN, targetProtein)
            setOrRemovePositiveInt(prefs, Keys.TARGET_CARBS, targetCarbs)
            setOrRemovePositiveInt(prefs, Keys.TARGET_FAT, targetFat)
        }
    }

    suspend fun recordSyncResult(timestamp: Long?, error: String?) {
        context.settingsDataStore.edit { prefs ->
            if (timestamp != null) {
                prefs[Keys.LAST_SYNC_AT] = timestamp
            }
            if (error.isNullOrBlank()) {
                prefs.remove(Keys.LAST_SYNC_ERROR)
            } else {
                prefs[Keys.LAST_SYNC_ERROR] = error.take(240)
            }
        }
    }

    suspend fun dismissWidgetBanner() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.WIDGET_BANNER_DISMISSED] = true
        }
    }

    suspend fun markStarterSeeded() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.STARTER_SEEDED] = true
        }
    }

    suspend fun setQuickCounterFoodId(foodId: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.QUICK_COUNTER_FOOD_ID] = foodId.trim()
        }
    }

    suspend fun setWeightGoalMode(mode: WeightGoalMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.WEIGHT_GOAL_MODE] = mode.name
        }
    }

    suspend fun setLiquidGlassStyle(style: LiquidGlassStyle) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LIQUID_GLASS_STYLE] = style.name
        }
    }

    private fun setOrRemovePositiveInt(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: Preferences.Key<Int>,
        value: Int?
    ) {
        if (value != null && value > 0) {
            prefs[key] = value
        } else {
            prefs.remove(key)
        }
    }
}
