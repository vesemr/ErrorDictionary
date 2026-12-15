package com.vesemr.errordictionary.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vesemr.errordictionary.ErrorItem
import com.vesemr.errordictionary.data.local.SearchHistoryEntity
import com.vesemr.errordictionary.data.repository.ErrorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NavTab {
    DICTIONARY,
    FAVORITES,
    HISTORY
}

data class ErrorUiState(
    val items: List<ErrorItem> = emptyList(),
    val activeTab: NavTab = NavTab.DICTIONARY,
    val selectedCategory: String = "ALL",
    val searchQuery: String = "",
    val recentSearches: List<SearchHistoryEntity> = emptyList(),
    val isLoading: Boolean = true
)

class ErrorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ErrorRepository.getInstance(application)

    private val _activeTab = MutableStateFlow(NavTab.DICTIONARY)
    private val _selectedCategory = MutableStateFlow("ALL")
    private val _searchQuery = MutableStateFlow("")
    private val _isLoading = MutableStateFlow(true)

    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    val activeTab: StateFlow<NavTab> = _activeTab.asStateFlow()

    val uiState: StateFlow<ErrorUiState> = combine(
        repository.allErrorsFlow,
        repository.favoriteErrorsFlow,
        repository.recentlyViewedFlow,
        repository.recentSearchesFlow,
        combine(_activeTab, _selectedCategory, _searchQuery, _isLoading) { tab, cat, query, loading ->
            FilterParams(tab, cat, query, loading)
        }
    ) { allErrors, favErrors, recentErrors, recentSearches, params ->
        val displayedList = when (params.tab) {
            NavTab.DICTIONARY -> repository.filterAndRankErrors(
                source = allErrors,
                query = params.query,
                category = params.category
            )
            NavTab.FAVORITES -> repository.filterAndRankErrors(
                source = favErrors,
                query = params.query,
                category = "ALL"
            )
            NavTab.HISTORY -> repository.filterAndRankErrors(
                source = recentErrors,
                query = params.query,
                category = "ALL"
            )
        }

        ErrorUiState(
            items = displayedList,
            activeTab = params.tab,
            selectedCategory = params.category,
            searchQuery = params.query,
            recentSearches = recentSearches,
            isLoading = params.loading && allErrors.isEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ErrorUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            _isLoading.value = false
        }
    }

    fun selectTab(tab: NavTab) {
        _activeTab.value = tab
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun commitSearchQuery(query: String = _searchQuery.value) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            viewModelScope.launch {
                repository.saveSearchQuery(trimmed)
            }
        }
    }

    fun deleteSearchHistoryItem(query: String) {
        viewModelScope.launch {
            repository.deleteSearchQuery(query)
        }
    }

    fun clearAllSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
        }
    }

    fun onErrorOpened(code: String) {
        commitSearchQuery(_searchQuery.value)
        viewModelScope.launch {
            repository.recordErrorViewed(code)
        }
    }

    fun toggleFavorite(code: String, onResult: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            val newStatus = repository.toggleFavorite(code)
            onResult?.invoke(newStatus)
        }
    }

    fun clearRecentlyViewed() {
        viewModelScope.launch {
            repository.clearRecentlyViewed()
        }
    }

    private data class FilterParams(
        val tab: NavTab,
        val category: String,
        val query: String,
        val loading: Boolean
    )
}
