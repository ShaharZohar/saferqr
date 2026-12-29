package com.saferqr.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.saferqr.app.data.local.ScanHistoryEntity
import com.saferqr.app.data.repository.HistoryRepository
import com.saferqr.app.domain.model.BarcodeFormatType
import com.saferqr.app.domain.model.InspectionResult
import com.saferqr.app.domain.model.ParsedPayload
import com.saferqr.app.domain.model.PayloadCategory
import com.saferqr.app.domain.parser.PayloadParser
import com.saferqr.app.domain.security.SecurityAnalyzer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InspectorUiState(
    val activeInspection: InspectionResult? = null,
    val activeHistoryId: Long? = null,
    val activeTitle: String = "",
    val activeNotes: String = "",
    val isUnrolling: Boolean = false,
    val isTorchEnabled: Boolean = false,
    val autoUnrollShorteners: Boolean = true,
    val searchQuery: String = "",
    val selectedCategory: PayloadCategory? = null,
    val pinnedOnly: Boolean = false,
    val statusBanner: String? = null,
)

class InspectorViewModel(
    private val repository: HistoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InspectorUiState())
    val uiState: StateFlow<InspectorUiState> = _uiState

    val filteredHistory: StateFlow<List<ScanHistoryEntity>> = combine(
        repository.observeHistory(),
        _uiState,
    ) { allItems, state ->
        allItems.filter { item ->
            val matchesPin = !state.pinnedOnly || item.isPinned
            val matchesCategory = state.selectedCategory == null ||
                item.categoryName == state.selectedCategory.name
            val q = state.searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.rawPayload.lowercase().contains(q) ||
                item.notes.lowercase().contains(q) ||
                (item.resolvedFinalUrl?.lowercase()?.contains(q) == true)
            matchesPin && matchesCategory && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun onBarcodeDetected(rawValue: String, format: BarcodeFormatType) {
        if (_uiState.value.activeInspection != null) return
        inspectPayload(rawValue, format)
    }

    fun inspectManualPayload(rawValue: String) {
        val trimmed = rawValue.trim()
        if (trimmed.isBlank()) return
        inspectPayload(trimmed, BarcodeFormatType.MANUAL)
    }

    private fun inspectPayload(rawValue: String, format: BarcodeFormatType) {
        val inspection = PayloadParser.inspect(rawValue, format)
        _uiState.update {
            it.copy(
                activeInspection = inspection,
                activeTitle = inspection.parsed.displayTitle,
                activeNotes = "",
                isUnrolling = false,
                statusBanner = null,
            )
        }

        viewModelScope.launch {
            val savedId = repository.saveInspection(inspection)
            _uiState.update { it.copy(activeHistoryId = savedId) }

            val urlPayload = inspection.parsed as? ParsedPayload.UrlPayload
            if (urlPayload != null && urlPayload.isHttpWebUrl &&
                urlPayload.isShortener && _uiState.value.autoUnrollShorteners
            ) {
                unrollCurrentUrl()
            }
        }
    }

    fun unrollCurrentUrl() {
        val state = _uiState.value
        val inspection = state.activeInspection ?: return
        val urlPayload = inspection.parsed as? ParsedPayload.UrlPayload ?: return
        if (!urlPayload.isHttpWebUrl || state.isUnrolling) return

        _uiState.update { it.copy(isUnrolling = true) }
        viewModelScope.launch {
            val unrollResult = repository.unrollUrl(
                url = urlPayload.rawUrl,
                historyId = state.activeHistoryId,
                currentInspection = inspection,
            )
            val updatedSecurity = SecurityAnalyzer.analyze(
                payload = inspection.parsed,
                rawPayload = inspection.rawPayload,
                unrollResult = unrollResult,
            )
            _uiState.update { current ->
                if (current.activeInspection?.rawPayload != inspection.rawPayload) {
                    current.copy(isUnrolling = false)
                } else {
                    current.copy(
                        activeInspection = inspection.copy(
                            security = updatedSecurity,
                            unrollResult = unrollResult,
                        ),
                        isUnrolling = false,
                    )
                }
            }
        }
    }

    fun openFromHistory(entity: ScanHistoryEntity) {
        val inspection = repository.reconstructInspection(entity)
        _uiState.update {
            it.copy(
                activeInspection = inspection,
                activeHistoryId = entity.id,
                activeTitle = entity.title,
                activeNotes = entity.notes,
                isUnrolling = false,
            )
        }
    }

    fun dismissInspector() {
        _uiState.update {
            it.copy(
                activeInspection = null,
                activeHistoryId = null,
                isUnrolling = false,
            )
        }
    }

    fun toggleTorch() {
        _uiState.update { it.copy(isTorchEnabled = !it.isTorchEnabled) }
    }

    fun toggleAutoUnroll() {
        _uiState.update { it.copy(autoUnrollShorteners = !it.autoUnrollShorteners) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectCategory(category: PayloadCategory?) {
        _uiState.update { it.copy(selectedCategory = category, pinnedOnly = false) }
    }

    fun togglePinnedOnly() {
        _uiState.update { it.copy(pinnedOnly = !it.pinnedOnly, selectedCategory = null) }
    }

    fun togglePinned(id: Long) {
        viewModelScope.launch { repository.togglePinned(id) }
    }

    fun updateActiveMetadata(title: String, category: PayloadCategory, notes: String) {
        val historyId = _uiState.value.activeHistoryId ?: return
        viewModelScope.launch {
            repository.updateMetadata(historyId, title, category, notes)
            _uiState.update { state ->
                state.copy(
                    activeTitle = title.trim().ifBlank { state.activeTitle },
                    activeNotes = notes.trim(),
                    activeInspection = state.activeInspection?.copy(suggestedCategory = category),
                )
            }
        }
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteEntry(id)
            if (_uiState.value.activeHistoryId == id) {
                dismissInspector()
            }
        }
    }

    fun clearUnpinned() {
        viewModelScope.launch { repository.clearUnpinned() }
    }

    fun showBanner(message: String?) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    class Factory(private val repository: HistoryRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return InspectorViewModel(repository) as T
        }
    }
}
