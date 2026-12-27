package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookingRecord
import com.example.data.BookingType
import com.example.data.PointTransaction
import com.example.data.ReelCategory
import com.example.data.ReelEntry
import com.example.data.ReelsRewardsRepository
import com.example.data.RewardWallet
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PickedReelVideo(
    val uri: Uri,
    val displayName: String,
    val durationSec: Int,
    val thumbnail: Bitmap?
)

data class ReelsRewardsSnapshot(
    val wallet: RewardWallet = RewardWallet(),
    val reels: List<ReelEntry> = emptyList(),
    val transactions: List<PointTransaction> = emptyList(),
    val bookings: List<BookingRecord> = emptyList()
)

class ReelsRewardsViewModel(
    private val repository: ReelsRewardsRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    private val _pickedVideo = MutableStateFlow<PickedReelVideo?>(null)
    val pickedVideo: StateFlow<PickedReelVideo?> = _pickedVideo

    private val walletFlow = repository.observeWallet(currentUserId)
        .map<RewardWallet, UiState<RewardWallet>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            if (root == null && err is CancellationException) throw err
            Log.w(TAG, "Wallet stream error", root ?: err)
            emit(UiState.Success(RewardWallet(userId = currentUserId)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val reelsFlow = repository.observeReels(currentUserId)
        .map<List<ReelEntry>, UiState<List<ReelEntry>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            if (root == null && err is CancellationException) throw err
            Log.w(TAG, "Reels stream error", root ?: err)
            emit(UiState.Error((root ?: err).message ?: "Unable to load reels"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val txFlow = repository.observeTransactions(currentUserId)
        .map<List<PointTransaction>, UiState<List<PointTransaction>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            if (root == null && err is CancellationException) throw err
            emit(UiState.Success(emptyList()))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val bookingsFlow = repository.observeBookings(currentUserId)
        .map<List<BookingRecord>, UiState<List<BookingRecord>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            if (root == null && err is CancellationException) throw err
            Log.w(TAG, "Bookings stream error", root ?: err)
            emit(UiState.Error((root ?: err).message ?: "Unable to load bookings"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val uiState: StateFlow<UiState<ReelsRewardsSnapshot>> = combine(
        walletFlow, reelsFlow, txFlow, bookingsFlow
    ) { w, r, t, b ->
        when {
            r is UiState.Error -> UiState.Error(r.message)
            b is UiState.Error -> UiState.Error(b.message)
            w is UiState.Loading && r is UiState.Loading -> UiState.Loading
            else -> UiState.Success(
                ReelsRewardsSnapshot(
                    wallet = (w as? UiState.Success)?.data ?: RewardWallet(userId = currentUserId),
                    reels = (r as? UiState.Success)?.data.orEmpty(),
                    transactions = (t as? UiState.Success)?.data.orEmpty(),
                    bookings = (b as? UiState.Success)?.data.orEmpty()
                )
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun onVideoCapturedOrPicked(context: Context, uri: Uri, displayName: String) {
        viewModelScope.launch {
            val extracted = withContext(Dispatchers.IO) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 15_000L
                    val durationSec = (durationMs / 1000L).toInt().coerceIn(1, 600)
                    val frame = retriever.getFrameAtTime(minOf(1_000_000L, durationMs * 500L), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    val scaled = frame?.let {
                        val maxSide = 720f
                        val scale = (maxSide / maxOf(it.width, it.height)).coerceAtMost(1f)
                        Bitmap.createScaledBitmap(it, (it.width * scale).toInt().coerceAtLeast(1), (it.height * scale).toInt().coerceAtLeast(1), true)
                    }
                    PickedReelVideo(uri, displayName.ifBlank { "my_reel.mp4" }, durationSec, scaled)
                } catch (e: Exception) {
                    Log.w(TAG, "Video metadata extraction fallback", e)
                    PickedReelVideo(uri, displayName.ifBlank { "my_reel.mp4" }, 15, null)
                } finally {
                    runCatching { retriever.release() }
                }
            }
            _pickedVideo.value = extracted
        }
    }

    fun clearPickedVideo() {
        _pickedVideo.value = null
    }

    fun publishReel(
        title: String,
        caption: String,
        category: ReelCategory,
        hashtags: String,
        manualDurationSec: Int? = null
    ) {
        val video = _pickedVideo.value
        if (video == null) {
            _events.tryEmit("First record or select a video for your Reel!")
            return
        }
        val cleanedTitle = title.trim()
        if (cleanedTitle.isEmpty()) {
            _events.tryEmit("Please add a short title for your Reel.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.publishReelAndAwardPoints(
                title = cleanedTitle,
                caption = caption,
                category = category,
                hashtags = hashtags,
                durationSec = manualDurationSec ?: video.durationSec,
                videoName = video.displayName
            ).onSuccess { earned ->
                _pickedVideo.value = null
                _events.tryEmit("Reel published! You earned +$earned Reward Points (₹${earned / 2} discount value)!")
            }.onFailure { err ->
                _events.tryEmit("Could not publish reel: ${err.localizedMessage ?: "Try again"}")
            }
            _isBusy.value = false
        }
    }

    fun deleteReel(reelId: String) {
        viewModelScope.launch {
            repository.deleteReel(reelId)
                .onSuccess { _events.tryEmit("Reel deleted (earned points remain in wallet).") }
                .onFailure { _events.tryEmit("Could not delete reel.") }
        }
    }

    fun confirmBooking(
        bookingType: BookingType,
        itemName: String,
        guestName: String,
        dateKey: String,
        timeSlot: String,
        guestsOrNights: Int,
        baseAmountInr: Int,
        applyPointsDiscount: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createBookingWithPoints(
                bookingType = bookingType,
                itemName = itemName,
                guestName = guestName,
                dateKey = dateKey,
                timeSlot = timeSlot,
                guestsOrNights = guestsOrNights,
                baseAmountInr = baseAmountInr,
                applyPointsDiscount = applyPointsDiscount
            ).onSuccess { record ->
                val savedMsg = if (record.discountInr > 0) " Saved ₹${record.discountInr} with ${record.pointsUsed} pts!" else ""
                _events.tryEmit("Booking ${record.bookingCode} confirmed!$savedMsg")
            }.onFailure { err ->
                _events.tryEmit("Booking failed: ${err.localizedMessage ?: "Try again"}")
            }
            _isBusy.value = false
        }
    }

    fun cancelBooking(booking: BookingRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.cancelBookingAndRefundPoints(booking)
                .onSuccess { refunded ->
                    val refundMsg = if (refunded > 0) " $refunded points refunded to wallet." else ""
                    _events.tryEmit("Booking ${booking.bookingCode} cancelled.$refundMsg")
                }
                .onFailure { _events.tryEmit("Could not cancel booking.") }
            _isBusy.value = false
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "ReelsRewardsVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
