package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.VideoMetadataSummary
import com.example.ai.ViralStudioEngine
import com.example.data.JalRakshaRepository
import com.example.data.ViralKit
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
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

sealed interface ViralAnalysisState {
    data object Idle : ViralAnalysisState
    data object Loading : ViralAnalysisState
    data class Success(val kit: ViralKit) : ViralAnalysisState
    data class Error(val message: String) : ViralAnalysisState
}

class ViralStudioViewModel(
    private val repository: JalRakshaRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedVideo = MutableStateFlow<VideoMetadataSummary?>(null)
    val selectedVideo: StateFlow<VideoMetadataSummary?> = _selectedVideo.asStateFlow()

    private val _analysisState = MutableStateFlow<ViralAnalysisState>(ViralAnalysisState.Idle)
    val analysisState: StateFlow<ViralAnalysisState> = _analysisState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val savedKits: StateFlow<List<ViralKit>> = repository.observeViralKits(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing viral kits", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun onVideoSelected(context: Context, uri: Uri, displayName: String) {
        viewModelScope.launch {
            val summary = ViralStudioEngine.extractVideoSummary(context, uri, displayName)
            _selectedVideo.value?.previewFrames?.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
            _selectedVideo.value = summary
            _events.tryEmit("Video ready: ${summary.displayName} (${summary.durationSec}s)")
        }
    }

    fun clearSelectedVideo() {
        _selectedVideo.value?.previewFrames?.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        _selectedVideo.value = null
    }

    fun showKit(kit: ViralKit) {
        _analysisState.value = ViralAnalysisState.Success(kit)
    }

    fun generateViralKit(
        topicHint: String,
        language: String,
        goal: String
    ) {
        val currentVideo = _selectedVideo.value
        if (currentVideo == null && topicHint.trim().length < 5) {
            _analysisState.value = ViralAnalysisState.Error(
                "Please select a video or enter a short topic description first."
            )
            return
        }

        viewModelScope.launch {
            _analysisState.value = ViralAnalysisState.Loading
            try {
                val generated = ViralStudioEngine.analyzeAndGenerateKit(
                    video = currentVideo,
                    topicHint = topicHint.trim(),
                    language = language,
                    goal = goal
                )
                val videoLabel = currentVideo?.displayName ?: topicHint.trim().take(60)
                val saveRes = repository.saveViralKit(
                    videoName = videoLabel,
                    language = language,
                    kit = generated
                )
                val persistedId = saveRes.getOrDefault("")
                val domainKit = ViralKit(
                    id = persistedId,
                    userId = currentUserId,
                    videoName = videoLabel,
                    language = language,
                    viralTopic = generated.viralTopic,
                    viralScore = generated.viralScore,
                    contentSummary = generated.contentSummary,
                    ytTitle = generated.ytTitle,
                    ytAltTitle = generated.ytAltTitle,
                    ytHook = generated.ytHook,
                    ytDescription = generated.ytDescription,
                    ytHashtags = generated.ytHashtags,
                    ytBestTime = generated.ytBestTime,
                    ytStrategy = generated.ytStrategy,
                    igHook = generated.igHook,
                    igCaption = generated.igCaption,
                    igHashtags = generated.igHashtags,
                    igCoverTip = generated.igCoverTip,
                    igBestTime = generated.igBestTime,
                    igStrategy = generated.igStrategy,
                    fbHeadline = generated.fbHeadline,
                    fbPost = generated.fbPost,
                    fbHashtags = generated.fbHashtags,
                    fbBestTime = generated.fbBestTime,
                    fbStrategy = generated.fbStrategy,
                    growthChecklist = generated.growthChecklist
                )
                _analysisState.value = ViralAnalysisState.Success(domainKit)
                if (saveRes.isSuccess) {
                    _events.tryEmit("Viral kit saved for YouTube, Instagram & Facebook!")
                } else {
                    _events.tryEmit("Generated viral kit (could not sync to cloud history).")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Viral kit analysis timed out", e)
                _analysisState.value = ViralAnalysisState.Error(
                    "Analysis timed out. Please check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Viral kit generation failed", e)
                _analysisState.value = ViralAnalysisState.Error(
                    e.localizedMessage ?: "Failed to analyze video. Please try again."
                )
            }
        }
    }

    fun deleteSavedKit(kitId: String) {
        if (kitId.isBlank()) return
        viewModelScope.launch {
            repository.deleteViralKit(kitId)
                .onSuccess {
                    if ((_analysisState.value as? ViralAnalysisState.Success)?.kit?.id == kitId) {
                        _analysisState.value = ViralAnalysisState.Idle
                    }
                    _events.tryEmit("Saved kit deleted.")
                }
                .onFailure {
                    _events.tryEmit("Could not delete saved kit.")
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        _selectedVideo.value?.previewFrames?.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    private companion object {
        const val TAG = "ViralStudioVM"
    }
}
