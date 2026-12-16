package com.yifeng.tangerines.ui.fooddb

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.repository.TrackerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FoodDatabaseUiState(
    val query: String = "",
    val foods: List<FoodItemEntity> = emptyList(),
    val totalCount: Int = 0
)

class FoodDatabaseViewModel(
    private val repository: TrackerRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<FoodDatabaseUiState> = combine(
        searchQuery,
        repository.observeAllFoods()
    ) { query, allFoods ->
        val trimmed = query.trim().lowercase()
        val filtered = if (trimmed.isBlank()) {
            allFoods
        } else {
            allFoods.filter {
                it.name.lowercase().contains(trimmed) ||
                    it.aliases.lowercase().contains(trimmed) ||
                    (it.unitLabel?.lowercase()?.contains(trimmed) == true)
            }
        }
        FoodDatabaseUiState(
            query = query,
            foods = filtered,
            totalCount = allFoods.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FoodDatabaseUiState()
    )

    fun updateQuery(query: String) {
        searchQuery.value = query
    }

    fun upsertFood(item: FoodItemEntity) {
        viewModelScope.launch {
            repository.upsertFood(item)
        }
    }

    fun deleteFood(id: String) {
        viewModelScope.launch {
            repository.deleteFood(id)
        }
    }

    fun quickLogFood(item: FoodItemEntity, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val grams = item.unitWeightGrams ?: 100.0
            repository.quickLogFood(item.id, grams)
            onDone("${item.name} (${grams.toInt()}g) registrato oggi!")
        }
    }

    fun importCsv(csvContent: String, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val imported = repository.importFoodsCsv(csvContent)
            onDone(imported)
        }
    }

    suspend fun exportCsv(): String = repository.exportFoodsCsv()

    class Factory(private val repository: TrackerRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FoodDatabaseViewModel(repository) as T
        }
    }
}
