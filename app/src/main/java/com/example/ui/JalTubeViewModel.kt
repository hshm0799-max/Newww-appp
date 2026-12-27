package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChannelSubscription
import com.example.data.JalTubeCatalog
import com.example.data.JalTubeRepository
import com.example.data.VideoCategory
import com.example.data.VideoComment
import com.example.data.VideoInteraction
import com.example.data.VideoPlaylist
import com.example.data.VideoPost
import com.example.data.VideoReaction
import com.example.security.ActionRateLimiter
import com.example.security.SecurityGuard
import com.example.security.ValidationResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class JalTubeSnapshot(
    val cloudVideoIds: Set<String> = emptySet(),
    val videos: List<VideoPost> = JalTubeCatalog.starterVideos,
    val interactions: Map<String, VideoInteraction> = emptyMap(),
    val subscriptions: Map<String, ChannelSubscription> = emptyMap(),
    val playlists: List<VideoPlaylist> = emptyList()
)

data class PickedUploadVideo(
    val uri: Uri,
    val displayName: String,
    val durationSec: Int,
    val thumbnail: Bitmap?
)

@OptIn(ExperimentalCoroutinesApi::class)
class JalTubeViewModel(
    private val repository: JalTubeRepository,
    val currentUserId: String
) : ViewModel() {

    private val rateLimiter = ActionRateLimiter()
    private val viewedThisSession = HashSet<String>()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    private val _activeVideoId = MutableStateFlow<String?>(null)
    val activeVideoId: StateFlow<String?> = _activeVideoId

    private val _pickedUpload = MutableStateFlow<PickedUploadVideo?>(null)
    val pickedUpload: StateFlow<PickedUploadVideo?> = _pickedUpload

    private val _localVideoUris = MutableStateFlow<Map<String, Uri>>(emptyMap())
    val localVideoUris: StateFlow<Map<String, Uri>> = _localVideoUris

    val uiState: StateFlow<UiState<JalTubeSnapshot>> = combine(
        repository.observePublicVideos(),
        repository.observeInteractions(currentUserId),
        repository.observeSubscriptions(currentUserId),
        repository.observePlaylists(currentUserId)
    ) { cloudVideos, interactions, subs, playlists ->
        val merged = (cloudVideos + JalTubeCatalog.starterVideos).distinctBy { it.id }
        JalTubeSnapshot(
            cloudVideoIds = cloudVideos.map { it.id }.toSet(),
            videos = merged,
            interactions = interactions.associateBy { it.videoId },
            subscriptions = subs.associateBy { it.channelId },
            playlists = playlists
        )
    }
        .map<JalTubeSnapshot, UiState<JalTubeSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(fsError?.message ?: error.message ?: "Unable to load JalTube feed."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UiState.Loading
        )

    val activeComments: StateFlow<List<VideoComment>> = _activeVideoId
        .flatMapLatest { vid ->
            if (vid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeComments(vid).catch { emit(emptyList()) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun openVideo(video: VideoPost, isCloudBacked: Boolean) {
        _activeVideoId.value = video.id
        if (viewedThisSession.add(video.id)) {
            viewModelScope.launch {
                repository.recordView(video, isCloudBacked, progressSec = 0)
            }
        }
    }

    fun closeVideo() {
        _activeVideoId.value = null
    }

    fun onVideoFilePicked(context: Context, uri: Uri, displayName: String) {
        viewModelScope.launch {
            val picked = withContext(Dispatchers.IO) {
                var durationSec = 45
                var thumb: Bitmap? = null
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 45_000L
                    durationSec = (ms / 1000L).toInt().coerceIn(1, 14400)
                    thumb = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } catch (e: Exception) {
                    Log.w("JalTube", "Metadata extraction fallback: ${e.message}")
                } finally {
                    try { retriever.release() } catch (_: Exception) {}
                }
                PickedUploadVideo(
                    uri = uri,
                    displayName = SecurityGuard.sanitizeSingleLine(displayName, 100).ifBlank { "my_video.mp4" },
                    durationSec = durationSec,
                    thumbnail = thumb
                )
            }
            _pickedUpload.value = picked
        }
    }

    fun clearPickedUpload() {
        _pickedUpload.value = null
    }

    fun publishVideo(
        channelName: String,
        title: String,
        description: String,
        category: VideoCategory,
        tags: String,
        isShort: Boolean,
        thumbnailKey: String,
        onPublished: () -> Unit
    ) {
        when (val check = SecurityGuard.validateVideoTitle(title)) {
            is ValidationResult.Invalid -> {
                _events.tryEmit(check.reason)
                return
            }
            is ValidationResult.Valid -> {
                if (!rateLimiter.allow("upload", maxActions = 3, windowMs = 60_000L)) {
                    val wait = rateLimiter.remainingCooldownSec("upload", 60_000L)
                    _events.tryEmit("Upload limit reached. Please wait ${wait}s before posting again.")
                    return
                }
                val picked = _pickedUpload.value
                val duration = picked?.durationSec ?: if (isShort) 35 else 180
                viewModelScope.launch {
                    _isBusy.value = true
                    val res = repository.publishVideo(
                        channelName = channelName,
                        title = check.sanitized,
                        description = description,
                        category = if (isShort) VideoCategory.SHORTS else category,
                        tags = tags,
                        durationSec = duration,
                        isShort = isShort,
                        thumbnailKey = thumbnailKey
                    )
                    _isBusy.value = false
                    res.onSuccess { newId ->
                        if (picked != null) {
                            _localVideoUris.value = _localVideoUris.value + (newId to picked.uri)
                        }
                        _pickedUpload.value = null
                        _events.tryEmit("Video published to JalTube!")
                        onPublished()
                    }.onFailure { err ->
                        _events.tryEmit(err.message ?: "Could not publish video.")
                    }
                }
            }
        }
    }

    fun deleteVideo(video: VideoPost, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deleteVideo(video.id)
            res.onSuccess {
                _events.tryEmit("Video deleted.")
                onDeleted()
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Could not delete video.")
            }
        }
    }

    fun toggleLikeDislike(video: VideoPost, reaction: VideoReaction, isCloudBacked: Boolean) {
        if (!rateLimiter.allow("react_${video.id}", maxActions = 6, windowMs = 10_000L)) {
            _events.tryEmit("Easy there! Too many taps at once.")
            return
        }
        viewModelScope.launch {
            repository.toggleReaction(video, reaction, isCloudBacked)
                .onFailure { err -> _events.tryEmit(err.message ?: "Could not update reaction.") }
        }
    }

    fun toggleWatchLater(video: VideoPost) {
        viewModelScope.launch {
            repository.toggleWatchLater(video)
                .onSuccess { saved ->
                    _events.tryEmit(if (saved) "Saved to Watch Later" else "Removed from Watch Later")
                }
                .onFailure { err -> _events.tryEmit(err.message ?: "Could not save video.") }
        }
    }

    fun postComment(video: VideoPost, authorName: String, rawText: String, isCloudBacked: Boolean, onSuccess: () -> Unit) {
        when (val check = SecurityGuard.validateCommentText(rawText)) {
            is ValidationResult.Invalid -> {
                _events.tryEmit(check.reason)
                return
            }
            is ValidationResult.Valid -> {
                if (!rateLimiter.allow("comment", maxActions = 3, windowMs = 15_000L)) {
                    val wait = rateLimiter.remainingCooldownSec("comment", 15_000L)
                    _events.tryEmit("Slow down! You can comment again in ${wait}s.")
                    return
                }
                viewModelScope.launch {
                    repository.addComment(video.id, authorName, check.sanitized, isCloudBacked)
                        .onSuccess {
                            _events.tryEmit("Comment posted!")
                            onSuccess()
                        }
                        .onFailure { err -> _events.tryEmit(err.message ?: "Could not post comment.") }
                }
            }
        }
    }

    fun deleteComment(videoId: String, commentId: String, isCloudBacked: Boolean) {
        viewModelScope.launch {
            repository.deleteComment(videoId, commentId, isCloudBacked)
                .onSuccess { _events.tryEmit("Comment deleted.") }
                .onFailure { err -> _events.tryEmit(err.message ?: "Could not delete comment.") }
        }
    }

    fun toggleSubscribe(channelId: String, channelName: String, currentlySubscribed: Boolean) {
        viewModelScope.launch {
            repository.toggleSubscription(channelId, channelName, currentlySubscribed)
                .onSuccess { nowSub ->
                    _events.tryEmit(if (nowSub) "Subscribed to $channelName" else "Unsubscribed from $channelName")
                }
                .onFailure { err -> _events.tryEmit(err.message ?: "Subscription update failed.") }
        }
    }

    fun toggleBell(channelId: String, nextEnabled: Boolean) {
        viewModelScope.launch {
            repository.toggleSubscriptionBell(channelId, nextEnabled)
                .onSuccess { _events.tryEmit(if (nextEnabled) "All notifications ON" else "Notifications muted") }
        }
    }

    fun createPlaylist(rawTitle: String, initialVideoId: String? = null) {
        when (val check = SecurityGuard.validatePlaylistTitle(rawTitle)) {
            is ValidationResult.Invalid -> _events.tryEmit(check.reason)
            is ValidationResult.Valid -> viewModelScope.launch {
                repository.createPlaylist(check.sanitized, initialVideoId)
                    .onSuccess { _events.tryEmit("Playlist \"${check.sanitized}\" created!") }
                    .onFailure { err -> _events.tryEmit(err.message ?: "Could not create playlist.") }
            }
        }
    }

    fun toggleInPlaylist(playlist: VideoPlaylist, videoId: String) {
        viewModelScope.launch {
            repository.toggleVideoInPlaylist(playlist, videoId)
                .onSuccess { added ->
                    _events.tryEmit(if (added) "Added to ${playlist.title}" else "Removed from ${playlist.title}")
                }
                .onFailure { err -> _events.tryEmit(err.message ?: "Could not update playlist.") }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
                .onSuccess { _events.tryEmit("Playlist deleted.") }
        }
    }
}
