package com.yifeng.tangerines.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.EssentialKeyMode
import com.yifeng.tangerines.data.prefs.LiquidGlassStyle
import com.yifeng.tangerines.data.prefs.SettingsRepository
import com.yifeng.tangerines.data.prefs.WeightGoalMode
import com.yifeng.tangerines.data.repository.TrackerRepository
import com.yifeng.tangerines.widget.TangerinesWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isLoaded: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val quickCounterCandidates: List<FoodItemEntity> = emptyList(),
    val pendingSyncCount: Int = 0,
    val isTestingConnection: Boolean = false,
    val testConnectionMessage: String? = null
)

class SettingsViewModel(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val trackerRepository: TrackerRepository
) : ViewModel() {

    private val isTesting = MutableStateFlow(false)
    private val testMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsFlow,
        trackerRepository.observeAllFoods(),
        trackerRepository.observePendingSyncCount(),
        isTesting,
        testMessage
    ) { settings, allFoods, pending, testing, testMsg ->
        val unitFoods = allFoods.filter { it.unitWeightGrams != null && it.unitWeightGrams > 0.0 }
        SettingsUiState(
            isLoaded = true,
            settings = settings,
            quickCounterCandidates = unitFoods.ifEmpty { allFoods.take(10) },
            pendingSyncCount = pending,
            isTestingConnection = testing,
            testConnectionMessage = testMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SettingsUiState(isLoaded = false)
    )

    fun selectQuickCounterFood(foodId: String) {
        viewModelScope.launch {
            settingsRepository.setQuickCounterFoodId(foodId)
            TangerinesWidgetUpdater.refreshAll(context)
        }
    }

    fun setWeightGoalMode(mode: WeightGoalMode) {
        viewModelScope.launch {
            settingsRepository.setWeightGoalMode(mode)
        }
    }

    fun setLiquidGlassStyle(style: LiquidGlassStyle) {
        viewModelScope.launch {
            settingsRepository.setLiquidGlassStyle(style)
        }
    }

    fun setEssentialKeyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setEssentialKeyEnabled(enabled)
        }
    }

    fun setEssentialKeyScanCode(scanCode: Int) {
        viewModelScope.launch {
            settingsRepository.setEssentialKeyScanCode(scanCode)
        }
    }

    fun setEssentialKeyMode(mode: EssentialKeyMode) {
        viewModelScope.launch {
            settingsRepository.setEssentialKeyMode(mode)
        }
    }

    fun setEssentialKeyShizukuEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setEssentialKeyShizukuEnabled(enabled)
        }
    }

    fun setEssentialKeySinglePressQuickAdd(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setEssentialKeySinglePressQuickAdd(enabled)
        }
    }

    fun setGeminiWebSearchEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setGeminiWebSearchEnabled(enabled)
        }
    }

    fun saveAll(
        geminiApiKey: String,
        geminiModel: String,
        sheetsEndpointUrl: String,
        sheetsSecretToken: String,
        targetKcal: Int?,
        targetProtein: Int?,
        targetCarbs: Int?,
        targetFat: Int?,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            settingsRepository.saveConfig(
                geminiApiKey = geminiApiKey,
                geminiModel = geminiModel,
                sheetsEndpointUrl = sheetsEndpointUrl,
                sheetsSecretToken = sheetsSecretToken,
                targetKcal = targetKcal,
                targetProtein = targetProtein,
                targetCarbs = targetCarbs,
                targetFat = targetFat
            )
            TangerinesWidgetUpdater.refreshAll(context)
            if (sheetsEndpointUrl.isNotBlank()) {
                trackerRepository.triggerSyncNow()
            }
            onSaved()
        }
    }

    fun testSheetsConnection(endpointUrl: String, secretToken: String) {
        viewModelScope.launch {
            isTesting.value = true
            testMessage.value = null
            val result = trackerRepository.testSheetsConnection(endpointUrl, secretToken)
            isTesting.value = false
            testMessage.value = result.fold(
                onSuccess = { res ->
                    val rowsText = res.rows?.let { " ($it righe)" }.orEmpty()
                    "OK: ${res.message ?: "Connesso"} — foglio ${res.sheet ?: "TangerinesLog"}$rowsText"
                },
                onFailure = { err ->
                    "Errore: ${err.message ?: "Impossibile contattare Apps Script"}"
                }
            )
        }
    }

    fun triggerSyncNow() {
        trackerRepository.triggerSyncNow()
    }

    class Factory(
        private val context: Context,
        private val settingsRepository: SettingsRepository,
        private val trackerRepository: TrackerRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(context.applicationContext, settingsRepository, trackerRepository) as T
        }
    }
}
