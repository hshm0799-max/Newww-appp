package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.OneFlowAiEngine
import com.example.data.OneFlowCategory
import com.example.data.OneFlowItem
import com.example.data.OneFlowRepository
import com.example.data.OneFlowSearchAnswer
import com.example.data.OneFlowSnapshot
import com.example.data.OneFlowSourceType
import com.example.data.OneFlowUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OneFlowViewModel(
    private val repository: OneFlowRepository,
    private val currentUserId: String
) : ViewModel() {

    val uiState: StateFlow<UiState<OneFlowSnapshot>> = repository.observeItems(currentUserId)
        .map<OneFlowSnapshot, UiState<OneFlowSnapshot>> { UiState.Success(it) }
        .catch { cause ->
            if (cause is CancellationException && cause !is FirebaseFirestoreException && cause.cause !is FirebaseFirestoreException) {
                throw cause
            }
            Log.e("OneFlowVM", "Failed observing OneFlow items", cause)
            emit(UiState.Error(cause.localizedMessage ?: "Unable to load OneFlow Vault."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    private val _isAnalyzingDrop = MutableStateFlow(false)
    val isAnalyzingDrop: StateFlow<Boolean> = _isAnalyzingDrop.asStateFlow()

    private val _isSearchingAi = MutableStateFlow(false)
    val isSearchingAi: StateFlow<Boolean> = _isSearchingAi.asStateFlow()

    private val _searchAnswer = MutableStateFlow<OneFlowSearchAnswer?>(null)
    val searchAnswer: StateFlow<OneFlowSearchAnswer?> = _searchAnswer.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun dropWithAi(
        rawText: String,
        sourceType: OneFlowSourceType,
        bitmap: Bitmap?,
        onComplete: () -> Unit = {}
    ) {
        if (rawText.isBlank() && bitmap == null) {
            _events.tryEmit("Add a photo, link, voice note, or text first.")
            return
        }
        viewModelScope.launch {
            _isAnalyzingDrop.value = true
            try {
                val aiResult = OneFlowAiEngine.analyzeMagicDrop(rawText, sourceType, bitmap)
                val analyzed = aiResult.getOrNull()
                if (analyzed != null) {
                    val saved = repository.addItem(
                        title = analyzed.title,
                        summary = analyzed.summary,
                        rawText = analyzed.extractedText,
                        category = analyzed.category,
                        sourceType = sourceType,
                        tagsCsv = analyzed.tagsCsv,
                        dueDateIso = analyzed.dueDateIso,
                        amountInr = analyzed.amountInr,
                        refCode = analyzed.refCode,
                        sourceUrl = analyzed.sourceUrl,
                        actionTip = analyzed.actionTip
                    )
                    if (saved.isSuccess) {
                        val dueSuffix = if (analyzed.dueDateIso.isNotBlank()) " • Reminder ${analyzed.dueDateIso}" else ""
                        _events.tryEmit("AI organized into ${analyzed.category.shortLabel}$dueSuffix")
                        onComplete()
                    } else {
                        _events.tryEmit(saved.exceptionOrNull()?.localizedMessage ?: "Failed to save item.")
                    }
                } else {
                    // Transparently notify AI error without silent fake data
                    val errMsg = aiResult.exceptionOrNull()?.localizedMessage ?: "AI analysis unavailable."
                    _events.tryEmit("AI Error: $errMsg")
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isAnalyzingDrop.value = false
            }
        }
    }

    fun saveQuickManual(
        title: String,
        summary: String,
        rawText: String,
        category: OneFlowCategory,
        sourceType: OneFlowSourceType,
        dueDateIso: String = "",
        amountInr: Int = 0,
        refCode: String = "",
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isAnalyzingDrop.value = true
            try {
                val saved = repository.addItem(
                    title = title,
                    summary = summary,
                    rawText = rawText,
                    category = category,
                    sourceType = sourceType,
                    tagsCsv = category.shortLabel.lowercase(),
                    dueDateIso = dueDateIso,
                    amountInr = amountInr,
                    refCode = refCode,
                    sourceUrl = OneFlowUtils.extractFirstUrl(rawText),
                    actionTip = if (dueDateIso.isNotBlank()) "Check before $dueDateIso" else ""
                )
                if (saved.isSuccess) {
                    _events.tryEmit("Saved offline-ready in ${category.shortLabel}.")
                    onComplete()
                } else {
                    _events.tryEmit(saved.exceptionOrNull()?.localizedMessage ?: "Save failed.")
                }
            } finally {
                _isAnalyzingDrop.value = false
            }
        }
    }

    fun askVaultAi(query: String, items: List<OneFlowItem>) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            _searchAnswer.value = null
            return
        }
        viewModelScope.launch {
            _isSearchingAi.value = true
            try {
                val offlineMatches = OneFlowUtils.searchOffline(items, clean)
                val res = OneFlowAiEngine.askVault(clean, items)
                val answer = res.getOrNull()
                if (answer != null) {
                    _searchAnswer.value = answer
                } else {
                    val errText = res.exceptionOrNull()?.localizedMessage ?: "AI unavailable."
                    _searchAnswer.value = OneFlowSearchAnswer(
                        query = clean,
                        answer = if (offlineMatches.isNotEmpty()) {
                            "Offline match (${offlineMatches.size} found) — ${errText}"
                        } else {
                            "No offline matches found — $errText"
                        },
                        matchedIds = offlineMatches.map { it.id },
                        usedOfflineFallback = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isSearchingAi.value = false
            }
        }
    }

    fun clearSearchAnswer() {
        _searchAnswer.value = null
    }

    fun toggleReminderDone(item: OneFlowItem) {
        viewModelScope.launch {
            repository.toggleReminderDone(item).onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not update reminder.")
            }
        }
    }

    fun togglePinned(item: OneFlowItem) {
        viewModelScope.launch {
            repository.togglePinned(item).onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not update pin.")
            }
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteItem(itemId)
                .onSuccess { _events.tryEmit("Removed from Vault.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Delete failed.") }
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            repository.clearLocalCache(currentUserId)
            _events.tryEmit("Offline cache cleared. Cloud data stays safe.")
        }
    }
}
