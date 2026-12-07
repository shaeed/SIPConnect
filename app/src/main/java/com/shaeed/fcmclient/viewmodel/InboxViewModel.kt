package com.shaeed.fcmclient.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shaeed.fcmclient.data.MessageEntity
import com.shaeed.fcmclient.data.MessageRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Debounce applied to the search box so every keystroke does not hit the database. */
private const val SEARCH_DEBOUNCE_MS = 300L

/**
 * Message-body hits paired with the query they were produced for. The pairing lets the UI tell
 * "no matches" apart from "results for the current query have not arrived yet", which otherwise
 * flashes an empty state during the debounce window.
 */
data class SearchResults(
    val query: String = "",
    val messages: List<MessageEntity> = emptyList()
)

class InboxViewModel(private val repository: MessageRepository) : ViewModel() {

    val conversations = repository.getConversationList().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _isSearchActive = MutableStateFlow(false)
    /** Whether the search UI is open. Held here so it shares the query's lifetime. */
    val isSearchActive: StateFlow<Boolean> = _isSearchActive.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    /** Raw text in the search box; kept here so it survives configuration changes. */
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /** Messages whose body matches [searchQuery]; empty while the query is blank. */
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val searchResults: StateFlow<SearchResults> = _searchQuery
        .debounce(SEARCH_DEBOUNCE_MS)
        .map { it.trim() }
        .flatMapLatest { query ->
            if (query.isEmpty()) {
                flowOf(SearchResults(query))
            } else {
                repository.searchMessages(query).map { SearchResults(query, it) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchResults())

    fun openSearch() {
        _isSearchActive.value = true
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    /** Clears the text but leaves the search UI open. */
    fun clearSearchQuery() {
        _searchQuery.value = ""
    }

    /** Closes the search UI and discards the query. */
    fun closeSearch() {
        _isSearchActive.value = false
        _searchQuery.value = ""
    }

    fun deleteMessages(senderNormalized: String) {
        viewModelScope.launch {
            repository.deleteMessages(senderNormalized)
        }
    }
}
