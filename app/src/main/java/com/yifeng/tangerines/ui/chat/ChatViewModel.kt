package com.yifeng.tangerines.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.PersonalNoteEntity
import com.yifeng.tangerines.data.local.WeightEntryEntity
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.SettingsRepository
import com.yifeng.tangerines.data.repository.TrackerRepository
import com.yifeng.tangerines.domain.model.ChatEntryUi
import com.yifeng.tangerines.domain.model.DailyTotals
import com.yifeng.tangerines.domain.model.DateUtils
import com.yifeng.tangerines.domain.model.ProposedFoodItem
import com.yifeng.tangerines.domain.model.QueuedUserInput
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ChatViewMode {
    CHAT,
    TODAY_OVERVIEW,
    NOTES
}

data class EditLogState(
    val log: MealLogEntity,
    val linkedFood: FoodItemEntity?,
    val allFoods: List<FoodItemEntity> = emptyList()
)

data class ChatUiState(
    val dateIso: String = DateUtils.todayIso(),
    val dateLabel: String = DateUtils.formatDateLabel(DateUtils.todayIso()),
    val isToday: Boolean = true,
    val totals: DailyTotals = DailyTotals(),
    val entries: List<ChatEntryUi> = emptyList(),
    val activeLogs: List<MealLogEntity> = emptyList(),
    val allNotes: List<PersonalNoteEntity> = emptyList(),
    val dayWeightKg: Double? = null,
    val queuedItems: List<QueuedUserInput> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val pendingSyncCount: Int = 0,
    val editLogState: EditLogState? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: TrackerRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val selectedDate = MutableStateFlow(DateUtils.todayIso())
    private val editLogState = MutableStateFlow<EditLogState?>(null)

    private val totalsFlow = selectedDate.flatMapLatest { repository.observeTotalsForDate(it) }
    private val entriesFlow = selectedDate.flatMapLatest { repository.observeChatEntries(it) }
    private val activeLogsFlow = selectedDate.flatMapLatest { repository.observeActiveLogsForDate(it) }
    private val dayWeightFlow = selectedDate.flatMapLatest { repository.observeWeightForDate(it) }

    val uiState: StateFlow<ChatUiState> = combine(
        selectedDate,
        totalsFlow,
        entriesFlow,
        activeLogsFlow,
        dayWeightFlow,
        repository.queuedInputsFlow,
        settingsRepository.settingsFlow,
        repository.observePendingSyncCount(),
        editLogState,
        repository.observeAllNotes()
    ) { values ->
        val date = values[0] as String
        val totals = values[1] as DailyTotals
        @Suppress("UNCHECKED_CAST")
        val entries = values[2] as List<ChatEntryUi>
        @Suppress("UNCHECKED_CAST")
        val activeLogs = values[3] as List<MealLogEntity>
        val dayWeight = values[4] as WeightEntryEntity?
        @Suppress("UNCHECKED_CAST")
        val allQueued = values[5] as List<QueuedUserInput>
        val settings = values[6] as AppSettings
        val pendingSync = values[7] as Int
        val editing = values[8] as EditLogState?
        @Suppress("UNCHECKED_CAST")
        val allNotes = values[9] as List<PersonalNoteEntity>

        ChatUiState(
            dateIso = date,
            dateLabel = DateUtils.formatDateLabel(date),
            isToday = DateUtils.isToday(date),
            totals = totals,
            entries = entries,
            activeLogs = activeLogs,
            allNotes = allNotes,
            dayWeightKg = dayWeight?.weightKg,
            queuedItems = allQueued.filter { it.dateIso == date },
            settings = settings,
            pendingSyncCount = pendingSync,
            editLogState = editing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatUiState()
    )

    fun previousDay() {
        selectedDate.value = DateUtils.shiftDate(selectedDate.value, -1)
    }

    fun nextDay() {
        val next = DateUtils.shiftDate(selectedDate.value, 1)
        if (next <= DateUtils.todayIso()) {
            selectedDate.value = next
        }
    }

    fun jumpToToday() {
        selectedDate.value = DateUtils.todayIso()
    }

    /**
     * Zero cooldown: accoda subito l'input nel buffer FIFO del repository senza mai bloccare la barra di scrittura.
     */
    fun sendMessage(text: String, imagePath: String? = null) {
        repository.enqueueUserInput(
            dateIso = selectedDate.value,
            rawText = text,
            imagePath = imagePath
        )
    }

    fun cancelQueuedItem(queueId: String) {
        repository.cancelQueuedInput(queueId)
    }

    fun openEditLog(log: MealLogEntity) {
        viewModelScope.launch {
            val linked = log.foodItemId?.let { repository.getFoodById(it) }
            val foods = repository.observeAllFoods().first()
            editLogState.value = EditLogState(log = log, linkedFood = linked, allFoods = foods)
        }
    }

    fun dismissEditLog() {
        editLogState.value = null
    }

    fun saveEditedLogGrams(logId: String, newGrams: Double) {
        viewModelScope.launch {
            repository.updateLogGrams(logId, newGrams)
            editLogState.value = null
        }
    }

    fun replaceEditedLogWithDbFood(logId: String, foodId: String, grams: Double) {
        viewModelScope.launch {
            repository.replaceLogWithDatabaseFood(logId, foodId, grams)
            editLogState.value = null
        }
    }

    fun saveEditedLogCustomDetails(
        logId: String,
        foodName: String,
        grams: Double,
        kcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double
    ) {
        viewModelScope.launch {
            repository.updateLogCustomDetails(logId, foodName, grams, kcal, protein, carbs, fat)
            editLogState.value = null
        }
    }

    fun deleteLog(logId: String) {
        viewModelScope.launch {
            repository.deleteLog(logId)
            editLogState.value = null
        }
    }

    fun saveProposedFood(messageId: String, proposed: ProposedFoodItem) {
        viewModelScope.launch {
            repository.saveProposedFoodToDatabase(messageId, proposed)
        }
    }

    fun reprocessVoiceMessage(messageId: String) {
        viewModelScope.launch {
            repository.reprocessVoiceMessage(messageId)
        }
    }

    fun toggleNotePin(noteId: String) {
        viewModelScope.launch {
            repository.toggleNotePin(noteId)
        }
    }

    fun updateNote(noteId: String, title: String, body: String, category: String) {
        viewModelScope.launch {
            repository.updateNote(noteId, title, body, category)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    fun triggerSyncNow() {
        repository.triggerSyncNow()
    }

    fun dismissWidgetBanner() {
        viewModelScope.launch {
            settingsRepository.dismissWidgetBanner()
        }
    }

    class Factory(
        private val repository: TrackerRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(repository, settingsRepository) as T
        }
    }
}
