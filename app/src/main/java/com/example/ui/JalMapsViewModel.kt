package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.JalMapsEngine
import com.example.data.JalMapsRepository
import com.example.data.MapPoint
import com.example.data.ReelsRewardsRepository
import com.example.data.RideBooking
import com.example.data.RideFareEstimate
import com.example.data.RideStatus
import com.example.data.SavedPlace
import com.example.data.SavedPlaceLabel
import com.example.security.ActionRateLimiter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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

data class JalMapsSnapshot(
    val savedPlaces: List<SavedPlace> = emptyList(),
    val rides: List<RideBooking> = emptyList(),
    val walletPoints: Int = 0
)

class JalMapsViewModel(
    private val repository: JalMapsRepository,
    rewardsRepository: ReelsRewardsRepository,
    val currentUserId: String
) : ViewModel() {

    private val rateLimiter = ActionRateLimiter()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    val uiState: StateFlow<UiState<JalMapsSnapshot>> = combine(
        repository.observeSavedPlaces(currentUserId),
        repository.observeRides(currentUserId),
        rewardsRepository.observeWallet(currentUserId)
    ) { places, rides, wallet ->
        JalMapsSnapshot(
            savedPlaces = places,
            rides = rides,
            walletPoints = wallet.balancePoints.coerceAtLeast(0)
        )
    }
        .map<JalMapsSnapshot, UiState<JalMapsSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(fsError?.message ?: error.message ?: "Unable to load JalMaps."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UiState.Loading
        )

    fun savePlace(label: SavedPlaceLabel, title: String, address: String, lat: Double, lng: Double, onSaved: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.savePlace(label, title, address, lat, lng)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Place saved!")
                onSaved()
            }.onFailure { _events.tryEmit(it.message ?: "Could not save place.") }
        }
    }

    fun deletePlace(placeId: String) {
        viewModelScope.launch {
            repository.deletePlace(placeId)
                .onSuccess { _events.tryEmit("Saved place removed.") }
        }
    }

    fun bookRide(estimate: RideFareEstimate, pickup: MapPoint, drop: MapPoint, onBooked: (RideBooking) -> Unit) {
        if (!rateLimiter.allow("ride", maxActions = 2, windowMs = 15_000L)) {
            _events.tryEmit("Please wait before booking another ride.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.bookRideWithPoints(estimate, pickup, drop)
            _isBusy.value = false
            res.onSuccess { booking ->
                _events.tryEmit("Ride ${booking.rideCode} requested! Finding captain...")
                onBooked(booking)
            }.onFailure { _events.tryEmit(it.message ?: "Could not book ride.") }
        }
    }

    fun advanceRideStatus(ride: RideBooking) {
        val current = RideStatus.fromRaw(ride.status)
        val next = when (current) {
            RideStatus.SEARCHING -> RideStatus.DRIVER_ASSIGNED
            RideStatus.DRIVER_ASSIGNED -> RideStatus.ARRIVING
            RideStatus.ARRIVING -> RideStatus.ON_TRIP
            RideStatus.ON_TRIP -> RideStatus.COMPLETED
            else -> return
        }
        val (driver, veh) = if (ride.driverName.isBlank()) {
            JalMapsEngine.sampleCaptains.random()
        } else {
            ride.driverName to ride.vehicleNo
        }
        viewModelScope.launch {
            repository.advanceRideStatus(ride.id, next, driver, veh)
                .onSuccess { _events.tryEmit("Status: ${next.label}") }
                .onFailure { _events.tryEmit(it.message ?: "Could not update ride.") }
        }
    }

    fun cancelRide(ride: RideBooking) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.cancelRideAndRefundPoints(ride)
            _isBusy.value = false
            res.onSuccess { refunded ->
                val msg = if (refunded > 0) "Ride cancelled. $refunded Reel pts refunded!" else "Ride cancelled."
                _events.tryEmit(msg)
            }.onFailure { _events.tryEmit(it.message ?: "Could not cancel ride.") }
        }
    }
}
